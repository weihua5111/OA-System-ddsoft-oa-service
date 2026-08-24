package org.flowengine.cms.domain.model.cms.enums;

import lombok.Getter;

/**
 * CMS通用删除标识枚举
 */
@Getter
public enum CmsDelFlagEnum {

    NORMAL("0", "正常"),
    DELETE("1", "删除"),
    AUDIT("2", "待审核");

    public static final String CODE_NORMAL = "0";
    public static final String CODE_DELETE = "1";
    public static final String CODE_AUDIT = "2";

    private final String code;
    private final String desc;

    private CmsDelFlagEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static CmsDelFlagEnum of(String code) {
        if (code == null) {
            return NORMAL;
        }
        for (CmsDelFlagEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return NORMAL;
    }
}