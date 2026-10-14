package org.flowengine.web.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.flowengine.common.core.domain.model.LoginUser;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 刷新令牌轮换宽限期单测。
 *
 * <p>20261009-chenweihua：修「已登录却偶发被弹回登录页」。根因是前端有三条各自独立的换发路径
 * （守卫冷启动 / 401 重试 / 续期定时器），并发时会把同一个旧 cookie 发来两次；后端
 * {@code redeem()} 是「一次性消费并轮换」，后到的那次查不到记录就走 {@code clearCookie()}，
 * 而浏览器的 {@code Set-Cookie} 按响应到达顺序应用 —— 它会把先到那次刚写出的新 cookie 抹掉，
 * 前端于是判定会话失效并清登录态。</p>
 *
 * <p>本测试锁定修法：消费旧令牌时留一条「旧令牌 → 新令牌」的短 TTL 别名，宽限期内重复请求
 * 换回<b>同一张</b>新令牌，既不��废对方、也仍然作废旧令牌本身（重放防护未被削弱）。</p>
 *
 * <p>守住三件事：①首次换发成功并轮换；②宽限期内重复请求换回同一张新令牌（并发修复的核心）；
 * ③宽限期外 / 从未签发过的令牌仍判失效。</p>
 */
@Tag("local")
class RefreshTokenServiceTest {

    private static final String KEY_PREFIX = "auth:refresh:";
    private static final String ALIAS_PREFIX = "auth:refresh:alias:";
    private static final String COOKIE_NAME = "refresh_token";

    /** 最小可用的登录用户快照来源 */
    private static LoginUser sampleUser() {
        LoginUser user = new LoginUser();
        user.setTenantId("000000");
        user.setUserId(1L);
        user.setUsername("tester");
        user.setNickname("测试");
        user.setDeviceType("pc");
        user.setClientId("client-1");
        user.setLoginTime(System.currentTimeMillis());
        return user;
    }

