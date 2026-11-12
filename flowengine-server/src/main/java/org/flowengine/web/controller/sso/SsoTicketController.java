package org.flowengine.web.controller.sso;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.core.util.ObjectUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.vo.SysClientVo;
import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.mapper.SysUserMapper;
import org.flowengine.system.service.ISysClientService;
import org.flowengine.web.service.RefreshTokenService;
import org.flowengine.web.service.SysLoginService;
import org.redisson.api.RedissonClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 客户端 SSO 票据签发与交换
 * <p>createTicket 响应格式固定为 {success, msg, body}，不遵循全局 R 包装——
 * oa-electron 前端 utils/sso.ts 按 AjaxJson 解析 body.ticket。</p>
 * <p>标注 @SaIgnore 是为「未登录时返回 {success:false}」的业务契约：
 * 若走全局登录拦截，未登录会得到 {code:401} 外壳，前端解析不到 success 字段。
 * 登录态在本方法内手动校验，未登录绝不会签发票据，安全性不降。</p>
 *
 * <p>20261113-chenweihua（oa-web 安全审计 M1/A）：新增 exchangeTicket——
 * 一次性授权码交换。原前端 SSO 交接直接信任 URL 上的 ?token=（进网关日志/浏览历史，
 * 登录 CSRF/会话固定面）。现改为：SSO center 登录成功后调 createTicket 签一次性票
 * （可绑定 clientId/redirectUri），回调只带 ?ticket=，前端调 exchangeTicket 换
 * access_token + HttpOnly refresh cookie。票据 GETDEL 原子消费，重放即失效。</p>
 */
@Slf4j
@RestController
@RequestMapping("/sso")
@RequiredArgsConstructor
public class SsoTicketController {

    /** 票据 Redis 前缀，与验证侧约定一致 */
    private static final String SSO_TICKET_PREFIX = "sso:ticket:";

    /** 票据有效期（秒），05 契约：TTL 300 秒、一次性消费 */
    private static final long TICKET_EXPIRE = 300L;

    /** 票据明文长度上限，超出直接判非法，避免把超长字符串喂给 Redis */
    private static final int MAX_TICKET_LENGTH = 64;

    private final SysUserMapper userMapper;
    private final SysLoginService loginService;
    private final ISysClientService clientService;
    private final RefreshTokenService refreshTokenService;
    private final RedissonClient redissonClient;

