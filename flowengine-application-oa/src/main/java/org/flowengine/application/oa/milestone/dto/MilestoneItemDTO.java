package org.flowengine.application.oa.milestone.dto;

import lombok.Data;
import java.io.Serializable;

/**
 * 里程碑列表项DTO
 */
@Data
public class MilestoneItemDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 里程碑ID */
    private String id;

    /** 里程碑编号 */
    private String milestoneNo;

    /** 里程碑名称 */
    private String name;

    /** 项目ID */
    private String projectId;

    /** 项目名称 */
    private String projectName;

    /** 里程碑类型 */
    private String type;

    /** 类型名称 */
    private String typeName;

    /** 重要性 */
    private String important;

    /** 状态 */
    private Integer status;

    /** 状态名称 */
    private String statusName;

    /** 开始时间 */
    private String startTime;

    /** 截止时间 */
    private String deadline;

    /** 完成时间 */
    private String finishTime;

    /** 负责人ID */
    private String principal;

    /** 负责人姓名 */
    private String principalName;

    /** 负责人头像 */
    private String principalImage;

    /** 任务数量 */
    private Integer taskCount;

    /** 已完成任务数量 */
    private Integer completedTaskCount;

    /** 里程碑进度 */
    private Integer progress;

    /** 标签 */
    private String label;

    /** 颜色 */
    private String color;

    /** 收藏标记 */
    private String favorites;

    /** 创建时间 */
    private String createTime;
}
