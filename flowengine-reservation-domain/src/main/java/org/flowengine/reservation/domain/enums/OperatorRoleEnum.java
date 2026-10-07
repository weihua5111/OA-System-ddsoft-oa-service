package org.flowengine.reservation.domain.enums;

/**
 * 操作角色枚举
 * 20261007-chenweihua：用于轨迹留痕（operator_role）与动作越权判定。
 *
 * <p>注意 SYSTEM 是虚拟角色：定时任务（爽约/过号/过期判定）以它留痕，
 * 不对应任何登录用户，便于后台把自动流转与人工操作区分开统计。
 */
public enum OperatorRoleEnum {

    APPLICANT("applicant", "申请人"),
    PROVIDER("provider", "受约人"),
    DISPATCHER("dispatcher", "派单员"),
    ADMIN("admin", "管理员"),
    SYSTEM("system", "系统");

    private final String code;
    private final String label;

    OperatorRoleEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }
}