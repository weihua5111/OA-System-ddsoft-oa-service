package org.flowengine.crm.domain.enums;

/**
 * 跟进记录的业务对象类型。
 * 20261026-chenweihua：跟进表用 biz_type + biz_id 关联四类业务对象，
 * 该枚举是「biz_id 指向哪张表」的唯一权威 —— 少了它，合并客户时无法判断哪些跟进记录该迁移。
 */
public enum FollowBizTypeEnum {

    /** 线索 */
    LEAD("lead", "线索"),
    /** 客户 */
    CUSTOMER("customer", "客户"),
    /** 商机 */
    OPPORTUNITY("opportunity", "商机"),
    /** 订单 */
    ORDER("order", "订单");

    private final String code;
    private final String label;

    FollowBizTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static FollowBizTypeEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (FollowBizTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
