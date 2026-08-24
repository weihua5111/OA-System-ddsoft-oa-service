package org.flowengine.community.domain.model.oa.project.value;

/**
 * 面板类型枚举
 */
public enum PanelType {
    BACKLOG("backlog", "待办"),
    IN_PROGRESS("in_progress", "进行中"),
    REVIEW("review", "审核中"),
    DONE("done", "已完成");

    private final String code;
    private final String desc;

    PanelType(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() { return code; }
    public String getDesc() { return desc; }
}
