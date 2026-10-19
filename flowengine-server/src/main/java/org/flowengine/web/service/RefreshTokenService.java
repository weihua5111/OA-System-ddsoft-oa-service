package org.flowengine.web.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.dto.PostDTO;
import org.flowengine.common.core.domain.dto.RoleDTO;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.utils.ServletUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import java.io.Serial;
import java.io.Serializable;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 刷新令牌服务
 *
 * <p>access token 改为只在前端内存里存活后，刷新页面会丢失它，需要一个「用户拿不走、
 * 但浏览器会自动带上」的凭据来重新签发。refresh token 因此放在 HttpOnly cookie 里：
 * JS 读不到（XSS 无法窃取），但同源请求会自动携带（含 WS/SSE 握手）。</p>
 *
 * <p>服务端只认 Redis 里的记录，cookie 本身只是传输载体；登出或刷新时旧值立即作废，
 * 且每次刷新都会轮换，避免一个 refresh token 长期可复用。</p>
 *
 * <h3>存储格式（20261005-chenweihua 改造：消除 Kryo 序列化契约依赖）</h3>
 * <p>原实现把整个 {@link LoginUser} 交给 {@code RedisUtils.setCacheObject}，
 * 底层走 Redisson 默认的 {@code Kryo5Codec}。Kryo 的<strong>动态类 ID 注册表是每个 JVM 实例
 * 独立生成的</strong>：应用一重启（或部署多实例）ID 表就变了，重启前写入的 refresh token
 * 全部无法解码，{@code redeem()} 抛 {@code KryoException: Encountered unregistered class ID}
 * → 被兜底成 500，「刷新页面即掉登录」。</p>
 *
 * <p>现在改为 {@code StringRedisTemplate} + 应用自身的 {@code ObjectMapper} 存 JSON：
 * <ul>
 *   <li>JSON 字段按名字对应，不依赖任何运行时生成的 ID 表，<strong>重启、多实例、跨版本升级都稳定</strong>；</li>
 *   <li>与 {@code StepSettingCacheService} 的取舍一致（编解码两端同一个 Mapper，往返确定）；</li>
 *   <li>只存 {@link RefreshTokenSnapshot} 这个轻量快照（12 个字段），不存整个 LoginUser，
 *       顺带避免把 {@code token}/{@code ipaddr} 等敏感或易变字段塞进长期凭据。</li>
 * </ul>
 *
 * <h3>可用性（硬约定）</h3>
 * <p>{@link #redeem()} 内部对解码异常做防御：任何反序列化失败一律按「票据已失效」处理
 * （清脏键 + 返回 null），让调用方走「重新登录」的正常分支，而不是把脏数据升级成 500。
 * 注意「失效」时不清理浏览器里的 cookie —— 凭据的增删只跟随登录/登出，理由见
 * {@link #redeem()}。</p>
 *
 * <h3>凭据补发（20261020-chenweihua）</h3>
 * <p>本服务的 {@code /auth/login} 是唯一签发 cookie 的入口。统一登录中心（SSO）等
 * 「直接把 access token 交给前端」的登录路径绕过了它，浏览器里因此从来没有
 * {@code refresh_token} —— 页面一刷新 access token 就没了，冷启动探测 {@code /auth/refresh}
 * 必然 401。{@link #establish(LoginUser)} 就是给这类会话补票的入口，由前端在登录成功后
 * 调用。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    /** 刷新令牌的 cookie 名 */
    public static final String COOKIE_NAME = "refresh_token";

    private static final String KEY_PREFIX = "auth:refresh:";

    /**
     * 轮换宽限期的别名键前缀：{@code auth:refresh:alias:<旧令牌>} → 新令牌明文。
     *
     * <p>见 {@link #redeem()} 里的并发说明。</p>
     */
    private static final String ALIAS_PREFIX = "auth:refresh:alias:";

    /** 输家等待赢家写「旧→新」别名的总预算（毫秒），见 readRotatedSnapshotWithRetry */
    private static final long ALIAS_WAIT_MS = 200L;

    /** 别名重试间隔（毫秒） */
    private static final long ALIAS_RETRY_INTERVAL_MS = 10L;

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    /** 刷新令牌有效期（秒），默认 7 天；access token 应显著短于它 */
    @Value("${flowengine.auth.refresh-timeout:604800}")
    private long refreshTimeout;

    /** 续期签出的 access token 有效期（秒），默认 30 分钟，远短于刷新令牌 */
    @Value("${flowengine.auth.access-timeout:1800}")
    private long accessTimeout;

    /**
     * 签发刷新令牌：把登录用户快照写入 Redis 并下发给浏览器
     *
     * @param loginUser 刚登录成功的用户
     * @return 刷新令牌明文（仅用于日志/调试，浏览器侧由 cookie 承载）
     */
    public String issue(LoginUser loginUser) {
        if (loginUser == null) {
            return null;
        }
        // 轮换语义：同一浏览器重复登录时，先作废旧令牌，避免无限累积有效凭据
        revoke();
        String token = UUID.randomUUID().toString().replace("-", "");
        writeSnapshot(token, RefreshTokenSnapshot.from(loginUser));
        writeCookie(token, refreshTimeout);
        return token;
    }

    /**
     * 为「已经建立会话、但没走过本服务登录」的场景补发刷新票据（20261020-chenweihua）。
     *
     * <p>背景：统一登录中心（SSO）直接把 access token 交给前端，本服务的 {@code /auth/login}
     * 从未执行，{@code refresh_token} cookie 因此从未下发。前端的 access token 只活在内存里，
     * 刷新页面即丢失，此时冷启动只能去探测 {@code /auth/refresh} —— 浏览器没有 cookie，
     * 每次必然 401。本方法给这类会话补一张刷新票据，把冷启动续期接回正常链路。</p>
     *
     * <p>幂等：当前 cookie 已能对上 Redis 里的有效票据时直接返回，不重复轮换
     * （普通 {@code /auth/login} 路径已经下发过，避免多签发一张把刚下发的作废）。</p>
     *
     * @param loginUser 当前会话的登录用户
     * @return 最终生效的刷新令牌明文；{@code loginUser} 为空时返回 null
     */
    public String establish(LoginUser loginUser) {
        if (loginUser == null) {
            return null;
        }
        // 已有可用票据则不重复签发：readSnapshot 命中即说明浏览器手里这张仍然有效
        String existing = readCookie();
        if (existing != null && readSnapshot(existing) != null) {
            return existing;
        }
        return issue(loginUser);
    }

    /**
     * 用当前请求的 refresh cookie 换取登录用户，并轮换令牌
     *
     * <p><b>一次性消费 + 轮换宽限（20261009-chenweihua）</b></p>
     *
     * <p>旧实现是「查到即删、查不到就清 cookie」。前端有三条各自独立的换发路径
     * （守卫冷启动、请求层 401 重试、App.vue 续期定时器），并发时会把<b>同一个旧 cookie</b>
     * 发来两次：先到的那次消费成功并轮换出��张新 cookie，后到的那次查不到记录，
     * 于是走 {@code clearCookie()} —— 而浏览器的 {@code Set-Cookie} 是<b>按响应到达顺序</b>
     * 应用的，后到的这次响应一旦落地，就把前一次刚写出的新 cookie 抹成空值。
     * 前端于是拿到换发失败、判定会话失效、清掉登录态。用户侧表现是「已经登录了却
     * 偶尔被弹回登录页」，且刷新一下又好了 —— 典型的竞态特征。</p>
     *
     * <p>修法：消费旧令牌时留一条 {@code 旧令牌 → 新令牌} 的别名（存活期与刷新票据相同，
     * 见 {@link #writeAlias}）。重复请求命中别名就换回<b>同一张</b>新令牌（并重新下发
     * cookie），既不会作废对方，也仍然作废旧令牌本身。别名活到票据有效期，是为了兜住
     * 「换发响应丢包、浏览器始终攥着已被消费的旧令牌」这类必然掉登录的场景。</p>
     *
     * @return 登录用户；cookie 缺失或已失效（且不在宽限期内）时返回 null
     */
    public LoginUser redeem() {
        String token = readCookie();
        if (token == null) {
            return null;
        }

        // 🔴 20261014-chenweihua：消费旧令牌必须**原子**（GETDEL）。
        //
        // 原实现是「GET 快照 → DELETE 键」两步：前端有三条各自独立的续期路径
        // （守卫冷启动 / 请求层 401 重试 / 续期定时器），并发时会把同一个 cookie 发来两次，
        // 两步写法下两次都能读到快照 ⇒ 都通过 ⇒ 都执行 AuthController 里的
        // LoginHelper.login(...) ⇒ **同一账号并发写同一个 SaSession**（该对象被
        // PlusSaTokenDao 的 caffeine 本地缓存共享），一个线程在 Kryo 序列化 terminalList、
        // 另一个正在 addTerminal，实测抛
        // `KryoException: java.util.ConcurrentModificationException`（/auth/refresh 500，
        // 前端判定换发失败并清登录态）。GETDEL 保证只有一个赢家，从源头掐掉并发续期。
        RefreshTokenSnapshot snapshot = consumeSnapshot(token);
        if (snapshot == null) {
            // 没消费到：可能是并发重复请求（赢家已 GETDEL 掉旧令牌），也可能是真失效。
            // 宽限期内换回轮换后的那张新令牌。
            RefreshTokenSnapshot rotated = readRotatedSnapshotWithRetry(token);
            if (rotated != null) {
                String current = readAlias(token);
                writeCookie(current, refreshTimeout);
                return rotated.toLoginUser();
            }
            // 真正失效（过期/吊销/解码失败）。
            // 20261020-chenweihua：这里刻意**不再** clearCookie()。刷新凭据是客户端的资产，
            // 只该在「用户登出 / 重新登录」时被增删；后端在一次「查不到」上的单方面判定
            // （可能只是 Redis 抖了一下、票据正在别处轮换、或碰到脏数据）不该直接把浏览器里
            // 那份唯一凭据抹掉 —— 那会把一次本可自愈的探测变成必然失联。缺失的凭据由
            // {@link #establish(LoginUser)} 在登录后补齐，失效的凭据交由 TTL 自然淘汰。
            return null;
        }

        // 旧令牌已由 consumeSnapshot 原子删除（防重放），这里只负责发新的
        String next = UUID.randomUUID().toString().replace("-", "");
        writeSnapshot(next, snapshot);
        writeAlias(token, next);
        writeCookie(next, refreshTimeout);
        return snapshot.toLoginUser();
    }

    /** 刷新令牌有效期（秒），供登录响应回传给前端展示 */
    public long getRefreshTimeout() {
        return refreshTimeout;
    }

    /** 续期签出的 access token 有效期（秒） */
    public long getAccessTimeout() {
        return accessTimeout;
    }

    /** 吊销当前请求的刷新令牌（登出时调用） */
    public void revoke() {
        String token = readCookie();
        if (token != null) {
            try {
                stringRedisTemplate.delete(KEY_PREFIX + token);
            } catch (Exception e) {
                log.warn("[RefreshToken] 吊销失败（TTL 兜底）: {}", e.getMessage());
            }
        }
        clearCookie();
    }

    // ==================== 存取（JSON，重启安全） ====================

    /**
     * 记录「旧令牌已轮换为哪张新令牌」，存活期与刷新票据本身相同（20261020-chenweihua）。
     *
     * <p>为什么别名要和票据同寿命，而不是只留几十秒的宽限窗口：轮换是「消费旧 + 下发新」，
     * 而浏览器的 {@code Set-Cookie} 只有在那次换发响应真正抵达时才会生效。一旦响应在
     * 网络层丢掉（丢包、标签页在响应回来前被关、代理超时），浏览器手里仍攥着<b>旧</b>令牌，
     * 而旧令牌在服务端已被原子消费 —— 这时唯一的补救就是这张别名。别名若只活几十秒，
     * 用户过一会儿再回来，别名早过期，换发必然失败并强制重新登录；别名活到票据有效期，
     * 这条链就一直在，冷启动总能找回同一张新票据。</p>
     *
     * <p>安全性说明：别名只把「服务端已经轮换过一次的旧令牌」映射到它的<b>继任者</b>，
     * 也就是浏览器当时本来就该持有的那张 cookie，持有旧令牌者并未因此获得新的攻击面
     * （cookie 是 HttpOnly + SameSite=Lax，要拿到旧值先得读到 cookie 本身）。代价是
     * 「同一张旧令牌可被重放换取继任者」的窗口从几十秒拉长到票据有效期 —— 这是为
     * 「绝不因换发竞态/丢包而掉登录」刻意接受的取舍。</p>
     *
     * <p>失败仅记日志：写不进去只是退回并发会失败的老行为，不会让正常单请求换发受影响。</p>
     */
    private void writeAlias(String oldToken, String newToken) {
        try {
            stringRedisTemplate.opsForValue().set(ALIAS_PREFIX + oldToken, newToken,
                    Duration.ofSeconds(refreshTimeout));
        } catch (Exception e) {
            log.warn("[RefreshToken] 轮换别名写入失败（并发重复请求将失败）: {}", e.getMessage());
        }
    }

    /** 读回宽限期内旧令牌对应的新令牌；不在宽限期或读失败返回 null */
    private String readAlias(String oldToken) {
        try {
            String next = stringRedisTemplate.opsForValue().get(ALIAS_PREFIX + oldToken);
            return next == null || next.isBlank() ? null : next;
        } catch (Exception e) {
            log.warn("[RefreshToken] 轮换别名读取失败（按失效处理）: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 宽限期内重复请求携带的旧令牌所能换回的快照。
     *
     * <p>要连读两层：别名指向新令牌，再取新令牌的快照。任一层缺失都返回 null
     * （宁可让这次请求失败，也不要拿一份对不上的用户信息去签发令牌）。</p>
     */
    private RefreshTokenSnapshot readRotatedSnapshot(String oldToken) {
        String next = readAlias(oldToken);
        if (next == null) {
            return null;
        }
        return readSnapshot(next);
    }

    /**
     * 带短重试的「读轮换后快照」。
     *
     * <p>20261014-chenweihua：GETDEL 之后赢家与输家的时序变得紧凑 —— 赢家 GETDEL 旧令牌后
     * 还要经过「写新快照 + 写别名」两次 Redis 调用才把 {@code 旧→新} 别名落地，
     * 而输家几乎同时就来到这里查别名。没有重试的话，输家大概率落在那个几毫秒的窗口里，
     * 被判成「已失效」→ 清 cookie → 前端看到「换发失败、凭据已失效」并把登录态清掉，
     * 反而比改之前更容易掉登录。这里做有界重试覆盖这个窗口。</p>
     *
     * <p>代价可控：只在「旧令牌已被消费掉」这条分支上等待，最多
     * {@link #ALIAS_WAIT_MS} 毫秒；真正失效（过期/吊销）的请求会付出这段固定延迟，
     * 但那条路径本来就要跳登录页，用户感知不到。</p>
     */
    private RefreshTokenSnapshot readRotatedSnapshotWithRetry(String oldToken) {
        long deadline = System.currentTimeMillis() + ALIAS_WAIT_MS;
        RefreshTokenSnapshot rotated = readRotatedSnapshot(oldToken);
        while (rotated == null && System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(ALIAS_RETRY_INTERVAL_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            rotated = readRotatedSnapshot(oldToken);
        }
        return rotated;
    }

    /**
     * 写入登录用户快照。
     * <p>失败仅记日志：刷新令牌是「附加能力」，写不进去最多让用户下次多登一次，
     * 不能反过来阻断登录主流程。
     */
    private void writeSnapshot(String token, RefreshTokenSnapshot snapshot) {
        try {
            String json = objectMapper.writeValueAsString(snapshot);
            stringRedisTemplate.opsForValue().set(KEY_PREFIX + token, json,
                    Duration.ofSeconds(refreshTimeout));
        } catch (Exception e) {
            log.warn("[RefreshToken] 快照写入失败（忽略）: {}", e.getMessage());
        }
    }

    /**
     * 读取登录用户快照。
     *
     * <p>关键的防御点：<b>任何</b>读取/解码异常都按「未命中」返回 null，
     * 绝不向外抛——否则会被全局异常处理器兜底成 500，
     * 前端拿到 500 又无法判断该不该跳登录页，问题现场更难定位。</p>
     *
     * <p>注意这里刻意用 try/catch 而非依赖 RedisUtils：即便将来换回 Redisson 编解码器，
     * 旧格式的脏数据也只会被静默丢弃，不会再次引发 500。</p>
     */
    private RefreshTokenSnapshot readSnapshot(String token) {
        String json;
        try {
            json = stringRedisTemplate.opsForValue().get(KEY_PREFIX + token);
        } catch (Exception e) {
            log.warn("[RefreshToken] 读取失败（按失效处理）: {}", e.getMessage());
            return null;
        }
        return decodeSnapshot(json, token);
    }

    /**
     * 原子地「读取并消费」旧令牌（GETDEL），返回快照；未命中或异常返回 null。
     *
     * <p>为什么必须是 GETDEL：这是「一次性消费」唯一能成立的前提。GET + DELETE 两步写法下，
     * 同一个 cookie 的并发请求会双双读到快照、双双通过，除了让一次性刷新令牌被二次使用
     * （重放防护失效），还会让同一账号并发执行登录 → 并发写共享的 SaSession →
     * Kryo 序列化撞上 ConcurrentModificationException。详见 {@link #redeem()}。</p>
     */
    private RefreshTokenSnapshot consumeSnapshot(String token) {
        String json;
        try {
            json = stringRedisTemplate.opsForValue().getAndDelete(KEY_PREFIX + token);
        } catch (Exception e) {
            log.warn("[RefreshToken] 原子消费失败（按失效处理）: {}", e.getMessage());
            return null;
        }
        return decodeSnapshot(json, token);
    }

    /**
     * 解码快照 JSON；格式不兼容（历史 Kryo 脏数据）时清掉脏键并按「未命中」处理。
     */
    private RefreshTokenSnapshot decodeSnapshot(String json, String token) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, RefreshTokenSnapshot.class);
        } catch (Exception e) {
            // 兼容历史遗留：旧版本用 Kryo 写过整个 LoginUser，格式不兼容，这里会解码失败。
            // 视为票据失效并清掉脏键，让用户重新登录即可（不再升级为 500）。
            log.warn("[RefreshToken] 快照解码失败，按失效处理并清除脏键: {}", e.getMessage());
            try {
                stringRedisTemplate.delete(KEY_PREFIX + token);
            } catch (Exception ignored) {
                // 删除失败也有 TTL 兜底，无需处理
            }
            return null;
        }
    }

    // ==================== cookie ====================

    private String readCookie() {
        HttpServletRequest request = ServletUtils.getRequest();
        if (request == null || request.getCookies() == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            if (COOKIE_NAME.equals(cookie.getName())) {
                String value = cookie.getValue();
                return value == null || value.isBlank() ? null : value;
            }
        }
        return null;
    }

    private void writeCookie(String token, long ttl) {
        HttpServletResponse response = ServletUtils.getResponse();
        if (response == null) {
            return;
        }
        // 仅 HTTPS 下加 Secure，否则本地 http 访问会被浏览器直接丢弃
        boolean secure = isHttps();
        ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, token)
            .httpOnly(true)
            .secure(secure)
            // Lax 已经挡掉跨站 POST 携带 cookie，是关闭全局 cookie 鉴权后的兜底 CSRF 防线
            .sameSite("Lax")
            .path("/")
            .maxAge(Duration.ofSeconds(ttl))
            .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void clearCookie() {
        HttpServletResponse response = ServletUtils.getResponse();
        if (response == null) {
            return;
        }
        ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, "")
            .httpOnly(true)
            .secure(isHttps())
            .sameSite("Lax")
            .path("/")
            .maxAge(Duration.ZERO)
            .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private boolean isHttps() {
        HttpServletRequest request = ServletUtils.getRequest();
        if (request == null) {
            return false;
        }
        // 反向代理后 scheme 通常是 http，需看转发头
        String forwarded = request.getHeader("X-Forwarded-Proto");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim().equalsIgnoreCase("https");
        }
        return "https".equalsIgnoreCase(request.getScheme());
    }

    /**
     * 刷新令牌的登录用户快照 —— 存 Redis 的 JSON 载体。
     *
     * <p>为什么单独建一个类、而不是直接序列化 {@link LoginUser}：
     * <ul>
     *   <li><b>字段收敛</b>：只保留续期确实要用的字段。{@code token} 是 access token 明文，
     *       不该被塞进一个 7 天有效的长期凭据里；{@code ipaddr}/{@code browser} 等审计字段
     *       会随续期时的真实请求变化，缓存旧值反而误导。</li>
     *   <li><b>集合类型安全</b>：{@code LoginUser} 的 {@code menuPermission}/{@code rolePermission}
     *       是 {@code Set<String>}，Jackson 反序列化到 {@code Set} 字段需要显式类型信息，
     *       纯 JSON 往返容易退化成 {@code LinkedHashSet} 甚至报错。这里用 {@code List} 承载，
     *       还原时再包成 {@code HashSet}，编解码完全确定。</li>
     *   <li>新增字段不会影响旧数据解码（未知字段忽略、缺失字段为 null）。</li>
     * </ul>
     */
    @Data
    @NoArgsConstructor
    public static class RefreshTokenSnapshot implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private String tenantId;
        private Long userId;
        private Long deptId;
        private String deptCategory;
        private String deptName;
        private String userType;
        private String username;
        private String nickname;
        private List<String> menuPermission;
        private List<String> rolePermission;
        private List<RoleDTO> roles;
        private List<PostDTO> posts;
        private Long roleId;
        private String clientKey;
        private String clientId;
        private String deviceType;
        private Long loginTime;

        /** 从登录用户提取快照 */
        static RefreshTokenSnapshot from(LoginUser user) {
            RefreshTokenSnapshot s = new RefreshTokenSnapshot();
            s.tenantId = user.getTenantId();
            s.userId = user.getUserId();
            s.deptId = user.getDeptId();
            s.deptCategory = user.getDeptCategory();
            s.deptName = user.getDeptName();
            s.userType = user.getUserType();
            s.username = user.getUsername();
            s.nickname = user.getNickname();
            s.menuPermission = toList(user.getMenuPermission());
            s.rolePermission = toList(user.getRolePermission());
            s.roles = user.getRoles();
            s.posts = user.getPosts();
            s.roleId = user.getRoleId();
            s.clientKey = user.getClientKey();
            s.clientId = user.getClientId();
            s.deviceType = user.getDeviceType();
            s.loginTime = user.getLoginTime();
            return s;
        }

        /** 还原成登录用户，供 {@code LoginHelper.login()} 重新签发 access token */
        LoginUser toLoginUser() {
            LoginUser user = new LoginUser();
            user.setTenantId(tenantId);
            user.setUserId(userId);
            user.setDeptId(deptId);
            user.setDeptCategory(deptCategory);
            user.setDeptName(deptName);
            user.setUserType(userType);
            user.setUsername(username);
            user.setNickname(nickname);
            user.setMenuPermission(toSet(menuPermission));
            user.setRolePermission(toSet(rolePermission));
            user.setRoles(roles);
            user.setPosts(posts);
            user.setRoleId(roleId);
            user.setClientKey(clientKey);
            user.setClientId(clientId);
            user.setDeviceType(deviceType);
            user.setLoginTime(loginTime);
            // expireTime/ipaddr/browser/os 不还原：它们要么由本次续期重新计算，
            // 要么是续期请求自己的上下文，缓存的旧值没有意义。
            return user;
        }

        private static List<String> toList(Set<String> set) {
            return set == null ? null : new ArrayList<>(set);
        }

        private static Set<String> toSet(List<String> list) {
            return list == null ? null : new HashSet<>(list);
        }
    }
}
