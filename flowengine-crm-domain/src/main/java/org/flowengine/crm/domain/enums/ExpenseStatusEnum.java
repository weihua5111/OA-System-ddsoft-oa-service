package org.flowengine.crm.domain.enums;

/**
 * 费用报销状态。
 * 20261026-chenweihua：与报销单审批结果联动（契约 §3.7）——
 * 费用被报销单关联后置为已报销，未被任何报销单关联的一律是未报销。
 */
public enum ExpenseStatusEnum {

    /** 未报销 */
    UNREIMBURSED("unreimbursed", "未报销"),
    /** 已报销 */
    REIMBURSED("reimbursed", "已报销");

    private final String code;
    private final String label;

    ExpenseStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，取不到返回 null */
    public static ExpenseStatusEnum ofCode(String code) {
        for (ExpenseStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
