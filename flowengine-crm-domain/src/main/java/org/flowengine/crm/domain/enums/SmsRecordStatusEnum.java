package org.flowengine.crm.domain.enums;

/**
 * 短信发送状态（契约 §3.7）。
 * 20261026-chenweihua：发送失败与发送成功要分开计数（失败率是营销侧的考核口径），
 * 两态混在一列里靠文案判断时，改一次文案就改坏了统计，所以收口成枚举。
 */
public enum SmsRecordStatusEnum {

    /** 已发送 */
    SENT("sent", "已发送"),
    /** 发送失败 */
    FAILED("failed", "发送失败");

    private final String code;
    private final String label;

    SmsRecordStatusEnum(String code, String label) {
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
    public static SmsRecordStatusEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (SmsRecordStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
