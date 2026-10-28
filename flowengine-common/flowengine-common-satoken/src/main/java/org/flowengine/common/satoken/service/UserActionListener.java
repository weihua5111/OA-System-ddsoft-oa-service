package org.flowengine.common.satoken.service;

import cn.dev33.satoken.listener.SaTokenListener;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.core.convert.Convert;
import cn.hutool.http.useragent.UserAgent;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.utils.ServletUtils;
import org.flowengine.common.core.utils.UserAgentUtils;
import org.flowengine.common.core.constant.CacheConstants;
import org.flowengine.common.core.constant.Constants;
import org.flowengine.common.core.domain.dto.UserOnlineDTO;
import org.flowengine.common.core.utils.MessageUtils;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.core.utils.ip.AddressUtils;
import org.flowengine.common.log.event.LogininforEvent;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.tenant.handler.TenantDynamicHandler;

/**
 * Sa-Token 用户行为监听器
 * <p>
 * 监听用户登录、退出等事件，记录在线用户信息到 Redis
 *
 * @author 陈伟华
 */
@Slf4j
public class UserActionListener implements SaTokenListener {

    /**
     * 登录成功后触发
     */
    @Override
    public void doLogin(String loginType, Object loginId, String tokenValue, SaLoginParameter loginModel) {
        try {
            HttpServletRequest request = ServletUtils.getRequest();
            UserAgent userAgent = UserAgentUtils.parse(request);
            if (userAgent == null) {
                // 排查线索：UA 缺失无法判断来源，至少记下是哪个接口触发的登录
                log.debug("[UserActionListener] 请求未携带 User-Agent，浏览器/系统记为 Unknown: userId={}, uri={}",
                        loginId, request == null ? null : request.getRequestURI());
            }
            // 非 Web 线程拿不到 request 时 IP 记为空，AddressUtils 会返回"未知"
            String ip = request == null ? null : ServletUtils.getClientIP(request);
            UserOnlineDTO dto = new UserOnlineDTO();
            dto.setUserId(Convert.toLong(loginModel.getExtra(LoginHelper.USER_KEY)));
            dto.setIpaddr(ip);
            dto.setLoginLocation(AddressUtils.getRealAddressByIP(ip));
            dto.setBrowser(UserAgentUtils.getBrowserName(userAgent));
            dto.setOs(UserAgentUtils.getOsName(userAgent));
            dto.setLoginTime(System.currentTimeMillis());
            dto.setTokenId(tokenValue);
            String username = Convert.toStr(loginModel.getExtra(LoginHelper.USER_NAME_KEY));
            String tenantId = Convert.toStr(loginModel.getExtra(LoginHelper.TENANT_KEY));
            dto.setUserName(username);
            // 设备类型取 deviceType extra，不取 clientid —— clientid 存的是
            // sys_client.client_id（32 位十六进制），写进 clientKey 会让在线用户监控
            // 把设备类型显示成一串 hex
            dto.setClientKey(Convert.toStr(loginModel.getExtra(LoginHelper.DEVICE_TYPE_KEY)));
            dto.setDeviceType(loginModel.getDeviceType());
            dto.setDeptName(Convert.toStr(loginModel.getExtra(LoginHelper.DEPT_NAME_KEY)));

            // 通过 TenantDynamicHandler 接口在租户上下文中执行，解耦 tenant 模块依赖
            Runnable cacheAction = () -> {
                if (loginModel.getTimeout() == -1) {
                    RedisUtils.setCacheObject(CacheConstants.ONLINE_TOKEN_KEY + tokenValue, dto);
                } else {
                    RedisUtils.setCacheObject(CacheConstants.ONLINE_TOKEN_KEY + tokenValue, dto,
                        java.time.Duration.ofSeconds(loginModel.getTimeout()));
                }
            };
            try {
                // 查找 tenant 模块提供的 TenantDynamicHandler 实现
                SpringUtils.getBean(TenantDynamicHandler.class).dynamic(tenantId, cacheAction);
            } catch (Exception e) {
                // tenant 模块未启用时，直接执行（无租户隔离）
                cacheAction.run();
            }

            // 续期只换发 token，不算一次新的登录：在线用户照常刷新，但不写审计日志
            if (LoginHelper.isRenewal()) {
                log.debug("user doRenew, userId:{}, username:{}", loginId, username);
            } else {
                // 发布登录日志事件
                LogininforEvent logininforEvent = new LogininforEvent();
                logininforEvent.setTenantId(tenantId);
                logininforEvent.setUsername(username);
                logininforEvent.setStatus(Constants.LOGIN_SUCCESS);
                logininforEvent.setMessage(MessageUtils.message("user.login.success"));
                logininforEvent.setRequest(request);
                SpringUtils.context().publishEvent(logininforEvent);

                log.debug("user doLogin, userId:{}, username:{}", loginId, username);
            }
        } catch (Exception e) {
            // 20260802-修复：应用关闭时 Redisson 已被销毁，但 Tomcat 还在重用线程处理
            //   残留请求（如刷页时登录过期触发的"重新登录"），此时会抛 RedissonShutdownException。
            //   这是正常的关停时序冲突，不是真正的 bug —— 降级为 debug 并抑制 stack trace。
            String errName = e.getClass().getName();
            if (errName.contains("RedissonShutdownException") || errName.contains("RedissonException")) {
                log.debug("[UserActionListener] Redisson 已关闭，跳过在线用户信息记录: userId={}, err={}",
                        loginId, e.getMessage());
            } else {
                log.error("记录在线用户信息失败", e);
            }
        }
    }

