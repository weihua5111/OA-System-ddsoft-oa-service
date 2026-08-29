package org.flowengine.oaproject.controller.task;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.exception.ServiceException;

/**
 * 协同任务控制器基类（20260822-鉴权收敛 C7）
 *
 * <p>统一当前登录用户取数：
 * 1. 登录态已由全局 Sa-Token 拦截器强制（/oa/task/** 未列入安全白名单）；
 * 2. 取不到登录用户时直接抛 {@link ServiceException}，禁止再静默回退固定用户（如 1L），
 *    避免未登录/登录失效被当作"用户1"越权执行写操作。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public abstract class OaTaskBaseController {

    /**
     * 取当前登录用户 ID。
     *
     * @return 登录用户 ID
     * @throws ServiceException 未登录或登录失效时抛出
     */
    protected Long getCurrentUserId() {
        String idStr = LoginHelper.getUserIdStr();
        if (idStr == null || idStr.isBlank()) {
            throw new ServiceException("未登录或登录已失效，无法获取当前用户");
        }
        return Long.parseLong(idStr);
    }

    /**
     * 取当前登录用户名。
     *
     * @return 登录用户名（可能为空字符串）
     */
    protected String getCurrentUserName() {
        String name = LoginHelper.getUsername();
        return name == null ? "" : name;
    }

    /**
     * 兼容个别控制器沿用旧方法名（getCurrentUserUserName），统一委托真实用户名取数。
     *
     * @return 登录用户名
     */
    protected String getCurrentUserUserName() {
        return getCurrentUserName();
    }
}