    @SaIgnore
    @GetMapping("/createTicket")
    public Map<String, Object> createTicket(@RequestParam(required = false) String clientId,
                                            @RequestParam(required = false) String redirectUri) {
        if (!StpUtil.isLogin()) {
            return failBody("未登录");
        }
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            return failBody("未登录");
        }
        String ticket = UUID.randomUUID().toString().replace("-", "");
        // 票据绑定用户与租户，验证方取出后即删除（一次性消费）
        Map<String, Object> data = new HashMap<>();
        data.put("userId", userId);
        data.put("tenantId", LoginHelper.getTenantId());
        // 20261113-chenweihua（审计 A）：可选绑定 clientId/redirectUri，交换时强制一致，
        // 防票据被截获后在其他客户端/回调地址兑现
        if (StringUtils.isNotBlank(clientId)) {
            data.put("clientId", clientId);
        }
        if (StringUtils.isNotBlank(redirectUri)) {
            data.put("redirectUri", redirectUri);
        }
        RedisUtils.setCacheObject(SSO_TICKET_PREFIX + ticket, data, Duration.ofSeconds(TICKET_EXPIRE));
        log.info("[SSO] createTicket 签发成功 - 用户: {}", userId);
        return Map.of(
            "success", true,
            "msg", "",
            "body", Map.of("ticket", ticket)
        );
    }

    /**
     * 一次性票据交换 access token（审计 M1 彻底修复）。
     * <p>GETDEL 原子消费：同一票据第二次交换必然失败（重放无效）。
     * 登录构建与 SsoAuthController.login 同口径（buildLoginUser + extra + cacheLoginUser），
     * refresh cookie 由 RefreshTokenService.issue 下发，前端无需再调 establish。</p>
     */
    @SaIgnore
    @PostMapping("/exchangeTicket")
    public R<Map<String, Object>> exchangeTicket(@RequestBody Map<String, String> body) {
        String ticket = body.get("ticket");
        String clientId = body.get("clientId");
        String redirectUri = body.get("redirectUri");
        if (StringUtils.isBlank(ticket) || ticket.length() > MAX_TICKET_LENGTH) {
            return R.fail("票据非法");
        }

        // 原子一次性消费（与 RefreshTokenService 的 GETDEL 模式一致）
        Map<String, Object> data;
        try {
            data = redissonClient.<Map<String, Object>>getBucket(SSO_TICKET_PREFIX + ticket).getAndDelete();
        } catch (Exception e) {
            log.warn("[SSO] exchangeTicket 原子消费失败（按失效处理）: {}", e.getMessage());
            return R.fail("票据校验失败");
        }
        if (data == null) {
            return R.fail("票据无效或已过期");
        }

        // 绑定校验：签发时绑定了 clientId/redirectUri 的，交换必须一致
        Object boundClient = data.get("clientId");
        if (boundClient != null && !boundClient.equals(clientId)) {
            log.warn("[SSO] exchangeTicket clientId 绑定不符");
            return R.fail("票据绑定校验失败");
        }
        Object boundRedirect = data.get("redirectUri");
        if (boundRedirect != null && !boundRedirect.equals(redirectUri)) {
            log.warn("[SSO] exchangeTicket redirectUri 绑定不符");
            return R.fail("票据绑定校验失败");
        }

        // clientId 校验（与 /auth/login 同口径）
        SysClientVo client = clientService.queryByClientId(clientId);
        if (ObjectUtil.isNull(client) || !SystemConstants.NORMAL.equals(client.getStatus())) {
            return R.fail("客户端无效");
        }

        Number userIdNum = (Number) data.get("userId");
        String tenantId = (String) data.get("tenantId");
        if (userIdNum == null) {
            return R.fail("票据数据非法");
        }
        Long userId = userIdNum.longValue();

        LoginUser loginUser = TenantHelper.dynamic(tenantId, () -> {
            SysUserVo user = userMapper.selectVoById(userId);
            if (ObjectUtil.isNull(user) || SystemConstants.DISABLE.equals(user.getStatus())) {
                throw new ServiceException("用户不存在或已停用");
            }
            return loginService.buildLoginUser(user);
        });

        // 注册 Sa-Token 会话（extra 与 SsoAuthController.login / LoginHelper.login 同口径）
        SaLoginParameter model = new SaLoginParameter();
        model.setExtra(LoginHelper.USER_KEY, loginUser.getUserId());
        model.setExtra(LoginHelper.USER_NAME_KEY, loginUser.getUsername());
        model.setExtra(LoginHelper.DEPT_KEY, loginUser.getDeptId());
        model.setExtra(LoginHelper.DEPT_NAME_KEY, loginUser.getDeptName());
        model.setExtra(LoginHelper.TENANT_KEY, loginUser.getTenantId());
        StpUtil.login(loginUser.getLoginId(), model);
        LoginHelper.cacheLoginUser(loginUser);

        // refresh cookie 直接下发，前端冷启动续期接回正常链路
        refreshTokenService.issue(loginUser);

        Map<String, Object> result = new HashMap<>();
        result.put("access_token", StpUtil.getTokenValue());
        result.put("expire_in", StpUtil.getTokenTimeout());
        result.put("refresh_expire_in", refreshTokenService.getRefreshTimeout());
        result.put("client_id", clientId);
        result.put("tenant_id", loginUser.getTenantId());
        log.info("[SSO] exchangeTicket 成功 - 用户: {}", loginUser.getUsername());
        return R.ok(result);
    }

    private Map<String, Object> failBody(String msg) {
        // body 必须显式为 null，Map.of 不允许 null 值，故用 HashMap
        Map<String, Object> resp = new HashMap<>();
        resp.put("success", false);
        resp.put("msg", msg);
        resp.put("body", null);
        return resp;
    }
}