package org.flowengine.common.redis.diagnostics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Redis 连接失败诊断器
 * <p>
 * 背景：Redisson 把「密码错」「没设密码」「真连不上」全都报成同一句
 * {@code Unable to connect to Redis server}，极具误导性。
 * 本类的做法是：出问题时**自己再连一次** Redis，按 RESP 协议发 PING / AUTH / SELECT，
 * 用服务端的真实回话反推失败原因，然后输出白话结论 + 修复建议。
 *
 * @author 陈伟华
 */
public final class RedisConnectionDiagnostics {

    private static final Logger log = LoggerFactory.getLogger(RedisConnectionDiagnostics.class);

    /** 探测超时，诊断阶段不宜拖太久 */
    private static final int PROBE_TIMEOUT_MS = 3000;

    private RedisConnectionDiagnostics() {
    }

    /**
     * 诊断 Redis 连接失败的真实原因
     *
     * @param target 连接目标（地址、库号、密码）
     * @param cause  原始异常，仅作为兜底依据
     */
    public static RedisDiagnosis diagnose(RedisTarget target, Throwable cause) {
        String fallback = (cause == null) ? "" : String.valueOf(cause.getMessage());
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(InetAddress.getByName(target.host()), target.port()),
                    PROBE_TIMEOUT_MS);
            socket.setSoTimeout(PROBE_TIMEOUT_MS);

            if (target.hasPassword()) {
                // 注意顺序：Redis 一旦开启密码保护，AUTH 之前任何命令都会回 NOAUTH，
                // 所以配了密码时必须先认证，不能用 PING 预判。
                String auth = send(socket, "AUTH", target.password());
                if (auth.startsWith("+OK")) {
                    if (target.database() > 0) {
                        String select = send(socket, "SELECT", String.valueOf(target.database()));
                        if (select.startsWith("-ERR")) {
                            return build(RedisFailureKind.DB_OUT_OF_RANGE, target, select);
                        }
                    }
                    // 连得上、密码也对，那问题不在这两项
                    return build(RedisFailureKind.UNKNOWN, target, fallback);
                }
                if (contains(auth, "no password is set")) {
                    return build(RedisFailureKind.PASSWORD_UNNECESSARY, target, auth);
                }
                return build(RedisFailureKind.PASSWORD_WRONG, target, auth);
            }

            // 没配密码：直接发 PING，看服务端怎么回
            String ping = send(socket, "PING");
            if (contains(ping, "NOAUTH")) {
                return build(RedisFailureKind.AUTH_REQUIRED_NOT_PROVIDED, target, ping);
            }
            if (contains(ping, "DENIED") || contains(ping, "protected mode")) {
                return build(RedisFailureKind.PROTECTED_MODE, target, ping);
            }
            if (contains(ping, "max number of clients")) {
                return build(RedisFailureKind.MAX_CLIENTS, target, ping);
            }

