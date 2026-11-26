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
            // 20261127-chenweihua-快照租户ID：下线日志（退出/被踢/被顶替）按会话所属租户落库
            dto.setTenantId(tenantId);
            // 设备类型取原生 deviceType（sa-token 1.46 起为 JWT 保留字段，不再走 extra），不取 clientid ——
            // clientid 存的是 sys_client.client_id（32 位十六进制），写进 clientKey 会让在线用户监控
            // 把设备类型显示成一串 hex
            dto.setClientKey(loginModel.getDeviceType());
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
     * <p>20261127-chenweihua：退出统一在此留痕（覆盖 /auth/logout、SSO 登出等所有 logout 路径），
     * SysLoginService.logout 里的旧记录点已移除，避免一次退出写两条日志。</p>
     */
    @Override
    public void doLogout(String loginType, Object loginId, String tokenValue) {
        // 主动退出发生在用户自己的请求里，环境信息直接取当前 request（false）
        recordOfflineLog(tokenValue, "user.logout.success", false);
        removeOnlineToken(tokenValue);
        log.debug("user doLogout, userId:{}", loginId);
    }

    /**
     * 被踢出时触发
     * <p>20261017-R3-006：同步删除 online_tokens 在线记录。</p>
     * <p>20261127-chenweihua：设备管理"下线/退出其他设备"、管理员强退都走踢出，此前不留痕，现补齐。</p>
     */
    @Override
    public void doKickout(String loginType, Object loginId, String tokenValue) {
        recordOfflineLog(tokenValue, "user.kickout.success", true);
        removeOnlineToken(tokenValue);
        log.debug("user doKickout, userId:{}", loginId);
    }

    /**
     * 被顶替时触发
     * <p>20261017-R3-006：旧会话被顶替失效，同步删除其 online_tokens 在线记录。</p>
     * <p>20261127-chenweihua：顶替下线同样属于"退出"，补齐日志。</p>
     */
    @Override
    public void doReplaced(String loginType, Object loginId, String tokenValue) {
        recordOfflineLog(tokenValue, "user.replaced.success", true);
        removeOnlineToken(tokenValue);
        log.debug("user doReplaced, userId:{}", loginId);
    }

    /**
     * 20261127-chenweihua-记录会话下线日志（退出/被踢/被顶替统一入口）。
     * <p>身份（账号/租户）取 Redis 在线快照；快照缺失（已过期/已清理）时跳过，不阻断下线本身。</p>
     *
     * @param tokenValue  被下线的会话 token
     * @param messageKey 提示消息 i18n key
     * @param snapshotEnv true=环境取被下线会话登录时的快照（踢出/顶替发生在操作者请求里，
     *                    直接用 request 会把操作者的 IP/浏览器错记到被下线会话头上）；
     *                    false=环境取当前请求（主动退出即用户本人操作）
     */
    private void recordOfflineLog(String tokenValue, String messageKey, boolean snapshotEnv) {
        if (tokenValue == null || tokenValue.isBlank()) {
            return;
        }
        try {
            UserOnlineDTO dto = RedisUtils.getCacheObject(CacheConstants.ONLINE_TOKEN_KEY + tokenValue);
            if (dto == null) {
                return;
            }
            LogininforEvent event = new LogininforEvent();
            event.setTenantId(dto.getTenantId());
            event.setUsername(dto.getUserName());
            event.setStatus(Constants.LOGOUT);
            event.setMessage(MessageUtils.message(messageKey));
            event.setRequest(ServletUtils.getRequest());
            if (snapshotEnv) {
                event.setSession(dto);
            }
            SpringUtils.context().publishEvent(event);
        } catch (Exception e) {
            // 与 removeOnlineToken 相同的关停时序降级：Redisson 已关闭不算错误
            String errName = e.getClass().getName();
            if (errName.contains("RedissonShutdownException") || errName.contains("RedissonException")) {
                log.debug("[UserActionListener] Redisson 已关闭，跳过下线日志: err={}", e.getMessage());
            } else {
                log.error("记录下线日志失败", e);
            }
        }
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
