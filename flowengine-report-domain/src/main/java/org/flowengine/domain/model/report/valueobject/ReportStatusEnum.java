package org.flowengine.domain.model.report.valueobject;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 报表状态枚举
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Getter
@AllArgsConstructor
public enum ReportStatusEnum {

    /**
     * 草稿
     */
    DRAFT("DRAFT", "草稿"),

    /**
     * 已发布
     */
    PUBLISHED("PUBLISHED", "已发布"),

    /**
     * 已归档
     */
    ARCHIVED("ARCHIVED", "已归档");

    private final String code;
    private final String desc;

    public static ReportStatusEnum getByCode(String code) {
        for (ReportStatusEnum status : values()) {
            if (status.getCode().equals(code)) {
                return status;
            }
        }
        return null;
    }

    public boolean canPublish() {
        return this == DRAFT;
    }

    public boolean canEdit() {
        return this == DRAFT || this == ARCHIVED;
    }

    public boolean canArchive() {
        return this == PUBLISHED;
    }
}