            // 无密码也能 PING 通，说明基础连接是好的
            return build(RedisFailureKind.UNKNOWN, target, fallback);

        } catch (UnknownHostException e) {
            return build(RedisFailureKind.HOST_UNKNOWN, target, String.valueOf(e.getMessage()));
        } catch (ConnectException e) {
            return build(RedisFailureKind.PORT_UNREACHABLE, target, String.valueOf(e.getMessage()));
        } catch (SocketTimeoutException e) {
            return build(RedisFailureKind.TIMEOUT, target, String.valueOf(e.getMessage()));
        } catch (IOException e) {
            return build(RedisFailureKind.PORT_UNREACHABLE, target, String.valueOf(e.getMessage()));
        }
    }

    /**
     * 在异常链中找出 Redis 相关的那一个异常，找不到返回 null
     */
    public static Throwable findRedisFailure(Throwable root) {
        Throwable current = root;
        int depth = 0;
        while (current != null && depth++ < 20) {
            String className = current.getClass().getName();
            if (className.contains("redis") || className.contains("Redis")
                    || className.contains("Redisson") || className.contains("lettuce")) {
                return current;
            }
            String message = current.getMessage();
            if (message != null && (message.contains("Unable to connect to Redis")
                    || message.contains("NOAUTH")
                    || message.contains("WRONGPASS")
                    || message.contains("RedisConnectionException"))) {
                return current;
            }
            current = current.getCause();
        }
        return null;
    }

    /**
     * 渲染成人能看懂的诊断报告（保留原始异常，方便对照）
     */
    public static String render(RedisDiagnosis diagnosis, RedisTarget target, String component, Throwable cause) {
        StringBuilder sb = new StringBuilder();
        String line = "=".repeat(66);
        sb.append(line).append('\n');
        sb.append("                   Redis 连接失败 · 白话诊断                   \n");
        sb.append(line).append('\n');

        if (component != null && !component.isEmpty()) {
            sb.append("【出问题的组件】").append(component).append('\n');
        }
        sb.append("【连接信息    】地址 ").append(target.address())
                .append("  库号 database=").append(target.database())
                .append('\n');
        sb.append("              密码 ").append(target.hasPassword()
                ? "已配置 (" + target.maskedPassword() + ")"
                : "未配置").append('\n');

        sb.append('\n').append("【一句话结论】\n  ").append(diagnosis.headline()).append('\n');
        sb.append('\n').append("【为什么这么判断】\n  ").append(diagnosis.detail()).append('\n');

        if (diagnosis.evidence() != null && !diagnosis.evidence().isEmpty()) {
            sb.append('\n').append("【依据】\n  ").append(diagnosis.evidence()).append('\n');
        }

        sb.append('\n').append("【怎么修】\n");
        for (int i = 0; i < diagnosis.fixes().size(); i++) {
            sb.append("  ").append(i + 1).append(") ").append(diagnosis.fixes().get(i)).append('\n');
        }

        sb.append('\n').append("【提示】\n")
                .append("  \"Unable to connect to Redis server\" 不一定是真的连不上，\n")
                .append("  Redisson 会把「密码错 / 没设密码 / 库号错」也报成这一句，\n")
                .append("  上面的结论是实际连上 Redis 问出来的，以它为准。\n");

        if (cause != null) {
            sb.append('\n').append("【原始异常】\n  ")
                    .append(cause.getClass().getName()).append(": ")
                    .append(cause.getMessage()).append('\n');
        }
        sb.append(line);
        return sb.toString();
    }

    /**
     * 把诊断报告打到日志（ERROR 级别），保证控制台一定能看到
     */
    public static void logDiagnosis(RedisDiagnosis diagnosis, RedisTarget target, String component, Throwable cause) {
        log.error("{}{}", System.lineSeparator(), render(diagnosis, target, component, cause));
    }

    private static RedisDiagnosis build(RedisFailureKind kind, RedisTarget target, String evidence) {
        return new RedisDiagnosis(kind, headline(kind, target), detail(kind, target), evidence, fixes(kind, target));
    }

    private static String headline(RedisFailureKind kind, RedisTarget target) {
        return switch (kind) {
            case PORT_UNREACHABLE ->
                    "Redis 压根连不上 —— " + target.address() + " 上没有任何服务在监听（多半是 Redis 没启动，或地址/端口写错了）";
            case HOST_UNKNOWN ->
                    "主机名 '" + target.host() + "' 解析不了 —— spring.data.redis.host 配错了";
            case TIMEOUT ->
                    "找得到 Redis，但它不搭理 —— 连接超时（Redis 卡死、负载过高，或网络不通）";
            case AUTH_REQUIRED_NOT_PROVIDED ->
                    "密码没填 —— Redis 服务端要求输密码，但项目配置里密码是空的";
            case PASSWORD_WRONG ->
                    "密码错了 —— 项目配的密码和 Redis 服务端的 requirepass 对不上";
            case PASSWORD_UNNECESSARY ->
                    "多此一举 —— Redis 服务端根本没设密码，项目却带着密码去连，被拒了";
            case PROTECTED_MODE ->
                    "Redis 开了保护模式，把本项目的连接挡在外面了";
            case DB_OUT_OF_RANGE ->
                    "库号 database=" + target.database() + " 超出 Redis 允许的范围";
            case MAX_CLIENTS ->
                    "Redis 连接数已经打满，本项目挤不进去了";
            case UNKNOWN ->
                    "Redis 是通的、密码也对，但创建客户端还是失败了 —— 原因不在这两项，请看原始异常";
        };
    }

    private static String detail(RedisFailureKind kind, RedisTarget target) {
        return switch (kind) {
            case PORT_UNREACHABLE ->
                    "向 " + target.address() + " 发起 TCP 连接被直接拒绝。";
            case HOST_UNKNOWN ->
                    "操作系统无法把 '" + target.host() + "' 解析成 IP 地址。";
            case TIMEOUT ->
                    "TCP 已建立但在 " + PROBE_TIMEOUT_MS + "ms 内没有收到 Redis 响应。";
            case AUTH_REQUIRED_NOT_PROVIDED ->
                    "项目没有配置密码，连上后发 PING，Redis 回了 NOAUTH，说明服务端开了密码保护。";
            case PASSWORD_WRONG ->
                    "连上后发 AUTH，Redis 拒绝了这次认证。";
            case PASSWORD_UNNECESSARY ->
                    "连上后发 AUTH，Redis 明确回复「服务端没有设置密码」。";
            case PROTECTED_MODE ->
                    "Redis 回话中提示处于 protected mode，只接受本机连接。";
            case DB_OUT_OF_RANGE ->
                    "认证已通过，但切换到 database=" + target.database() + " 被拒绝。";
            case MAX_CLIENTS ->
                    "Redis 回复已达到最大客户端连接数。";
            case UNKNOWN ->
                    "已实际连上 Redis，并完成 "
                            + (target.hasPassword()
                            ? "AUTH 认证" + (target.database() > 0 ? "与库切换" : "")
                            : "PING")
                            + "校验，均未报错，所以问题不在地址或密码。";
        };
    }

    private static List<String> fixes(RedisFailureKind kind, RedisTarget target) {
        List<String> fixes = new ArrayList<>();
        String address = target.address();
        switch (kind) {
            case PORT_UNREACHABLE -> {
                fixes.add("启动 Redis：Windows 上到「服务」里把 Redis 服务启动；"
                        + "或直接运行 redis-server.exe");
                fixes.add("确认地址和端口没写错：当前是 " + address
                        + "，可用 netstat -ano | findstr " + target.port() + " 检查是否在监听");
                fixes.add("如果 Redis 跑在别的机器/容器里，检查它的 bind 配置以及防火墙是否放行");
            }
            case HOST_UNKNOWN -> {
                fixes.add("把 spring.data.redis.host 改成正确的主机名，或者直接写成 IP 地址");
                fixes.add("检查本机的 hosts 文件 / DNS 是否能解析 '" + target.host() + "'");
            }
            case TIMEOUT -> {
                fixes.add("检查 Redis 是否卡死或负载过高（redis-cli 连上去执行 INFO 看看）");
                fixes.add("适当调大 spring.data.redis.timeout（当前诊断用了 " + PROBE_TIMEOUT_MS + "ms）");
                fixes.add("检查网络是否丢包，尤其是 Redis 在远端时");
            }
            case AUTH_REQUIRED_NOT_PROVIDED -> {
                fixes.add("把 Redis 的密码填进配置：spring.data.redis.password，"
                        + "同时也要填 redisson.singleServerConfig.password（两处必须一致）");
                fixes.add("查看 Redis 当前密码：redis-cli CONFIG GET requirepass");
                fixes.add("如果不需要密码，也可以在 Redis 端执行 CONFIG SET requirepass \"\" 去掉");
            }
            case PASSWORD_WRONG -> {
                fixes.add("核对两处配置的密码是否一致：spring.data.redis.password "
                        + "与 redisson.singleServerConfig.password");
                fixes.add("在 Redis 端核对真实密码：redis-cli -a <密码> CONFIG GET requirepass");
                fixes.add("注意密码里如果有特殊字符（@ : # 等），在 yml 里要用引号包起来");
            }
            case PASSWORD_UNNECESSARY -> {
                fixes.add("方案A（推荐）：给 Redis 设上这个密码 —— "
                        + "redis-cli -h " + target.host() + " -p " + target.port()
                        + " CONFIG SET requirepass <密码>，再执行 CONFIG REWRITE 持久化");
                fixes.add("方案B：让项目别带密码 —— 把 application-dev.yml 里的 "
                        + "spring.data.redis.password 和 redisson.singleServerConfig.password 置空");
                fixes.add("两个方案选一个就行，关键是要让「项目配置」和「Redis 服务端」两边一致");
            }
            case PROTECTED_MODE -> {
                fixes.add("在 redis.conf 里设置 protected-mode no，并把 bind 改成 0.0.0.0 或指定 IP");
                fixes.add("更推荐的做法：直接给 Redis 设置密码（requirepass），保护模式会自动放行");
            }
            case DB_OUT_OF_RANGE -> {
                fixes.add("把 spring.data.redis.database 调小（默认 0）");
                fixes.add("或在 redis.conf 里调大 databases 数量后重启 Redis");
            }
            case MAX_CLIENTS -> {
                fixes.add("调大 Redis 的 maxclients，或者减少本项目占用的连接数");
                fixes.add("检查是否有其他程序占满了 Redis 连接：redis-cli INFO clients");
            }
            case UNKNOWN -> {
                fixes.add("地址和密码都已验证通过，请直接看下面的原始异常堆栈定位问题");
                fixes.add("常见情况：Redis 版本与 Redisson 客户端不兼容、序列化配置错误、"
                        + "或 Redisson 依赖的 Netty 组件冲突");
            }
        }
        return fixes;
    }

    private static boolean contains(String text, String keyword) {
        return text != null && text.contains(keyword);
    }

    /**
     * 按 RESP 协议发一条命令，返回服务端的首行回话
     */
    private static String send(Socket socket, String... args) throws IOException {
        StringBuilder command = new StringBuilder();
        command.append('*').append(args.length).append("\r\n");
        for (String arg : args) {
            byte[] bytes = arg.getBytes(StandardCharsets.UTF_8);
            command.append('$').append(bytes.length).append("\r\n").append(arg).append("\r\n");
        }
        OutputStream out = socket.getOutputStream();
        out.write(command.toString().getBytes(StandardCharsets.UTF_8));
        out.flush();
        return readLine(socket);
    }

    private static String readLine(Socket socket) throws IOException {
        InputStream in = socket.getInputStream();
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') {
                break;
            }
            if (c != '\r') {
                buffer.write(c);
            }
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }
}
