package org.flowengine.web.service;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.utils.ServletUtils;
import org.flowengine.common.redis.utils.RedisUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import java.time.Duration;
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
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    /** 刷新令牌的 cookie 名 */
    public static final String COOKIE_NAME = "refresh_token";

    private static final String KEY_PREFIX = "auth:refresh:";

    /** 刷新令牌有效期（秒），默认 7 天；access token 应显著短于它 */
    @Value("${flowengine.auth.refresh-timeout:604800}")
    private long refreshTimeout;

    /** 续期签出的 access token 有效期（秒），默认 30 分钟，远短于刷新令牌 */
    @Value("${flowengine.auth.access-timeout:1800}")
    private long accessTimeout;

    /**
     * 签发刷新令牌：写入 Redis 并下发给浏览器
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
        RedisUtils.setCacheObject(KEY_PREFIX + token, loginUser, refreshTimeout, TimeUnit.SECONDS);
        writeCookie(token, refreshTimeout);
        return token;
    }

    /**
     * 用当前请求的 refresh cookie 换取登录用户，并轮换令牌
     *
     * @return 登录用户；cookie 缺失或已失效时返回 null
     */
    public LoginUser redeem() {
        String token = readCookie();
        if (token == null) {
            return null;
        }
        LoginUser loginUser = RedisUtils.getCacheObject(KEY_PREFIX + token);
        if (loginUser == null) {
            // cookie 还在但服务端记录已过期/被吊销，顺手清掉浏览器里的残留
            clearCookie();
            return null;
        }
        // 一次性消费：旧令牌立刻作废，再发新的，防止重放
        RedisUtils.deleteObject(KEY_PREFIX + token);
        String next = UUID.randomUUID().toString().replace("-", "");
        RedisUtils.setCacheObject(KEY_PREFIX + next, loginUser, refreshTimeout, TimeUnit.SECONDS);
        writeCookie(next, refreshTimeout);
        return loginUser;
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
            RedisUtils.deleteObject(KEY_PREFIX + token);
        }
        clearCookie();
    }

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
}
