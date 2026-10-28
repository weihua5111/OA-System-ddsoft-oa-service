package org.flowengine.crm.domain.enums;

/**
 * 线索状态。
 * 20261026-chenweihua：converted 是终态 —— 线索一旦转成客户，主体就迁移到了 fe_crm_customer，
 * 再把状态改回 following 会出现两份主体各自演进、金额与跟进无法合并的分裂数据。
 */
public enum LeadStatusEnum {

    /** 新线索 */
    NEW("new", "新线索"),
    /** 跟进中 */
    FOLLOWING("following", "跟进中"),
    /** 已转客户（终态） */
    CONVERTED("converted", "已转客户"),
    /** 无效线索 */
    INVALID("invalid", "无效线索");

    private final String code;
    private final String label;

    LeadStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static LeadStatusEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (LeadStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    /** 是否为已转客户终态 */
    public boolean isConverted() {
        return this == CONVERTED;
    }
}
