package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 项目阶段DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ProjectStageDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 阶段ID */
    private String id;

    /** 项目ID */
    private String projectId;

    /** 阶段名称 */
    private String name;

    /** 阶段描述 */
    private String description;

    /** 开始时间 */
    private String startTime;

    /** 结束时间 */
    private String endTime;

    /** 状态 */
    private Integer status;

    /** 状态名称 */
    private String statusName;

    /** 排序 */
    private Integer sort;

    /** 任务数量 */
    private Integer taskCount;

    /** 已完成任务数量 */
    private Integer completedTaskCount;

    /** 进度 */
    private Integer progress;
}