    /**
     * 退出登录时触发
     * <p>20261017-R3-006：同步删除 online_tokens 在线记录，否则监控界面要等 TTL 自然到期才消失。</p>
     */
    @Override
    public void doLogout(String loginType, Object loginId, String tokenValue) {
        removeOnlineToken(tokenValue);
        log.debug("user doLogout, userId:{}", loginId);
    }

    /**
     * 被踢出时触发
     * <p>20261017-R3-006：同步删除 online_tokens 在线记录。</p>
     */
    @Override
    public void doKickout(String loginType, Object loginId, String tokenValue) {
        removeOnlineToken(tokenValue);
        log.debug("user doKickout, userId:{}", loginId);
    }

    /**
     * 被顶替时触发
     * <p>20261017-R3-006：旧会话被顶替失效，同步删除其 online_tokens 在线记录。</p>
     */
    @Override
    public void doReplaced(String loginType, Object loginId, String tokenValue) {
        removeOnlineToken(tokenValue);
        log.debug("user doReplaced, userId:{}", loginId);
    }

    /**
     * 删除 Redis 中的在线用户记录；Redis 已关闭等关停时序冲突按 debug 降级，不打断事件本身。
     */
    private void removeOnlineToken(String tokenValue) {
        if (tokenValue == null || tokenValue.isBlank()) {
            return;
        }
        try {
            RedisUtils.deleteObject(CacheConstants.ONLINE_TOKEN_KEY + tokenValue);
        } catch (Exception e) {
            String errName = e.getClass().getName();
            if (errName.contains("RedissonShutdownException") || errName.contains("RedissonException")) {
                log.debug("[UserActionListener] Redisson 已关闭，跳过清理在线用户记录: err={}", e.getMessage());
            } else {
                log.error("清理在线用户记录失败", e);
            }
        }
    }

    /**
     * 账号被禁用时触发
     */
    @Override
    public void doDisable(String loginType, Object loginId, String service, int level, long disableTime) {
    }

    /**
     * 账号被解禁时触发
     */
    @Override
    public void doUntieDisable(String loginType, Object loginId, String service) {
    }

    /**
     * 开启二级认证时触发
     */
    @Override
    public void doOpenSafe(String loginType, String tokenValue, String service, long safeTime) {
    }

    /**
     * 关闭二级认证时触发
     */
    @Override
    public void doCloseSafe(String loginType, String tokenValue, String service) {
    }

    /**
     * Session创建时触发
     */
    @Override
    public void doCreateSession(String id) {
    }

    /**
     * Session注销时触发
     */
    @Override
    public void doLogoutSession(String id) {
    }

    /**
     * Token续期时触发
     */
    @Override
    public void doRenewTimeout(String loginType, Object loginId, String tokenValue, long timeout) {
    }
}
