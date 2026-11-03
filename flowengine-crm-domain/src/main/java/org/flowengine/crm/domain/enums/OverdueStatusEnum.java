package org.flowengine.crm.domain.enums;

/**
 * 逾期状态（BP-11）。
 * 20261030-chenweihua：逾期是**订单级**属性 ——
 * 该订单的回款计划里存在「已过计划日且未收齐」的期次才算逾期，否则正常。
 * 枚举集中在此避免各端各写字符串。
 */
public enum OverdueStatusEnum {

    /** 正常 */
    NORMAL("normal", "正常"),
    /** 逾期 */
    OVERDUE("overdue", "逾期");

    private final String code;
    private final String label;

    OverdueStatusEnum(String code, String label) {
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
    public static OverdueStatusEnum ofCode(String code) {
        for (OverdueStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
