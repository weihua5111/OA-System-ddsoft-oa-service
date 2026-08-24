package org.flowengine.domain.model.report.valueobject;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 报表类型枚举
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Getter
@AllArgsConstructor
public enum ReportTypeEnum {

    /**
     * 表格报表
     */
    TABLE("TABLE", "表格报表"),

    /**
     * 图表报表
     */
    CHART("CHART", "图表报表"),

    /**
     * 混合报表
     */
    MIXED("MIXED", "混合报表");

    private final String code;
    private final String desc;

    public static ReportTypeEnum getByCode(String code) {
        for (ReportTypeEnum type : values()) {
            if (type.getCode().equals(code)) {
                return type;
            }
        }
        return null;
    }

    public boolean isTable() {
        return this == TABLE;
    }

    public boolean isChart() {
        return this == CHART;
    }

    public boolean isMixed() {
        return this == MIXED;
    }
}