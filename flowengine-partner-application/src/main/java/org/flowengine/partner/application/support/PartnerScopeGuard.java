package org.flowengine.partner.application.support;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.domain.entity.FePartner;

/**
 * 伙伴单条操作的数据范围守卫。
 *
 * <p>20261115-chenweihua：{@link PartnerDataScopeResolver} 只作用于<b>列表查询</b>。
 * 所有按 id 的单条操作（detail / update / remove）走 selectById，
 * 仓储层只过滤 id + del_flag，不带任何归属条件 ——
 * 不设守卫就是「列表看不到，直接按 id 打接口就能读能改」的水平越权（CWE-639）。
 *
 * <p>口径与列表严格一致：超管（对应 scope=all）/ 归属人是自己（mine）/ 同部门（dept）。
 * 口径不一致的后果不是漏洞被堵住，而是<b>列表点得进、详情 403</b>。
 *
 * <p>越权抛 403 而不是「不存在」：让前端能区分「数据被删」与「无权查看」，
 * 与 crm 的 CrmScopeGuard 同口径。越权尝试必须留 warn 日志（审计证据）。
 */
@Slf4j
public final class PartnerScopeGuard {

    private PartnerScopeGuard() {
    }

    /**
     * 校验当前登录人是否有权操作该伙伴，无权即抛 403。
     *
     * @param partner 待校验实体，为 null 视为「不存在」
     */
    public static void assertScope(FePartner partner) {
        if (partner == null) {
            throw new ServiceException("伙伴不存在或已删除");
        }
        if (isSuperAdminSafely()) {
            return;
        }
        Long userId = currentUserIdSafely();
        if (userId == null) {
            // 无登录态时按「恒不匹配」处理：宁可拒绝，也不要在没有身份依据时放行
            throw new ServiceException("没有权限操作该伙伴", 403);
        }
        if (userId.equals(partner.getOwnerId())) {
            return;
        }
        Long deptId = currentDeptIdSafely();
        if (deptId != null && deptId.equals(partner.getDeptId())) {
            return;
        }
        // 越权尝试必须留痕：出事后要能回答「谁在什么时候试图动谁的数据」
        log.warn("[伙伴·数据范围] 越权操作被拒绝: id={}, ownerId={}, deptId={}, 当前人={}",
                partner.getId(), partner.getOwnerId(), partner.getDeptId(), userId);
        throw new ServiceException("没有权限操作该伙伴", 403);
    }

    /**
     * 安全取登录人信息：LoginHelper 在无登录态时会抛异常，
     * 而守卫的语义是「拿不到身份就拒绝」，不是「拿不到身份就 500」。
     */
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