package org.flowengine.hr.application.core.support;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.service.PermissionService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * 人事域字段级权限判定门（B3-T5，R49 薪资掩码/自助取消维护权判定）。
 * 20261117-chenweihua：注入 common-core PermissionService（SysPermissionServiceImpl 实现，
 * LoginHelper.fillPermissionFromDb 同源注入先例），getMenuPermission(userId) 取菜单权限集判定持码。
 * 超管口径照 SysPermissionServiceImpl：权限集含通配「*:*:*」即全量持码；hr 域权限点均为 F 型
 * 精确码（perms.ts 真源），不做段级通配展开。无登录态一律 false（掩码侧收紧不泄露，
 * 写入侧由 Controller @SaCheckPermission 先行拦截）。
 *
 * <p>与 StpUtil.hasPermission 的差异：本门走 PermissionService 真源查询（会话缓存缺权限时
 * 不依赖 Sa-Token 会话重建），供服务层出参掩码/入参拒写判定；Controller 动作端点权限复核
 * 仍照 B0 先例用 StpUtil.checkPermission。
 */
@Component
@RequiredArgsConstructor
public class HrPermissionGate {

    /** 薪资金额字段级可见码（perms.ts SALARY_VIEW，B0 裁决遗留 B2 登记 menu_id 12435） */
    public static final String SALARY_VIEW = "hr:payroll:salary:view";
    /** 培训维护权码（perms.ts TRN_EDIT；自助取消=本人或持此码，enrollment.vue canCancel 口径） */
    public static final String TRN_EDIT = "hr:trn:edit";
    /** 薪酬查看码（perms.ts PAY_VIEW，menu_id 12430；B4-T2 工资条 HR 代签=本人或持此码，payslip.vue canSign 口径） */
    public static final String PAY_VIEW = "hr:pay:view";

    private static final String ALL_PERMISSION = "*:*:*";

    private final PermissionService permissionService;

    /**
     * 登录人是否持有指定权限码；无登录态 false（currentUserId catch 收紧不泄露）。
     * R1 Minor-4 注释对齐实现：getMenuPermission 查询异常不在此 catch，直接上抛——
     * 调用方事务失败即拒（fail-closed），不会误判为持码放行。
     */
    public boolean has(String permission) {
        Long userId = currentUserId();
        if (userId == null || permission == null || permission.isBlank()) {
            return false;
        }
        Set<String> perms = permissionService.getMenuPermission(userId);
        return perms != null && (perms.contains(ALL_PERMISSION) || perms.contains(permission));
    }

    /** 登录人 userId（无登录态返回 null，照 PayrollRunServiceImpl.currentUserId 先例） */
    public Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}