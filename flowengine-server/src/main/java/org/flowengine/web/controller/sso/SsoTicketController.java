package org.flowengine.web.controller.sso;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.stp.StpUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 客户端 SSO 票据签发
 * <p>响应格式固定为 {success, msg, body}，不遵循全局 R 包装——
 * oa-electron 前端 utils/sso.ts 按 AjaxJson 解析 body.ticket。</p>
 * <p>标注 @SaIgnore 是为「未登录时返回 {success:false}」的业务契约：
 * 若走全局登录拦截，未登录会得到 {code:401} 外壳，前端解析不到 success 字段。
 * 登录态在本方法内手动校验，未登录绝不会签发票据，安全性不降。</p>
 */
@Slf4j
@RestController
@RequestMapping("/sso")
public class SsoTicketController {

    /** 票据 Redis 前缀，与验证侧约定一致 */
    private static final String SSO_TICKET_PREFIX = "sso:ticket:";

    /** 票据有效期（秒），05 契约：TTL 300 秒、一次性消费 */
    private static final long TICKET_EXPIRE = 300L;

    @SaIgnore
    @GetMapping("/createTicket")
    public Map<String, Object> createTicket() {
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
        RedisUtils.setCacheObject(SSO_TICKET_PREFIX + ticket, data, Duration.ofSeconds(TICKET_EXPIRE));
        log.info("[SSO] createTicket 签发成功 - 用户: {}", userId);
        return Map.of(
            "success", true,
            "msg", "",
            "body", Map.of("ticket", ticket)
        );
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
