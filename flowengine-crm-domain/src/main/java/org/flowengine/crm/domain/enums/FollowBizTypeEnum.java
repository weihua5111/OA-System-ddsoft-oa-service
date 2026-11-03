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
    /**
     * 联系人（20261102-chenweihua，BP-12）。
     *
     * <p>此前跟进只挂在客户 / 线索 / 商机 / 订单上，联系人名下没有跟进流水 ——
     * 联系人详情页的「联系人动态」只好显示所属客户的全部跟进，
     * 同一个客户下三个联系人会看到一模一样的动态。
     * 加上这一类后，跟进能直接挂在联系人身上。
     */
    CONTACT("contact", "联系人"),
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
