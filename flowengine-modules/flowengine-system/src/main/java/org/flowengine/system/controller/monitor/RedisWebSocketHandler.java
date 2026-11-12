package org.flowengine.system.controller.monitor;

import cn.dev33.satoken.stp.StpUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.websocket.constant.WebSocketConstants;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import io.lettuce.core.output.StatusOutput;
import io.lettuce.core.protocol.CommandArgs;
import io.lettuce.core.protocol.CommandType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

/**
 * Redis WebSocket CLI 终端
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 
 * 安全加固：添加登录认证检查，移除危险命令
 * 20261017-chenweihua：新增每条命令前的登录态/吊销复验（A01-7 遗留项），
 * 见 revalidateSession() 与 handleTextMessage() 开头的调用；
 * 同日起 CONFIRM_ 前缀确认机制修复生效（O5）：危险命令由「直接拒绝」改为
 * 「显式确认 + 审计日志后放行」，见 handleTextMessage() 的确认分支
 */
@Slf4j
@Component
public class RedisWebSocketHandler extends TextWebSocketHandler {

    /**
     * 20261017-chenweihua-安全加固（A01-7 遗留项）：WS 会话属性中承载握手令牌的 key。
     * 与 IM 模块保持同一命名（ImWebSocketServerConfig 握手时 attributes.put("token", granted)）。
     * 令牌只存在于服务端会话属性，绝不下发客户端；连接关闭后随会话一起销毁。
     */
    public static final String TOKEN_ATTR_KEY = "token";

    /**
     * 允许操作 Redis 命令终端的角色键，与 sys_role.role_key 对齐。
     * 原私有常量定义在 RedisWebSocketConfig，因每条命令复验也要做同一判定，
     * 挪到本类统一维护，握手拦截器与 handler 共用同一份来源。
     */
    public static final Set<String> ALLOWED_ROLE_KEYS = Set.of("admin", "superadmin");

    private static final String ESC = "\u001b";
    private static final String CLR_GREEN = ESC + "[32m";
    private static final String CLR_YELLOW = ESC + "[33m";
    private static final String CLR_CYAN = ESC + "[36m";
    private static final String CLR_RED = ESC + "[31m";
    private static final String CLR_RESET = ESC + "[0m";

    /**
     * 安全命令白名单（移除危险命令）
     * 移除：CONFIG（可修改配置写文件）、FLUSHDB（清空数据库）、FLUSHALL（清空所有数据库）
     */
    private static final Set<String> ALLOWED_COMMANDS = Set.of(
        "GET", "SET", "DEL", "EXISTS", "EXPIRE", "PEXPIRE", "TTL", "PTTL",
        "RENAME", "RENAMENX", "TYPE", "KEYS", "SCAN", "DUMP", "RESTORE",
        "GETSET", "SETNX", "SETEX", "PSETEX", "APPEND", "STRLEN",
        "SETRANGE", "GETRANGE", "INCR", "INCRBY", "INCRBYFLOAT",
        "DECR", "DECRBY", "MSET", "MGET", "MSETNX",
        "LPUSH", "RPUSH", "LPOP", "RPOP", "LLEN", "LRANGE", "LTRIM",
        "LINDEX", "LINSERT", "LSET", "LREM",
        "SADD", "SREM", "SPOP", "SMEMBERS", "SISMEMBER", "SCARD", "SMOVE",
        "SINTER", "SUNION", "SDIFF",
        "ZADD", "ZREM", "ZRANGE", "ZREVRANGE", "ZRANGEBYSCORE", "ZSCORE", "ZCARD",
        "ZRANK", "ZREVRANK", "ZINCRBY", "ZCOUNT", "ZUNIONSTORE",
        "HSET", "HGET", "HDEL", "HEXISTS", "HLEN", "HKEYS", "HVALS", "HGETALL",
        "HMGET", "HMSET", "HSETNX", "HINCRBY", "HINCRBYFLOAT",
        "INFO", "PING", "ECHO", "TIME", "CLIENT",
        "DBSIZE", "SLOWLOG", "LATENCY"
    );

    /**
     * 危险命令列表（需要 CONFIRM_ 前缀确认）
     */
    private static final Set<String> DANGEROUS_COMMANDS = Set.of(
        "FLUSHDB", "FLUSHALL", "CONFIG", "SHUTDOWN", "DEBUG"
    );

    /**
     * 20261017-chenweihua（O5）：危险命令确认前缀。
     * <p>历史问题：提示语要求「输入 CONFIRM_FLUSHALL 确认执行」，但全链路没有任何地方
     * 剥离该前缀——带前缀的命令会原样进入 execute()，按未知命令报错，提示语从一开始就是坏的
     * （副作用是危险命令实际全禁，fail-closed 方向安全但不可用）。现按「显式确认 + 审计日志」
     * 口径修复：只有带此前缀<b>且</b>剥离后确实是危险命令才放行，每次执行都落审计日志。</p>
     */
    private static final String CONFIRM_PREFIX = "CONFIRM_";

