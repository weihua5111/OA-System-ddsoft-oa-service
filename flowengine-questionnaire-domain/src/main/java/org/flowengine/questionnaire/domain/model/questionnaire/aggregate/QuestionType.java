package org.flowengine.questionnaire.domain.model.questionnaire.aggregate;

/**
 * 题目类型枚举
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
public enum QuestionType {
    /**
     * 单选题
     */
    SINGLE_CHOICE(1, "单选题"),

    /**
     * 多选题
     */
    MULTIPLE_CHOICE(2, "多选题"),

    /**
     * 填空题
     */
    FILL_BLANK(3, "填空题"),

    /**
     * 评分题
     */
    RATING(4, "评分题");

    private final int code;
    private final String description;

    QuestionType(int code, String description) {
        this.code = code;
        this.description = description;
    }

    public int getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public static QuestionType fromCode(int code) {
        for (QuestionType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw new IllegalArgumentException("未知的题目类型: " + code);
    }
}
