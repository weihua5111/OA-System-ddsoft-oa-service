package org.flowengine.questionnaire.domain.model.questionnaire.aggregate;

/**
 * 问卷状态枚举
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
public enum QuestionnaireStatus {
    /**
     * 草稿
     */
    DRAFT(0, "草稿"),

    /**
     * 已发布
     */
    PUBLISHED(1, "已发布"),

    /**
     * 已关闭
     */
    CLOSED(2, "已关闭");

    private final int code;
    private final String description;

    QuestionnaireStatus(int code, String description) {
        this.code = code;
        this.description = description;
    }

    public int getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public static QuestionnaireStatus fromCode(int code) {
        for (QuestionnaireStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        throw new IllegalArgumentException("未知的问卷状态: " + code);
    }
}
