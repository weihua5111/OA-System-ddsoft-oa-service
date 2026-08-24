package org.flowengine.community.domain.model.oa.project.value;

/**
 * 项目状态枚举
 */
public enum ProjectStatusEnum {
    PLANNING("0", "规划中"),
    ACTIVE("1", "进行中"),
    SUSPENDED("2", "已暂停"),
    COMPLETED("3", "已完成"),
    ARCHIVED("4", "已归档");

    private final String code;
    private final String desc;

    ProjectStatusEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() { return code; }
    public String getDesc() { return desc; }
}
