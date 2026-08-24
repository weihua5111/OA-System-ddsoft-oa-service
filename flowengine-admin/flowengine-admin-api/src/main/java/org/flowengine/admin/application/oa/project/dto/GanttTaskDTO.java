package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 甘特图任务DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class GanttTaskDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 任务ID */
    private String id;

    /** 项目ID */
    private String projectId;

    /** 任务名称 */
    private String name;

    /** 父任务ID */
    private String parentId;

    /** 开始日期 */
    private String startDate;

    /** 结束日期 */
    private String endDate;

    /** 工时 */
    private Integer workHour;

    /** 进度 */
    private Integer progress;

    /** 状态 */
    private String status;

    /** 负责人名称 */
    private String managerName;

    /** 负责人ID */
    private String managerId;

    /** 优先级 */
    private Integer priority;

    /** 依赖任务ID */
    private String dependencyId;

    /** 子任务 */
    private List<GanttTaskDTO> children;
}
