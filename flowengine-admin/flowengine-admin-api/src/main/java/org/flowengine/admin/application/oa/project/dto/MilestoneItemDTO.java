package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 里程碑DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class MilestoneItemDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 里程碑ID */
    private String id;

    /** 项目ID */
    private String projectId;

    /** 里程碑名称 */
    private String name;

    /** 里程碑描述 */
    private String description;

    /** 截止日期 */
    private String deadline;

    /** 完成日期 */
    private String finishDate;

    /** 状态 */
    private Integer status;

    /** 状态名称 */
    private String statusName;

    /** 负责人ID */
    private Long leaderId;

    /** 负责人名称 */
    private String leaderName;

    /** 负责人头像 */
    private String leaderPhoto;

    /** 关联任务数量 */
    private Integer taskCount;

    /** 已完成任务数量 */
    private Integer completedTaskCount;

    /** 进度 */
    private Integer progress;

    /** 排序 */
    private Integer sort;
}
