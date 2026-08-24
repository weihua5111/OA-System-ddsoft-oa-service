package org.flowengine.cms.domain.model.cms.enums;

import lombok.Getter;

/**
 * 留言类型枚举
 */
@Getter
public enum GuestbookTypeEnum {

    CONSULT("consult", "咨询"),
    SUGGEST("suggest", "建议"),
    COMPLAINT("complaint", "投诉"),
    OTHER("other", "其它");

    public static final String CODE_CONSULT = "consult";
    public static final String CODE_SUGGEST = "suggest";
    public static final String CODE_COMPLAINT = "complaint";
    public static final String CODE_OTHER = "other";

    private final String code;
    private final String desc;

    private GuestbookTypeEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static GuestbookTypeEnum of(String code) {
        if (code == null || code.isBlank()) {
            return CONSULT;
        }
        for (GuestbookTypeEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return CONSULT;
    }
}