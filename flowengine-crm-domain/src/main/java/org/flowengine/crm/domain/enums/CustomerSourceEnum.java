package org.flowengine.crm.domain.enums;

/**
 * 客户来源。
 * 20261026-chenweihua：来源是客户「怎么来的」的归因口径，契约 §3.1 已固定六个取值，
 * 新增来源会让来源统计的分母口径变化，故按白名单校验而不是自由文本。
 */
public enum CustomerSourceEnum {

    VISIT("visit", "拜访获取"),
    PHONE("phone", "电话获取"),
    ONLINE("online", "线上获取"),
    REFERRAL("referral", "转介绍"),
    EXHIBITION("exhibition", "展会获取"),
    OTHER("other", "其它");

    private final String code;
    private final String label;

    CustomerSourceEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static CustomerSourceEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (CustomerSourceEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
