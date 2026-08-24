package org.flowengine.workflow.application.workflow.dto;

/**
 * 分类树类型枚举
 * @author ChenWeihua
 * @since JDK 25
 */
public enum TreeTypeEnum {
    /** 通用分类树 */
    NORMAL("通用分类树"),
    /** 监控分类树 */
    MONITOR("监控分类树"),
    /** 实例分类树 */
    INSTANCE("实例分类树"),
    /** 应用分类树 */
    APPLY("应用分类树"),
    /** 部署分类树 */
    DEPLOY("部署分类树"),
    /** 所有流程分类树 */
    ALL("所有流程分类树");

    private final String description;

    TreeTypeEnum(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
