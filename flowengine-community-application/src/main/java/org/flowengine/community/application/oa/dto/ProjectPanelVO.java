package org.flowengine.community.application.oa.dto;

import java.time.LocalDateTime;

/**
 * 项目面板VO - 用于看板、甘特图、日历等视图展示
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record ProjectPanelVO(
    String id,
    String projectId,
    String panelType,
    String panelName,
    String panelConfig,
    Integer sort,
    String isDefault,
    String createTime
) {
    /**
     * 面板类型枚举
     */
    public enum PanelType {
        KANBAN("kanban", "看板视图"),
        GANTT("gantt", "甘特图视图"),
        CALENDAR("calendar", "日历视图"),
        DASHBOARD("dashboard", "统计面板");

        private final String code;
        private final String label;

        PanelType(String code, String label) {
            this.code = code;
            this.label = label;
        }

        public String getCode() {
            return code;
        }

        public String getLabel() {
            return label;
        }

        public static PanelType fromCode(String code) {
            for (PanelType t : values()) {
                if (t.code.equals(code)) return t;
            }
            return KANBAN;
        }
    }

    /**
     * 创建默认看板面板
     */
    public static ProjectPanelVO defaultKanban(String projectId) {
        return new ProjectPanelVO(
            null, projectId, 
            PanelType.KANBAN.getCode(), 
            "默认看板", 
            "{\"columns\":[\"todo\",\"inProgress\",\"done\"]}",
            0, "1", null
        );
    }

    /**
     * 创建默认甘特图面板
     */
    public static ProjectPanelVO defaultGantt(String projectId) {
        return new ProjectPanelVO(
            null, projectId,
            PanelType.GANTT.getCode(),
            "默认甘特图",
            "{}",
            1, "1", null
        );
    }

    /**
     * 创建默认日历面板
     */
    public static ProjectPanelVO defaultCalendar(String projectId) {
        return new ProjectPanelVO(
            null, projectId,
            PanelType.CALENDAR.getCode(),
            "默认日历",
            "{}",
            2, "1", null
        );
    }
}
