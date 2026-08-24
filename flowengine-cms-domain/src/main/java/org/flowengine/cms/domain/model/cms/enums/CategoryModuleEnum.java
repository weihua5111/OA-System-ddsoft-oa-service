package org.flowengine.cms.domain.model.cms.enums;

import lombok.Getter;

/**
 * 栏目模块枚举
 */
@Getter
public enum CategoryModuleEnum {

    ARTICLE("article", "文章"),
    PICTURE("picture", "图片"),
    DOWNLOAD("download", "下载"),
    LINK("link", "链接"),
    SPECIAL("special", "专题");

    public static final String CODE_ARTICLE = "article";
    public static final String CODE_PICTURE = "picture";
    public static final String CODE_DOWNLOAD = "download";
    public static final String CODE_LINK = "link";
    public static final String CODE_SPECIAL = "special";

    private final String code;
    private final String desc;

    private CategoryModuleEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static CategoryModuleEnum of(String code) {
        if (code == null || code.isBlank()) {
            return ARTICLE;
        }
        for (CategoryModuleEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return ARTICLE;
    }
}