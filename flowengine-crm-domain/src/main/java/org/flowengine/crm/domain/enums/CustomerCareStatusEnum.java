package org.flowengine.crm.domain.enums;

/**
 * 客户关怀状态。
 * 20261026-chenweihua：已过期是查询期算出来的状态，不落库 ——
 * 生日过了就是过期，写回库得靠定时任务扫，而任务漏跑一次这条关怀就会永远停在未处理，
 * 界面上还会继续提醒已经过期的客户，损害客户关系。
 */
public enum CustomerCareStatusEnum {

    /** 未处理 */
    UNHANDLED("unhandled", "未处理"),
    /** 已处理 */
    HANDLED("handled", "已处理"),
    /** 已忽略 */
    IGNORED("ignored", "已忽略"),
    /** 已过期：查询期按生日推算，不写回库 */
    EXPIRED("expired", "已过期");

    private final String code;
    private final String label;

    CustomerCareStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 是否终态：终态不允许再流转 */
    public boolean isTerminal() {
        return this == EXPIRED;
    }

    /** 按 code 取枚举，未知 code 返回 null（由调用方决定是报错还是忽略） */
    public static CustomerCareStatusEnum ofCode(String code) {
        for (CustomerCareStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
