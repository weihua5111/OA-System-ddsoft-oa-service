package org.flowengine.crm.domain.enums;

/**
 * 业绩目标范围。
 * 20261026-chenweihua：scope 决定这条目标算谁的业绩，也决定归属人这一列的含义 ——
 * 成员目标的归属人是成员本人，部门/公司目标的归属人存的是该部门或公司的代表 id。
 * 两种口径挤在同一列里，不显式区分就分不清「这条目标是谁的业绩」，按范围聚合完成率也会串账。
 */
public enum TargetScopeEnum {

    /** 成员目标：归属人为成员本人 */
    MEMBER("member", "成员目标"),
    /** 部门目标：归属人为该部门的代表 id */
    DEPT("dept", "部门目标"),
    /** 公司目标：归属人为该公司的代表 id */
    COMPANY("company", "公司目标");

    private final String code;
    private final String label;

    TargetScopeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，未知 code 返回 null（由调用方决定是报错还是忽略） */
    public static TargetScopeEnum ofCode(String code) {
        for (TargetScopeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
