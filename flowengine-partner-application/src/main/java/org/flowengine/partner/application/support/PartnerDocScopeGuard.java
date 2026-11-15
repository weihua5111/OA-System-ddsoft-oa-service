package org.flowengine.partner.application.support;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;

/**
 * 通用单据数据范围守卫（契约 02 卷寻源/履约/结算域独立 owner 档）。
 *
 * <p>20261115-chenweihua：{@link PartnerScopeGuard} 只认 {@code FePartner} 主档；
 * 02 卷单据（询价单/报价/授标/订单/发票…）是独立 owner 档，不是伙伴子资源，
 * 故按归属字段通用守卫。口径与列表 {@link PartnerDataScopeResolver} 严格一致：
 * 超管（all）/ 归属人是自己（mine）/ 同部门（dept）。
 *
 * <p>越权抛 403 而不是「不存在」，并留 warn 日志（审计证据），与主档守卫同取向。
 */
@Slf4j
public final class PartnerDocScopeGuard {

    private PartnerDocScopeGuard() {
    }

    /**
     * 校验当前登录人是否有权操作该单据，无权即抛 403。
     *
     * @param id      单据 id（仅用于日志）
     * @param ownerId 单据归属人
     * @param deptId  单据归属部门
     * @param label   单据中文名（用于「不存在」与「无权」文案）
     */
    public static void assertScope(Long id, Long ownerId, Long deptId, String label) {
        if (isSuperAdminSafely()) {
            return;
        }
        Long userId = currentUserIdSafely();
        if (userId == null) {
            throw new ServiceException("没有权限操作该" + label, 403);
        }
        if (userId.equals(ownerId)) {
            return;
        }
        Long currentDept = currentDeptIdSafely();
        if (currentDept != null && currentDept.equals(deptId)) {
            return;
        }
        log.warn("[伙伴·单据范围] 越权操作被拒绝: {} id={}, ownerId={}, deptId={}, 当前人={}",
                label, id, ownerId, deptId, userId);
        throw new ServiceException("没有权限操作该" + label, 403);
    }

    private static Long currentUserIdSafely() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    private static Long currentDeptIdSafely() {
        try {
            return LoginHelper.getDeptId();
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean isSuperAdminSafely() {
        try {
            return LoginHelper.isSuperAdmin();
        } catch (Exception e) {
            return false;
        }
    }
}