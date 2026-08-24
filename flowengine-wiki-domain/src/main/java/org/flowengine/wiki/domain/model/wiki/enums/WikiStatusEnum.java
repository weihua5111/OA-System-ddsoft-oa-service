package org.flowengine.wiki.domain.model.wiki.enums;

/**
 * 词条状态枚举
 */
public enum WikiStatusEnum {

    DRAFT("draft", "草稿"),
    PUBLISHED("published", "已发布"),
    DELETED("deleted", "已删除");

    private final String code;
    private final String desc;

    WikiStatusEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    public static WikiStatusEnum getByCode(String code) {
        for (WikiStatusEnum status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        return null;
    }
}
