package org.flowengine.im.domain.model.value;

/**
 * Welcome Message Type - Type of welcome message
 *
 * @author 陈伟华
 */
public enum WelcomeMessageType {

    /**
     * Text message
     */
    TEXT("text", "Text"),

    /**
     * Image message
     */
    IMAGE("image", "Image"),

    /**
     * Audio message
     */
    AUDIO("audio", "Audio"),

    /**
     * Rich text / HTML content
     */
    RICH_TEXT("rich_text", "Rich Text");

    private final String code;
    private final String description;

    WelcomeMessageType(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public static WelcomeMessageType fromCode(String code) {
        for (WelcomeMessageType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return TEXT;
    }
}