    private final RedisTemplate<byte[], byte[]> redisTemplate;
    private final RedisClient redisClient;
    // 20261113-chenweihua：空闲超时清扫线程会并发读 sessions，原 LinkedHashMap 非线程安全
    private final Map<String, SessionInfo> sessions = Collections.synchronizedMap(new LinkedHashMap<>());

    /**
     * 20261113-chenweihua：会话空闲超时（oa-web 安全审计后端收口）。
     * 原实现只在 close/error 时清理会话，管理员挂着的终端永不超时——
     * 高特权长连接无限存活放大僵尸凭证风险。30 分钟无命令即关闭（与运维终端
     * 常见 idle 策略对齐）；每 5 分钟清扫一次，超时精度足够且开销可忽略。
     */
    private static final long IDLE_TIMEOUT_MS = TimeUnit.MINUTES.toMillis(30);
    private static final long SWEEP_INTERVAL_MS = TimeUnit.MINUTES.toMillis(5);
    private ScheduledExecutorService idleSweeper;

    @PostConstruct
    void startIdleSweeper() {
        idleSweeper = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "redis-cli-idle-sweeper");
            t.setDaemon(true);
            return t;
        });
        idleSweeper.scheduleWithFixedDelay(this::sweepIdleSessions, SWEEP_INTERVAL_MS, SWEEP_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    @PreDestroy
    void stopIdleSweeper() {
        if (idleSweeper != null) {
            idleSweeper.shutdownNow();
        }
    }

    private void sweepIdleSessions() {
        long now = System.currentTimeMillis();
        List<SessionInfo> snapshot;
        synchronized (sessions) {
            snapshot = new ArrayList<>(sessions.values());
        }
        for (SessionInfo info : snapshot) {
            if (now - info.lastActiveAt <= IDLE_TIMEOUT_MS) {
                continue;
            }
            sessions.remove(info.session.getId());
            try {
                sendMessage(info.session, CLR_YELLOW + "会话空闲超过 30 分钟，连接已关闭，请重新连接" + CLR_RESET + "\r\n");
                info.session.close(CloseStatus.GOING_AWAY);
            } catch (IOException e) {
                log.warn("[Redis-CLI] 关闭空闲会话失败: session={}", info.session.getId(), e);
            }
            log.info("[Redis-CLI] 空闲超时会话已关闭: session={}", info.session.getId());
        }
    }

    @Autowired
    public RedisWebSocketHandler(
            @Qualifier("rawRedisTemplate") RedisTemplate<byte[], byte[]> redisTemplate,
            @Value("${spring.data.redis.host:localhost}") String redisHost,
            @Value("${spring.data.redis.port:6379}") int redisPort,
            @Value("${spring.data.redis.password:}") String redisPassword,
            @Value("${spring.data.redis.database:0}") int redisDatabase) {
        this.redisTemplate = redisTemplate;
        String uri;
        if (redisPassword != null && !redisPassword.isEmpty()) {
            uri = String.format("redis://:%s@%s:%d/%d", redisPassword, redisHost, redisPort, redisDatabase);
        } else {
            uri = String.format("redis://%s:%d/%d", redisHost, redisPort, redisDatabase);
        }
        this.redisClient = RedisClient.create(uri);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        // 20261016-chenweihua-安全加固：票据握手后 WebSocket 线程内没有 Sa-Token 上下文
        // （握手请求不带 Authorization 头、is-read-cookie=false），原先在这里调
        // StpUtil.isLogin()/StpUtil.hasRole() 必然失败，会把全部已鉴权连接误杀，
        // 是一道「假防线」。登录人改由握手拦截器（RedisWebSocketConfig）完成
        // 「票据 → 登录人 → admin/superadmin 角色」校验后随会话属性下沉，这里只做兜底校验。
        // 20261017-chenweihua：握手校验只覆盖连接建立的瞬间，本方法的兜底校验同理；
        // 连接存续期间（登出/被踢/角色收回）的失效由 handleTextMessage 开头的
        // revalidateSession() 逐条命令复验负责（使用脱上下文的
        // StpUtil.getLoginIdByToken(token)，与依赖请求上下文的 checkLogin() 不同，
        // 不会重新引入上面的假防线问题）。
        Object loginUserAttr = session.getAttributes().get(WebSocketConstants.LOGIN_USER_KEY);
        if (!(loginUserAttr instanceof LoginUser loginUser)) {
            log.warn("[Redis-CLI] 连接缺少登录信息，已拒绝: session={}", session.getId());
            try {
                session.close(CloseStatus.NOT_ACCEPTABLE);
            } catch (IOException e) {
                log.warn("关闭未授权连接失败", e);
            }
            return;
        }

        sessions.put(session.getId(), new SessionInfo(session, new ArrayList<>()));
        log.info("[Redis-CLI] 管理员连接已建立: session={}, user={}",
                session.getId(), loginUser.getLoginId());
        sendMessage(session,
            CLR_GREEN + "=== FlowEngine Redis CLI ===" + CLR_RESET + "\r\n" +
            "连接成功！输入 Redis 命令执行\r\n" +
            "输入 HELP 查看帮助，输入 QUIT 退出\r\n" +
            CLR_GREEN + "============================" + CLR_RESET + "\r\n> ");
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        // 20261113-chenweihua：任何输入都刷新活跃时间（含空回车），空闲超时只针对真无人操作
        SessionInfo active = sessions.get(session.getId());
        if (active != null) {
            active.lastActiveAt = System.currentTimeMillis();
        }
        String input = message.getPayload().trim();
        if (input.isEmpty()) { sendMessage(session, "> "); return; }

        // 20261017-chenweihua-安全加固（A01-7 遗留项）：每条命令前复验登录态/吊销状态。
        // 握手鉴权只发生在连接建立的瞬间，而本终端是高特权长连接（可能挂数小时）；
        // 期间登出、被踢下线、令牌过期、管理员角色被收回，都会让握手时下沉的
        // LoginUser 变成僵尸凭证。失效即向终端提示并关闭连接（fail-closed）。
        if (!revalidateSession(session)) {
            return;
        }

        SessionInfo info = sessions.get(session.getId());
        if (info == null) return;

        // 20261017-chenweihua（O5，用户决策「修好+审计日志」）：CONFIRM_ 前缀确认。
        // 仅对危险命令生效：剥离前缀后必须命中 DANGEROUS_COMMANDS，否则一律按原样处理
        // （最终走 unknown command，fail-closed 不变）。
        boolean confirmedDangerous = false;
        if (input.regionMatches(true, 0, CONFIRM_PREFIX, 0, CONFIRM_PREFIX.length())) {
            String stripped = input.substring(CONFIRM_PREFIX.length()).trim();
            if (isDangerousCommand(stripped)) {
                input = stripped;
                confirmedDangerous = true;
            }
        }

        String upper = input.toUpperCase();

        if ("QUIT".equals(upper)) {
            sendMessage(session, "再见！\r\n");
            try { session.close(); } catch (IOException e) { log.warn("关闭连接失败", e); }
            return;
        }

        if ("HELP".equals(upper) || "?".equals(upper)) {
            sendMessage(session, buildHelp() + "> ");
            return;
        }

        for (String dangerous : DANGEROUS_COMMANDS) {
            if (upper.startsWith(dangerous)) {
                if (confirmedDangerous) {
                    // 已显式确认：先落审计日志再放行（进入下面的 MULTI/执行流程）。
                    // 日志带操作人 loginId 与完整命令——高危可逆/不可逆操作的归属必须可追溯。
                    auditDangerousCommand(session, input);
                    break;
                }
                sendMessage(session,
                    "\r\n" + CLR_YELLOW + "[警告] 这是一条高危命令！" + CLR_RESET + "\r\n" +
                    "如确认要执行，请在命令前加上 CONFIRM_\r\n" +
                    "例如: CONFIRM_FLUSHALL\r\n> ");
                return;
            }
        }

        if ("MULTI".equals(upper)) {
            info.queuedCommands.clear();
            sendMessage(session, "QUEUED\r\n> ");
            return;
        }

        if ("EXEC".equals(upper)) {
            if (info.queuedCommands.isEmpty()) {
                sendMessage(session, "(empty list or set)\r\n> ");
            } else {
                StringBuilder sb = new StringBuilder();
                int idx = 1;
                for (String cmd : info.queuedCommands) {
                    Object res = execute(cmd);
                    sb.append(idx++).append(") ").append(formatResult(res)).append("\r\n");
                }
                sendMessage(session, sb + "> ");
                info.queuedCommands.clear();
            }
            return;
        }

        if ("DISCARD".equals(upper)) {
            info.queuedCommands.clear();
            sendMessage(session, "OK\r\n> ");
            return;
        }

        if (!info.queuedCommands.isEmpty()) {
            info.queuedCommands.add(input);
            sendMessage(session, "QUEUED\r\n> ");
            return;
        }

        sendMessage(session, CLR_CYAN + input + CLR_RESET + "\r\n");
        Object result = execute(input);
        sendMessage(session, formatResult(result) + "\r\n> ");
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session.getId());
        log.info("[Redis-CLI] 连接已关闭: {}, status: {}", session.getId(), status);
    }

    /**
     * 20261017-chenweihua（O5）：判定一条（已剥离 CONFIRM_ 前缀的）命令是否为危险命令。
     * 与危险命令拦截用同一套前缀匹配口径，保证「提示语说危险 → 确认后一定放行」。
     */
    private static boolean isDangerousCommand(String input) {
        if (input == null || input.isBlank()) {
            return false;
        }
        String upper = input.trim().toUpperCase(Locale.ROOT);
        for (String dangerous : DANGEROUS_COMMANDS) {
            if (upper.startsWith(dangerous)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 20261017-chenweihua（O5，用户决策「修好+审计日志」）：危险命令审计日志。
     *
     * <p>FLUSHALL/SHUTDOWN/DROP 类操作事后无法从数据侧追溯「谁干的」，
     * 因此放行的前提就是留痕：WARN 级别（区别于普通 INFO 命令日志，便于告警采集），
     * 记录操作人 loginId（来自握手时下沉的会话属性）、WS 会话 ID 与完整命令原文
     * （含参数——审计的意义正在于知道动的是哪个库/哪类键）。</p>
     */
    private void auditDangerousCommand(WebSocketSession session, String command) {
        Object attr = session.getAttributes().get(WebSocketConstants.LOGIN_USER_KEY);
        String operator = (attr instanceof LoginUser loginUser) ? loginUser.getLoginId() : "unknown";
        log.warn("[Redis-CLI][高危操作审计] 操作人={}, 会话={}, 命令={}", operator, session.getId(), command);
    }

    /**
     * 20261017-chenweihua-安全加固（A01-7 遗留项）：每条命令执行前复验登录态与吊销状态。
     *
     * <p>握手鉴权只覆盖连接建立的瞬间，而本终端是可直接执行 Redis 命令的高特权长连接。
     * 期间用户登出、被踢下线、令牌过期、管理员角色被收回，握手时下沉到会话属性里的
     * LoginUser 就成了「僵尸凭证」——原实现在此之后不再校验，吊销动作影响不到
     * 已建立的长连接。</p>
     *
     * <p>校验方式与 IM 模块保持同一范式：握手时把 token 放入 WS 会话属性
     * （ImWebSocketServerConfig 的 attributes.put("token", granted)），这里用
     * 显式传令牌值的 {@code StpUtil.getLoginIdByToken(token)} 脱上下文校验——
     * WebSocket 线程内没有 Sa-Token 请求上下文，不能再用依赖上下文的
     * {@code StpUtil.checkLogin()}（在此类线程里必然取不到令牌，即已拆除的假防线）。</p>
     *
     * <p>代价是每条命令两次 Redis 读（token→loginId 映射 + 会话缓存），
     * 本终端为低频管理命令交互，可接受。</p>
     *
     * @return true=会话有效，继续执行命令；false=已失效，连接已关闭
     */
    private boolean revalidateSession(WebSocketSession session) {
        Object tokenAttr = session.getAttributes().get(TOKEN_ATTR_KEY);
        if (!(tokenAttr instanceof String tokenValue) || tokenValue.isBlank()) {
            log.warn("[Redis-CLI] 会话缺少握手令牌，按失效处理: session={}", session.getId());
            return rejectAndClose(session, "会话凭证缺失，连接关闭");
        }
        try {
            // 1) 令牌是否仍在 Sa-Token 存储中：登出 / 被踢下线 / 过期后映射消失
            Object loginId = StpUtil.getLoginIdByToken(tokenValue);
            if (loginId == null) {
                log.warn("[Redis-CLI] 令牌已失效（登出/被踢/过期），关闭连接: session={}", session.getId());
                return rejectAndClose(session, "登录状态已失效（已登出或被踢下线），连接关闭");
            }
            // 2) 复读会话缓存中的登录人：缓存被清（吊销场景）或管理员角色被收回同样拒绝
            LoginUser current = LoginHelper.getLoginUser(tokenValue);
            if (current == null) {
                log.warn("[Redis-CLI] 登录会话缓存已失效，关闭连接: session={}", session.getId());
                return rejectAndClose(session, "登录会话已失效，连接关闭");
            }
            Set<String> roleKeys = current.getRolePermission();
            if (roleKeys == null || ALLOWED_ROLE_KEYS.stream().noneMatch(roleKeys::contains)) {
                log.warn("[Redis-CLI] 管理员角色已被收回，关闭连接: session={}, user={}",
                    session.getId(), current.getLoginId());
                return rejectAndClose(session, "管理员权限已失效，连接关闭");
            }
            return true;
        } catch (Exception e) {
            // 校验异常一律按失效处理（fail-closed），不把异常细节回给客户端
            log.warn("[Redis-CLI] 登录态校验异常，关闭连接: session={}, err={}", session.getId(), e.getMessage());
            return rejectAndClose(session, "登录态校验失败，连接关闭");
        }
    }

    /**
     * 向终端发送失效提示并关闭连接（20261017-chenweihua-安全加固，A01-7 遗留项）。
     * 不复用 afterConnectionEstablished 的 NOT_ACCEPTABLE：那是握手拒绝语义，
     * 这里是连接存续期被判吊销，用 POLICY_VIOLATION 区分。
     */
    private boolean rejectAndClose(WebSocketSession session, String reason) {
        sendMessage(session, "\r\n" + CLR_YELLOW + "[安全] " + reason + CLR_RESET + "\r\n");
        try {
            if (session.isOpen()) {
                session.close(CloseStatus.POLICY_VIOLATION);
            }
        } catch (IOException e) {
            log.warn("[Redis-CLI] 关闭失效连接失败: session={}", session.getId());
        }
        return false;
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.error("[Redis-CLI] 传输错误: {}", session.getId(), exception);
        sessions.remove(session.getId());
    }

    private Object execute(String input) {
        try {
            String[] parts = parseCommand(input);
            if (parts == null || parts.length == 0) return "(empty command)";

            String cmd = parts[0].toUpperCase();
            // 20261017-chenweihua（O5）：危险命令经 handleTextMessage 的 CONFIRM_ 确认 + 审计后才可能到达这里，
            // 白名单放行由那一层守门；本层只做类型判定，不再重复拦截。
            if (!ALLOWED_COMMANDS.contains(cmd) && !DANGEROUS_COMMANDS.contains(cmd)) {
                return "(error) ERR unknown command '" + cmd + "'";
            }

            String[] args = parts.length > 1 ? Arrays.copyOfRange(parts, 1, parts.length) : new String[0];
            return executeCmd(cmd, args);
        } catch (Exception e) {
            log.error("[Redis-CLI] 命令执行失败: {} - {}", input, e.getMessage());
            return "(error) " + e.getMessage();
        }
    }

    private Object executeCmd(String cmd, String[] args) {
        switch (cmd) {
            case "PING" -> { return "PONG"; }
            case "ECHO" -> { return args.length > 0 ? String.join(" ", args) : ""; }
            case "DBSIZE" -> {
                try { return String.valueOf(RedisUtils.keys("*").size()); }
                catch (Exception e) { return "0"; }
            }
            case "INFO" -> {
                String infoStr = executeNative("INFO");
                return infoStr.isEmpty() ? "FlowEngine Redis" : infoStr;
            }
            case "GET" -> {
                if (args.length == 0) return "(error) ERR wrong number of arguments for 'get' command";
                try {
                    Object v = RedisUtils.getCacheObject(args[0]);
                    return v != null ? v.toString() : "(nil)";
                } catch (Exception e) { return "(error) " + e.getMessage(); }
            }
            case "SET" -> {
                if (args.length < 2) return "(error) ERR wrong number of arguments for 'set' command";
                try {
                    if (args.length >= 4 && "EX".equalsIgnoreCase(args[2])) {
                        long sec = Long.parseLong(args[3]);
                        RedisUtils.setCacheObject(args[0], args[1], java.time.Duration.ofSeconds(sec));
                    } else {
                        RedisUtils.setCacheObject(args[0], args[1]);
                    }
                    return "OK";
                } catch (Exception e) { return "(error) " + e.getMessage(); }
            }
            case "DEL" -> {
                if (args.length == 0) return "(error) ERR wrong number of arguments for 'del' command";
                long count = 0;
                for (String key : args) {
                    try { if (RedisUtils.deleteObject(key)) count++; } catch (Exception ignored) {}
                }
                return count;
            }
            case "EXISTS" -> {
                if (args.length == 0) return "(error) ERR wrong number of arguments for 'exists' command";
                long count = 0;
                for (String key : args) {
                    try { if (RedisUtils.isExistsObject(key)) count++; } catch (Exception ignored) {}
                }
                return count;
            }
            case "EXPIRE" -> {
                if (args.length < 2) return "(error) ERR wrong number of arguments for 'expire' command";
                try { return RedisUtils.expire(args[0], Long.parseLong(args[1])) ? 1 : 0; }
                catch (Exception e) { return 0; }
            }
            case "TTL" -> {
                if (args.length == 0) return "(error) ERR wrong number of arguments for 'ttl' command";
                try { return RedisUtils.getTimeToLive(args[0]); }
                catch (Exception e) { return -2L; }
            }
            case "TYPE" -> {
                if (args.length == 0) return "(error) ERR wrong number of arguments for 'type' command";
                try {
                    String t = executeNative("TYPE " + args[0]);
                    return t.trim();
                } catch (Exception e) { return "unknown"; }
            }
            case "KEYS" -> {
                String pattern = args.length > 0 ? args[0] : "*";
                try {
                    Collection<String> keys = RedisUtils.keys(pattern);
                    return String.join("\r\n", keys);
                } catch (Exception e) { return "(error) " + e.getMessage(); }
            }
            case "INCR" -> {
                if (args.length == 0) return "(error) ERR wrong number of arguments for 'incr' command";
                try { return RedisUtils.incrAtomicValue(args[0]); }
                catch (Exception e) { return "(error) " + e.getMessage(); }
            }
            case "DECR" -> {
                if (args.length == 0) return "(error) ERR wrong number of arguments for 'decr' command";
                try { return RedisUtils.decrAtomicValue(args[0]); }
                catch (Exception e) { return "(error) " + e.getMessage(); }
            }
            case "LPUSH", "RPUSH" -> {
                if (args.length < 2) return "(error) ERR wrong number of arguments";
                try { RedisUtils.addCacheList(args[0], args[1]); return 1L; }
                catch (Exception e) { return "(error) " + e.getMessage(); }
            }
            case "LPOP" -> {
                if (args.length == 0) return "(error) ERR wrong number of arguments";
                try {
                    List<?> lst = RedisUtils.getCacheList(args[0]);
                    return lst.isEmpty() ? "(nil)" : lst.get(0).toString();
                } catch (Exception e) { return "(nil)"; }
            }
            case "RPOP" -> {
                if (args.length == 0) return "(error) ERR wrong number of arguments";
                try {
                    List<?> lst = RedisUtils.getCacheList(args[0]);
                    return lst.isEmpty() ? "(nil)" : lst.get(lst.size() - 1).toString();
                } catch (Exception e) { return "(nil)"; }
            }
            case "LLEN" -> {
                if (args.length == 0) return "(error) ERR wrong number of arguments";
                try { return (long) RedisUtils.getCacheList(args[0]).size(); }
                catch (Exception e) { return 0L; }
            }
            case "LRANGE" -> {
                if (args.length < 3) return "(error) ERR wrong number of arguments";
                try {
                    int start = Integer.parseInt(args[1]);
                    int end = Integer.parseInt(args[2]);
                    List<?> vals = RedisUtils.getCacheListRange(args[0], start, end);
                    return String.join("\r\n", vals.stream().map(Object::toString).toList());
                } catch (Exception e) { return "(error) " + e.getMessage(); }
            }
            case "SADD" -> {
                if (args.length < 2) return "(error) ERR wrong number of arguments";
                try { RedisUtils.addCacheSet(args[0], args[1]); return 1L; }
                catch (Exception e) { return "(error) " + e.getMessage(); }
            }
            case "SMEMBERS" -> {
                if (args.length == 0) return "(error) ERR wrong number of arguments";
                try {
                    Set<?> members = RedisUtils.getCacheSet(args[0]);
                    return String.join("\r\n", members.stream().map(Object::toString).toList());
                } catch (Exception e) { return "(error) " + e.getMessage(); }
            }
            case "SISMEMBER" -> {
                if (args.length < 2) return "(error) ERR wrong number of arguments";
                try {
                    Set<?> set = RedisUtils.getCacheSet(args[0]);
                    return set.contains(args[1]) ? 1 : 0;
                } catch (Exception e) { return 0; }
            }
            case "SCARD" -> {
                if (args.length == 0) return "(error) ERR wrong number of arguments";
                try { return (long) RedisUtils.getCacheSet(args[0]).size(); }
                catch (Exception e) { return 0L; }
            }
            case "HSET" -> {
                if (args.length < 3) return "(error) ERR wrong number of arguments";
                try { RedisUtils.setCacheMapValue(args[0], args[1], args[2]); return 1L; }
                catch (Exception e) { return "(error) " + e.getMessage(); }
            }
            case "HGET" -> {
                if (args.length < 2) return "(error) ERR wrong number of arguments";
                try {
                    Object v = RedisUtils.getCacheMapValue(args[0], args[1]);
                    return v != null ? v.toString() : "(nil)";
                } catch (Exception e) { return "(nil)"; }
            }
            case "HGETALL" -> {
                if (args.length == 0) return "(error) ERR wrong number of arguments";
                try {
                    StringBuilder sb = new StringBuilder();
                    RedisUtils.getCacheMap(args[0]).forEach((k, v) ->
                        sb.append(k).append("\r\n").append(v).append("\r\n"));
                    return sb.toString();
                } catch (Exception e) { return "(error) " + e.getMessage(); }
            }
            case "HLEN" -> {
                if (args.length == 0) return "(error) ERR wrong number of arguments";
                try { return (long) RedisUtils.getCacheMap(args[0]).size(); }
                catch (Exception e) { return 0L; }
            }
            case "HKEYS" -> {
                if (args.length == 0) return "(error) ERR wrong number of arguments";
                try {
                    Set<?> keys = RedisUtils.getCacheMapKeySet(args[0]);
                    return String.join("\r\n", keys.stream().map(Object::toString).toList());
                } catch (Exception e) { return "(error) " + e.getMessage(); }
            }
            case "HVALS" -> {
                if (args.length == 0) return "(error) ERR wrong number of arguments";
                try {
                    Collection<?> vals = RedisUtils.getCacheMap(args[0]).values();
                    return String.join("\r\n", vals.stream().map(Object::toString).toList());
                } catch (Exception e) { return "(error) " + e.getMessage(); }
            }
            // 20261017-chenweihua（O5）：危险命令经 CONFIRM_ 确认 + 审计日志后放行，
            // 统一走 native 通道执行（executeNative 的 dispatch 兜底支持这些命令）。
            case "FLUSHDB", "FLUSHALL", "CONFIG", "SHUTDOWN", "DEBUG" -> {
                StringBuilder raw = new StringBuilder(cmd);
                for (String a : args) {
                    raw.append(' ').append(a);
                }
                return executeNative(raw.toString());
            }
            default -> { return "(error) command '" + cmd + "' not supported in Web CLI"; }
        }
    }

    private String executeNative(String commandLine) {
        StatefulRedisConnection<String, String> conn = null;
        try {
            String[] tokens = parseCommandArgs(commandLine);
            if (tokens.length == 0) return "";

            conn = redisClient.connect();
            RedisCommands<String, String> cmd = conn.sync();
            String cmdName = tokens[0].toUpperCase(Locale.ROOT);

            switch (cmdName) {
                case "INFO": {
                    String r = tokens.length > 1 ? cmd.info(tokens[1]) : cmd.info();
                    return r != null ? r : "";
                }
                case "TYPE": {
                    if (tokens.length < 2) return "unknown";
                    return cmd.type(tokens[1]).toString();
                }
                case "DBSIZE":
                    return String.valueOf(cmd.dbsize());
                case "PING": {
                    String r = cmd.ping();
                    return r != null ? r : "PONG";
                }
                case "ECHO":
                    return tokens.length > 1 ? String.join(" ", java.util.Arrays.copyOfRange(tokens, 1, tokens.length)) : "";
                case "KEYS": {
                    if (tokens.length < 2) return "";
                    return String.join("\n", cmd.keys(tokens[1]));
                }
                case "GET": {
                    if (tokens.length < 2) return "";
                    String s = cmd.get(tokens[1]);
                    return s != null ? s : "";
                }
                case "LRANGE": {
                    if (tokens.length < 4) return "";
                    return String.join("\n", cmd.lrange(tokens[1], Long.parseLong(tokens[2]), Long.parseLong(tokens[3])));
                }
                case "SMEMBERS": {
                    if (tokens.length < 2) return "";
                    return String.join("\n", cmd.smembers(tokens[1]));
                }
                case "HGETALL": {
                    if (tokens.length < 2) return "";
                    java.util.Map<String, String> map = cmd.hgetall(tokens[1]);
                    StringBuilder sb = new StringBuilder();
                    boolean first = true;
                    for (java.util.Map.Entry<String, String> e : map.entrySet()) {
                        if (!first) sb.append("\n");
                        first = false;
                        sb.append(e.getKey()).append(":").append(e.getValue());
                    }
                    return sb.toString();
                }
                case "HKEYS": {
                    if (tokens.length < 2) return "";
                    return String.join("\n", cmd.hkeys(tokens[1]));
                }
                case "HVALS": {
                    if (tokens.length < 2) return "";
                    return String.join("\n", cmd.hvals(tokens[1]));
                }
                case "CONFIG": {
                    if (tokens.length >= 3 && "GET".equalsIgnoreCase(tokens[1])) {
                        java.util.Map<String, String> map = cmd.configGet(tokens[2]);
                        StringBuilder sb = new StringBuilder();
                        boolean first = true;
                        for (java.util.Map.Entry<String, String> e : map.entrySet()) {
                            if (!first) sb.append("\n");
                            first = false;
                            sb.append(e.getKey()).append(" ").append(e.getValue());
                        }
                        return sb.toString();
                    }
                    if (tokens.length >= 4 && "SET".equalsIgnoreCase(tokens[1])) {
                        String r = cmd.configSet(tokens[2], tokens[3]);
                        return r != null ? r : "OK";
                    }
                    return "";
                }
                case "CLIENT": {
                    if (tokens.length >= 2 && "LIST".equalsIgnoreCase(tokens[1])) {
                        String r = cmd.clientList();
                        return r != null ? r : "";
                    }
                    return "";
                }
                default: {
                    try {
                        CommandArgs<String, String> args = new CommandArgs<>(io.lettuce.core.codec.StringCodec.UTF8);
                        for (int i = 1; i < tokens.length; i++) args.add(tokens[i]);
                        Object r = cmd.dispatch(CommandType.valueOf(cmdName),
                            new StatusOutput<>(io.lettuce.core.codec.StringCodec.UTF8), args);
                        if (r instanceof String) return (String) r;
                        return r != null ? r.toString() : "";
                    } catch (Exception e) {
                        return "(error) " + e.getMessage();
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[Redis-CLI] executeNative failed: {} - {}", commandLine, e.getMessage());
            return "(error) " + e.getMessage();
        } finally {
            if (conn != null) {
                try { conn.close(); } catch (Exception ignored) {}
            }
        }
    }

    private String[] parseCommandArgs(String line) {
        List<String> tokens = new ArrayList<>();
        boolean inQuote = false, inApostrophe = false;
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"' && !inApostrophe) inQuote = !inQuote;
            else if (c == '\'' && !inQuote) inApostrophe = !inApostrophe;
            else if (c == ' ' && !inQuote && !inApostrophe) {
                if (current.length() > 0) { tokens.add(current.toString()); current = new StringBuilder(); }
            } else current.append(c);
        }
        if (current.length() > 0) tokens.add(current.toString());
        return tokens.toArray(new String[0]);
    }

    private String[] parseCommand(String input) {
        List<String> parts = new ArrayList<>();
        boolean inQuote = false, inApostrophe = false;
        StringBuilder current = new StringBuilder();
        for (char c : input.toCharArray()) {
            if (c == '"' && !inApostrophe) inQuote = !inQuote;
            else if (c == '\'' && !inQuote) inApostrophe = !inApostrophe;
            else if (c == ' ' && !inQuote && !inApostrophe) {
                if (current.length() > 0) { parts.add(current.toString()); current = new StringBuilder(); }
            } else current.append(c);
        }
        if (current.length() > 0) parts.add(current.toString());
        return parts.toArray(new String[0]);
    }

    private String formatResult(Object result) {
        if (result == null) return "(nil)";
        String s = result.toString();
        return s.isEmpty() ? "(empty)" : s;
    }

    private void sendMessage(WebSocketSession session, String text) {
        try {
            if (session.isOpen()) session.sendMessage(new TextMessage(text));
        } catch (IOException e) { log.warn("[Redis-CLI] 发送消息失败: {}", e.getMessage()); }
    }

    private String buildHelp() {
        return "\r\n" + CLR_YELLOW + "=== FlowEngine Redis Web CLI 帮助 ===" + CLR_RESET + "\r\n" +
            "\r\n" +
            "  通用: PING | INFO [section] | DBSIZE | KEYS <pat> | SCAN [pat]\r\n" +
            "  String: GET/SET/DEL | EXISTS | INCR/DECR | STRLEN | APPEND\r\n" +
            "  List:   LRANGE <k> 0 -1 | LPUSH/RPUSH | LPOP/RPOP | LLEN\r\n" +
            "  Set:    SADD | SMEMBERS | SISMEMBER | SCARD\r\n" +
            "  Hash:   HSET/HGET | HGETALL | HLEN | HKEYS | HVALS\r\n" +
            "  事务:   MULTI | EXEC | DISCARD\r\n" +
            "\r\n" +
            // 20261017-chenweihua（O5）：把确认机制写进帮助——修好 CONFIRM_ 后必须让用户知道怎么用，
            // 并明示「会记审计日志」，让放行高危操作有对应的事后约束。
            "  高危命令: " + CLR_RED + "FLUSHDB / FLUSHALL / CONFIG / SHUTDOWN / DEBUG" + CLR_RESET + "\r\n" +
            "    直接输入会被拒绝；确认执行请加 CONFIRM_ 前缀，例如:\r\n" +
            "      CONFIRM_FLUSHALL\r\n" +
            "    高危命令不可逆，且每次执行都会记录审计日志（操作人+命令原文）\r\n" +
            "\r\n" +
            "  其他: HELP | QUIT(退出)\r\n" +
            "\r\n" +
            CLR_YELLOW + "================================" + CLR_RESET + "\r\n";
    }

    private static class SessionInfo {
        final WebSocketSession session;
        final List<String> queuedCommands;
        // 20261113-chenweihua：空闲超时判定依据，WS 线程写、清扫线程读，volatile 保证可见性
        volatile long lastActiveAt = System.currentTimeMillis();
        SessionInfo(WebSocketSession session, List<String> queuedCommands) {
            this.session = session;
            this.queuedCommands = queuedCommands;
        }
    }
}
