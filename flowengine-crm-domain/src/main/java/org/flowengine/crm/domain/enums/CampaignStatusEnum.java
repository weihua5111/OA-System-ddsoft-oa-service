package org.flowengine.crm.domain.enums;

/**
 * 营销活动状态。
 * 20261026-chenweihua：已结束 / 已锁定 / 已作废是终态，不可再流转 ——
 * 活动结束后再改状态，会让「按状态取数」的活动复盘口径前后不一致，
 * 表现为同一个活动在不同报表里落进不同桶，事后没人说得清哪份数据是真的。
 */
public enum CampaignStatusEnum {

    /** 未开始 */
    NOT_STARTED("not_started", "未开始"),
    /** 进行中 */
    DOING("doing", "进行中"),
    /** 已结束 */
    FINISHED("finished", "已结束"),
    /** 已锁定 */
    LOCKED("locked", "已锁定"),
    /** 已作废 */
    VOID("void", "已作废");

    private final String code;
    private final String label;

    CampaignStatusEnum(String code, String label) {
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
        return this == FINISHED || this == LOCKED || this == VOID;
    }

    /** 按 code 取枚举，未知 code 返回 null（由调用方决定是报错还是忽略） */
    public static CampaignStatusEnum ofCode(String code) {
        for (CampaignStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
