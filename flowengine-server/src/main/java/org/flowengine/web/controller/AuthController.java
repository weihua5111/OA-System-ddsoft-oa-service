package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.core.codec.Base64;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.http.HttpStatus;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import me.zhyd.oauth.model.AuthResponse;
import me.zhyd.oauth.model.AuthUser;
import me.zhyd.oauth.request.AuthRequest;
import me.zhyd.oauth.utils.AuthStateUtils;
import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.core.domain.model.LoginBody;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.domain.model.RegisterBody;
import org.flowengine.common.core.domain.model.SocialLoginBody;
import org.flowengine.common.core.utils.DateUtils;
import org.flowengine.common.core.utils.MapstructUtils;
import org.flowengine.common.core.utils.MessageUtils;
import org.flowengine.common.core.utils.StreamUtils;
import org.flowengine.common.core.utils.ValidatorUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.ratelimiter.annotation.RateLimiter;
import org.flowengine.common.ratelimiter.enums.LimitType;
import org.flowengine.common.satoken.ticket.ConnectionTicketService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.social.config.properties.SocialLoginConfigProperties;
import org.flowengine.common.social.config.properties.SocialProperties;
import org.flowengine.common.social.utils.SocialUtils;
import org.flowengine.common.sse.dto.SseMessageDto;
import org.flowengine.common.sse.utils.SseMessageUtils;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.vo.SysClientVo;
import org.flowengine.system.domain.vo.SysSocialVo;
import org.flowengine.system.service.ISysClientService;
import org.flowengine.system.service.ISysConfigService;
import org.flowengine.system.service.ISysSocialService;
import org.flowengine.system.service.ISysTenantService;
import org.flowengine.web.domain.vo.LoginTenantVo;
import org.flowengine.web.domain.vo.LoginVo;
import org.flowengine.web.domain.vo.TenantListVo;
import org.flowengine.web.service.IAuthStrategy;
import org.flowengine.web.service.RefreshTokenService;
import org.flowengine.web.service.SysLoginService;
import org.flowengine.web.service.SysRegisterService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Authentication controller
 *
 * <p> / L-6）：类级 {@code @SaIgnore} 已删除。
 * 原先整个 {@code /auth/**} 都不进入 SaInterceptor，只有 3 个端点靠手写
 * {@code StpUtil.checkLogin()} 补偿 —— 谁在这个类里新增一个端点，默认就是匿名可达，
 * 而且代码里看不到任何提示。改为按方法标注：下面明确标了 {@code @SaIgnore} 的
 * 是确实必须匿名的（登录、注册、换票、登出），其余端点回归全局登录校验，
 * 新增端点默认需要登录。</p>
 *
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/auth")
@Lazy(false)  // 关键认证Controller，立即初始化确保前端连接时立即可用
public class AuthController {

    /**
     * C）：连接票据合法用途集合。
     * 与前端换票调用点一一对应（IM/SSE/主 WS/Redis CLI/Studio 协同），
     * 握手侧按各自用途验票，杜绝一票跨用途复用。
     */
    private static final java.util.Set<String> CONNECTION_TICKET_SCOPES =
            java.util.Set.of("im", "sse", "websocket", "redis", "studio");

    private final SocialProperties socialProperties;
    private final SysLoginService loginService;
    private final SysRegisterService registerService;
    private final ISysConfigService configService;
    private final ISysTenantService tenantService;
    private final ISysSocialService socialUserService;
    private final ISysClientService clientService;
    private final ScheduledExecutorService scheduledExecutorService;
    private final RefreshTokenService refreshTokenService;
    private final ConnectionTicketService connectionTicketService;


    /**
     * Login
     *
     * @param body login info
     * @return result
     */
    @SaIgnore
    @PostMapping("/login")
    public R<LoginVo> login(@RequestBody String body) {
        LoginBody loginBody = JsonUtils.parseObject(body, LoginBody.class);
        ValidatorUtils.validate(loginBody);
        String clientId = loginBody.getClientId();
        String grantType = loginBody.getGrantType();
        SysClientVo client = clientService.queryByClientId(clientId);
        if (ObjectUtil.isNull(client) || !StringUtils.contains(client.getGrantType(), grantType)) {
            log.info("clientId: {} grantType: {} is invalid", clientId, grantType);
            return R.fail(MessageUtils.message("auth.grant.type.error"));
        } else if (!SystemConstants.NORMAL.equals(client.getStatus())) {
            return R.fail(MessageUtils.message("auth.grant.type.blocked"));
        }
        loginService.checkTenant(loginBody.getTenantId());
        LoginVo loginVo = IAuthStrategy.login(body, client, grantType);

        // access token 只交给前端内存保存，续期凭据走 HttpOnly cookie 下发
        refreshTokenService.issue(LoginHelper.getLoginUser());
        loginVo.setRefreshExpireIn(refreshTokenService.getRefreshTimeout());

        // 发送欢迎消息（仅在登录成功且获取到 userId 时）
        Long userId = LoginHelper.getUserId();
        if (userId != null) {
            scheduledExecutorService.schedule(() -> {
                try {
                    SseMessageDto dto = new SseMessageDto();
                    dto.setMessage(DateUtils.getTodayHour(new Date()) + "Hello, Welcome to FlowEngine");
                    dto.setUserIds(List.of(userId));
                    SseMessageUtils.publishMessage(dto);
                } catch (Exception e) {
                    log.warn("发送SSE欢迎消息失败: {}", e.getMessage());
                }
            }, 5, TimeUnit.SECONDS);
        }
        return R.ok(loginVo);
    }

    /**
     * 兼容 GET /auth/login 请求
     *
     * <p>20261224-chenweihua：登录入口只接受 POST（{@link #login(String)}），
     * 但监控探活、浏览器直接打开地址、安全扫描器经常以 GET 方式访问该路径，
     * 原先会抛出 HttpRequestMethodNotSupportedException，落到全局异常处理器打 ERROR 日志。
     * 这里显式接收 GET 请求并返回可读提示（HTTP 200 + 业务码 405），
     * 既不影响原有 POST 登录逻辑，也避免后台被这类请求刷错误日志。</p>
     *
     * @return 提示信息
     */
    @SaIgnore
    @GetMapping("/login")
    public R<Void> loginByGet() {
        return R.fail(HttpStatus.HTTP_BAD_METHOD, "请使用 POST 请求登录");
    }

    /**
     * Get auth binding URL
     *
     * @param source login source
     * @return result
     */
    @SaIgnore
    @GetMapping("/binding/{source}")
    public R<String> authBinding(@PathVariable("source") String source,
                                 @RequestParam String tenantId, @RequestParam String domain) {
        SocialLoginConfigProperties obj = socialProperties.getType().get(source);
        if (ObjectUtil.isNull(obj)) {
            return R.fail(source + " platform account not supported");
        }
        AuthRequest authRequest = SocialUtils.getAuthRequest(source, socialProperties);
        Map<String, String> map = new HashMap<>();
        map.put("tenantId", tenantId);
        map.put("domain", domain);
        map.put("state", AuthStateUtils.createState());
        String authorizeUrl = authRequest.authorize(Base64.encode(JsonUtils.toJsonString(map), StandardCharsets.UTF_8));
        return R.ok("Success", authorizeUrl);
    }

    /**
     * Social callback binding authorization (requires token)
     *
     * @param loginBody request body
     * @return result
     */
    @PostMapping("/social/callback")
    public R<Void> socialCallback(@RequestBody SocialLoginBody loginBody) {
        StpUtil.checkLogin();
        AuthResponse<AuthUser> response = SocialUtils.loginAuth(
            loginBody.getSource(), loginBody.getSocialCode(),
            loginBody.getSocialState(), socialProperties);
        AuthUser authUserData = response.getData();
        if (!response.ok()) {
            return R.fail(response.getMsg());
        }
        loginService.socialRegister(authUserData);
        return R.ok();
    }


    /**
     * Cancel authorization (requires token)
     *
     * @param socialId socialId
     */
    @DeleteMapping(value = "/unlock/{socialId}")
    public R<Void> unlockSocial(@PathVariable Long socialId) {
        StpUtil.checkLogin();
        // R2-E 修复：仅允许解绑当前登录账号自己的第三方绑定，禁止传他人 socialId 越权解绑
        List<SysSocialVo> mine = socialUserService.queryListByUserId(LoginHelper.getUserId());
        boolean owned = mine.stream().anyMatch(s -> socialId.equals(s.getId()));
        if (!owned) {
            return R.fail("无权解绑该第三方账号绑定");
        }
        Boolean rows = socialUserService.deleteWithValidById(socialId);
        return rows ? R.ok() : R.fail("Cancel authorization failed");
    }


    /**
     * Logout
     */
    @SaIgnore
    @PostMapping("/logout")
    public R<Void> logout() {
        // 先作废刷新令牌，否则登出后 cookie 仍能换出新的 access token
        refreshTokenService.revoke();
        loginService.logout();
        return R.ok();
    }

    /**
     * 用 HttpOnly 的 refresh cookie 换发新的 access token
     *
     * <p>access token 只保存在前端内存，刷新页面即丢失，靠此接口静默续期。
     * 刷新令牌一次性消费并轮换，登出即失效。</p>
     *
     * <p>：换发失败改为抛 NotLoginException（真 401），不再返回
     * HTTP 200 + 业务码 500。原因是前端的「静默续期 + 重试」只在两种情况下才会触发：
     * 一是 HTTP 401，二是业务码命中 VITE_SERVICE_EXPIRED_TOKEN_CODES。后者当前
     * 无人配置（.env 里根本没定义），数组为空，于是返回 200/500 会同时躲开这两条路径，
     * 响应被原样丢弃 —— 表现为页面停在「正在加载应用」且不跳登录页。改成 401 后直接
     * 复用前端已验证过的 handleUnauthorized 分支。另外 ModuleLoggingInterceptor 只记
     * HTTP 状态码，返回 200 时日志里看不出换发究竟成功还是失败，排查成本极高。</p>
     */
    @SaIgnore
    @PostMapping("/refresh")
    public R<LoginVo> refresh() {
        LoginUser loginUser = refreshTokenService.redeem();
        if (loginUser == null) {
            throw NotLoginException.newInstance(StpUtil.getLoginType(),
                NotLoginException.NOT_TOKEN, "登录状态已失效，请重新登录", null);
        }
        SaLoginParameter model = new SaLoginParameter();
        model.setDeviceType(loginUser.getDeviceType());
        model.setTimeout(refreshTokenService.getAccessTimeout());
        // 续期不算新登录：走 renew 才不会每次都往 sys_logininfor 里写一条"登录成功"
        LoginHelper.renew(loginUser, model);

        LoginVo loginVo = new LoginVo();
        loginVo.setAccessToken(StpUtil.getTokenValue());
        loginVo.setExpireIn(StpUtil.getTokenTimeout());
        loginVo.setClientId(loginUser.getClientId());
        loginVo.setTenantId(loginUser.getTenantId());
        loginVo.setRefreshExpireIn(refreshTokenService.getRefreshTimeout());
        return R.ok(loginVo);
    }

    /**
     * 为已有会话补发刷新票据（
     *
     * <p>统一登录中心（SSO）走的是「直接把 access token 交给前端」，本服务的
     * {@code /auth/login} 根本没被执行，于是 HttpOnly 的 {@code refresh_token} cookie
     * 从未下发。前端的 access token 只存内存，刷新页面即丢失，冷启动探测
     * {@code /auth/refresh} 必然 401。前端在登录成功后调用本接口补一张票据，
     * 把后续的静默续期接回正常链路。</p>
     *
     * <p>刻意不标 {@code @SaIgnore}：补票据以「已有会话」为前提，未登录会被全局登录校验
     * 直接拦下。{@link StpUtil#checkLogin()} 只是把「未登录」表达成类型正确的
     * NotLoginException（真 401），与其它受保护接口一致。</p>
     */
    @PostMapping("/refresh/establish")
    public R<Void> establishRefreshToken() {
        StpUtil.checkLogin();
        refreshTokenService.establish(LoginHelper.getLoginUser());
        return R.ok();
    }

    /**
     * 签发长连接票据（WebSocket / SSE 握手用）
     *
     * <p>握手请求发不出自定义请求头，前端只能把凭据放进 URL；直接放 access token
     * 等于让 30 分钟有效的长期凭据落进浏览历史、Referer 和网关日志。这里改成先换一张
     * 60 秒失效的票据，握手时把它拼在 URL 上，服务端再凭票换回真正的令牌。</p>
     *
     * <p>本接口走的是普通 HTTP 请求，令牌在 Authorization 头里，不经过 URL。
     * /auth/** 被网关排除在登录校验之外，所以这里显式判一次登录态。</p>
     *
     * <p>：未登录一律抛 NotLoginException（真 401），不再返回
     * HTTP 200 + 业务码 500。改的理由同 {@link #refresh()}：前端只有 HTTP 401 与
     * 「命中 VITE_SERVICE_EXPIRED_TOKEN_CODES」两条恢复路径，后者当前为空数组，
     * 200/500 会被两边同时跳过 —— SSE 票据永远换不到，页面卡在加载中且不会跳登录。
     * 这里改用 StpUtil.checkLogin()，让它抛出类型正确的 NotLoginException，
     * 与其它受保护接口的行为完全一致。</p>
     */
    @PostMapping("/connection-ticket")
    public R<Map<String, Object>> connectionTicket(@RequestParam String scope) {
        StpUtil.checkLogin();
        // C）：票据按用途签发，握手侧验 scope，防一票跨用途复用
        if (!CONNECTION_TICKET_SCOPES.contains(scope)) {
            return R.fail("非法的票据用途: " + scope);
        }
        String ticket = connectionTicketService.issue(StpUtil.getTokenValue(), scope);
        if (ticket == null) {
            throw NotLoginException.newInstance(StpUtil.getLoginType(),
                NotLoginException.INVALID_TOKEN, "当前会话无法建立长连接，请重新登录", null);
        }
        Map<String, Object> data = new HashMap<>(2);
        data.put("ticket", ticket);
        data.put("expiresIn", connectionTicketService.getTimeout());
        return R.ok(data);
    }

    /**
     * User registration
     */
    // @ApiEncrypt 已摘除（审计 E4 加密链路退役）——前端 VITE_APP_ENCRYPT=N
    // 不发加密头，原注解在 enabled:true 下使本接口必 403；传输安全交 TLS
    @SaIgnore
    @PostMapping("/register")
    public R<Void> register(@Validated @RequestBody RegisterBody user) {
        if (!configService.selectRegisterEnabled(user.getTenantId())) {
            return R.fail("Registration is not enabled for current system");
        }
        registerService.register(user);
        return R.ok();
    }

    /**
     * Tenant dropdown for login page
     *
     * @return tenant list
     */
    // 登录页 tenant/list 是页面前置调用，每开一次登录页/每点重试
    // 都会发，原阈值 60s/100 次容易在前端 dev HMR 反复触发登录页时被锁。
    // 临时放宽到 60s/10000 次（实测几乎不会触发），不要关。
    @RateLimiter(time = 60, count = 10000, limitType = LimitType.IP)
    @SaIgnore
    @GetMapping("/tenant/list")
    public R<LoginTenantVo> tenantList(HttpServletRequest request) throws Exception {
        LoginTenantVo result = new LoginTenantVo();
        boolean enable = TenantHelper.isEnable();
        result.setTenantEnabled(enable);
        if (!enable) {
            return R.ok(result);
        }

        List<org.flowengine.system.domain.vo.SysTenantVo> tenantList = tenantService.queryList(new org.flowengine.system.domain.bo.SysTenantBo());
        List<TenantListVo> voList = MapstructUtils.convert(tenantList, TenantListVo.class);
        try {
            if (org.flowengine.common.satoken.utils.LoginHelper.isSuperAdmin()) {
                result.setVoList(voList);
                return R.ok(result);
            }
        } catch (NotLoginException ignored) {
        }

        String host;
        String referer = request.getHeader("referer");
        if (StringUtils.isNotBlank(referer)) {
            host = referer.split("//")[1].split("/")[0];
        } else {
            host = URI.create(request.getRequestURL().toString()).toURL().getHost();
        }
        List<TenantListVo> list = StreamUtils.filter(voList, vo ->
            StringUtils.equalsIgnoreCase(vo.getDomain(), host));
        result.setVoList(CollUtil.isNotEmpty(list) ? list : voList);
        return R.ok(result);
    }

}
