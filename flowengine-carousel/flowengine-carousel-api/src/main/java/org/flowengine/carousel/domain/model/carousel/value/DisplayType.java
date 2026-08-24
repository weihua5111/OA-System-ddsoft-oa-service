package org.flowengine.carousel.domain.model.carousel.value;

import java.util.Objects;

/**
 * 轮播显示类型枚举值对象
 * 定义轮播图的显示方式
 *
 * @author 陈伟华 Team
 */
public enum DisplayType {

    HORIZONTAL("horizontal", "横向轮播"),
    VERTICAL("vertical", "纵向轮播"),
    FADE("fade", "淡入淡出"),
    SLIDE_FADE("slide_fade", "滑动淡入"),
    COVER_FLOW("cover_flow", "coverflow效果"),
    CARD("card", "卡片式"),
    THUMBNAIL("thumbnail", "缩略图式");

    private final String code;
    private final String description;

    DisplayType(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String code() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public static DisplayType fromCode(String code) {
        if (code == null) {
            return HORIZONTAL;
        }
        for (DisplayType type : values()) {
            if (type.code.equals(code) || type.name().equals(code)) {
                return type;
            }
        }
        return HORIZONTAL;
    }

    public static DisplayType fromInt(Integer type) {
        if (type == null) {
            return HORIZONTAL;
        }
        switch (type) {
            case 1: return HORIZONTAL;
            case 2: return VERTICAL;
            case 3: return FADE;
            case 4: return SLIDE_FADE;
            case 5: return COVER_FLOW;
            case 6: return CARD;
            case 7: return THUMBNAIL;
            default: return HORIZONTAL;
        }
    }

    public boolean isSlide() {
        return this == HORIZONTAL || this == VERTICAL;
    }

    public boolean isFade() {
        return this == FADE || this == SLIDE_FADE;
    }

    public boolean isSpecial() {
        return this == COVER_FLOW || this == CARD || this == THUMBNAIL;
    }

    @Override
    public String toString() {
        return "DisplayType{" +
                "code='" + code + '\'' +
                ", description='" + description + '\'' +
                '}';
    }
}
