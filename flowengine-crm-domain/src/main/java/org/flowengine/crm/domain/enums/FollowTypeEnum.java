package org.flowengine.crm.domain.enums;

/**
 * 跟进方式。
 * 20261026-chenweihua：跟进方式决定跟进记录的默认时效提醒（到访与电话的复访周期不同），
 * 枚举收敛后前端加字段不用改库结构。
 */
public enum FollowTypeEnum {

    VISIT("visit", "到访"),
    PHONE("phone", "电话"),
    WECHAT("wechat", "微信"),
    SMS("sms", "短信"),
    EMAIL("email", "邮件"),
    QQ("qq", "QQ"),
    OTHER("other", "其它");

    private final String code;
    private final String label;

    FollowTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static FollowTypeEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (FollowTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