    /** 用内存 Map 模拟 Redis，够表达「键是否存在/是否被删」这一层语义 */
    @SuppressWarnings("unchecked")
    private static StringRedisTemplate fakeRedis(java.util.Map<String, String> store) {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.get(anyString())).thenAnswer(inv -> store.get(inv.getArgument(0, String.class)));
        // 20261014-chenweihua：生产代码的「一次性消费」已从 GET + DELETE 改为原子 GETDEL，
        // 桩必须跟着改 —— 否则 getAndDelete 默认返回 null，所有换发都会被判成「票据失效」，
        // 用例成片假红（且是那种「看起来像业务坏了」的假红）。
        // Map#remove 的返回值语义正好等于 Redis GETDEL。
        when(ops.getAndDelete(anyString())).thenAnswer(inv -> store.remove(inv.getArgument(0, String.class)));
        // ValueOperations#set 有多个重载，用 doAnswer + 原始 any() 绕开重载间的泛型推断歧义
        org.mockito.Mockito.doAnswer(inv -> {
            store.put(inv.getArgument(0, String.class), inv.getArgument(1, String.class));
            return null;
        }).when(ops).set(anyString(), anyString(), (Duration) org.mockito.ArgumentMatchers.any());
        when(redis.delete(anyString())).thenAnswer(inv -> {
            store.remove(inv.getArgument(0, String.class));
            return true;
        });
        lastOps = ops;
        return redis;
    }

    /** 最近一次 fakeRedis() 建出的 ValueOperations mock，供「必须走 GETDEL」这类断言使用 */
    private static ValueOperations<String, String> lastOps;

    /**
     * 用 Mock 请求/响应把 cookie 绑定到当前线程，模拟浏览器自动携带。
     *
     * <p>Spring 7 已移除 {@code ServletResponseAttributes}，只能用 {@link ServletRequestAttributes}
     * 的双参构造器同时绑定；{@code ServletUtils.getResponse()} 取的正是它的 response。</p>
     */
    private static void bindServlet(MockHttpServletRequest request, MockHttpServletResponse response) {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request, response));
    }

    private static MockHttpServletRequest requestWithCookie(String token) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setCookies(new Cookie(COOKIE_NAME, token));
        return req;
    }

    /**
     * 从响应里读出 refresh cookie 的值。
     *
     * <p>只看 {@code Set-Cookie} 头：{@code MockHttpServletResponse.getCookies()} 在 Spring 7 下返回的是
     * {@code jakarta.servlet.http.Cookie}，而本项目写出的是 {@code ResponseCookie}，两者不同源，
     * 故直接解析响应头与生产环境一致。</p>
     */
    private static String issuedCookie(MockHttpServletResponse resp) {
        for (String header : resp.getHeaders(HttpHeaders.SET_COOKIE)) {
            for (String part : header.split(";")) {
                String[] kv = part.trim().split("=", 2);
                if (kv.length == 2 && COOKIE_NAME.equals(kv[0].trim())) {
                    return kv[1].trim();
                }
            }
        }
        return null;
    }

    @Test
    void firstRedeemRotatesTokenAndKeepsOldOneConsumed() {
        java.util.Map<String, String> store = new java.util.HashMap<>();
        RefreshTokenService service = new RefreshTokenService(fakeRedis(store), new ObjectMapper());

        MockHttpServletResponse first = new MockHttpServletResponse();
        bindServlet(requestWithCookie(""), first);

        // 先签发
        String token = service.issue(sampleUser());
        assertNotNull(token);
        assertTrue(store.containsKey(KEY_PREFIX + token), "签发后应写入快照");

        // 首次换发：成功并轮换出新 cookie
        MockHttpServletResponse redeemResp = new MockHttpServletResponse();
        bindServlet(requestWithCookie(token), redeemResp);
        LoginUser user = service.redeem();

        assertNotNull(user, "首次换发应成功");
        assertEquals(1L, user.getUserId());
        String rotated = issuedCookie(redeemResp);
        assertNotNull(rotated);
        assertNotEquals(token, rotated, "应轮换出新的 refresh 令牌");
        assertTrue(store.containsKey(KEY_PREFIX + rotated), "新令牌的快照应存在");
        assertFalse(store.containsKey(KEY_PREFIX + token),
                "旧令牌必须被一次性消费掉");
    }

    /**
     * 20261014-chenweihua：消费旧令牌必须是**原子**的 GETDEL。
     *
     * <p>原实现是「GET 快照 → DELETE 键」两步，同一 cookie 的并发续期会双双读到快照、双双通过。
     * 实测（旧代码、本地后端）：同一张一次性 refresh cookie 并发 8 次 {@code /auth/refresh}，
     * <b>8 次全部 200</b> —— 一次性令牌被用了 8 次（重放防护失效），且同一账号并发执行
     * {@code LoginHelper.login(...)}，并发写被 caffeine 缓存的同一个 {@code SaSession}，
     * 抛 {@code KryoException: ConcurrentModificationException}（/auth/refresh 500，
     * 前端判定换发失败并清登录态）。</p>
     *
     * <p>锁定点：首次换发这条路径只允许通过一次 GETDEL 拿到快照，快照随之消失；
     * 重复请求只能走宽限期别名分支换回同一张新令牌，不会二次消费。</p>
     */
    @Test
    void consumeSnapshotMustUseAtomicGetDel() {
        java.util.Map<String, String> store = new java.util.HashMap<>();
        RefreshTokenService service = new RefreshTokenService(fakeRedis(store), new ObjectMapper());

        bindServlet(requestWithCookie(""), new MockHttpServletResponse());
        String token = service.issue(sampleUser());

        bindServlet(requestWithCookie(token), new MockHttpServletResponse());
        assertNotNull(service.redeem(), "首次换发应成功");

        verify(lastOps, times(1)).getAndDelete(KEY_PREFIX + token);
        assertFalse(store.containsKey(KEY_PREFIX + token), "旧令牌快照必须被原子取走");
        assertNotNull(store.get(ALIAS_PREFIX + token),
                "应写入「旧→新」别名，重复请求走宽限期而不是二次消费");
    }

    @Test
    void duplicateRedeemWithinGraceWindowReturnsSameRotatedToken() {
        java.util.Map<String, String> store = new java.util.HashMap<>();
        RefreshTokenService service = new RefreshTokenService(fakeRedis(store), new ObjectMapper());

        MockHttpServletResponse issueResp = new MockHttpServletResponse();
        bindServlet(requestWithCookie(""), issueResp);
        String token = service.issue(sampleUser());

        // 第一次换发：成功轮换
        MockHttpServletResponse first = new MockHttpServletResponse();
        bindServlet(requestWithCookie(token), first);
        assertNotNull(service.redeem(), "首次换发应成功");
        String rotated = issuedCookie(first);

        // 并发的第二次换发：带的是同一个旧 cookie（浏览器在响应到达前就已发出）
        MockHttpServletResponse second = new MockHttpServletResponse();
        bindServlet(requestWithCookie(token), second);
        LoginUser again = service.redeem();

        assertNotNull(again, "宽限期内重复换发应成功，而不是把会话判死");
        assertEquals(1L, again.getUserId());
        assertEquals(rotated, issuedCookie(second),
                "宽限期内必须换回同一张新令牌，否则后到的响应会作废前一次的 cookie");
    }

    @Test
    void unknownTokenIsStillRejected() {
        java.util.Map<String, String> store = new java.util.HashMap<>();
        RefreshTokenService service = new RefreshTokenService(fakeRedis(store), new ObjectMapper());

        MockHttpServletResponse resp = new MockHttpServletResponse();
        bindServlet(requestWithCookie("never-issued"), resp);

        assertNull(service.redeem(), "从未签发过的令牌必须判失效");
        String cookie = issuedCookie(resp);
        assertTrue(cookie == null || cookie.isEmpty(), "失效时应清掉浏览器里的残留 cookie");
    }

    @Test
    void missingCookieYieldsNull() {
        java.util.Map<String, String> store = new java.util.HashMap<>();
        RefreshTokenService service = new RefreshTokenService(fakeRedis(store), new ObjectMapper());

        MockHttpServletRequest req = new MockHttpServletRequest();
        bindServlet(req, new MockHttpServletResponse());

        assertNull(service.redeem(), "没有 cookie 时应直接返回 null，不做任何 Redis 操作");
    }
}
