package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import java.io.Serializable;

/**
 * 任务创建/更新DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class TaskCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目ID */
    @NotBlank(message = "项目ID不能为空")
    private String projectId;

    /** 阶段ID */
    private String stageId;

    /** 任务标题 */
    @NotBlank(message = "任务标题不能为空")
    private String title;

    /** 任务描述 */
    private String comment;

    /** 备注 */
    private String memo;

    /** 优先级 */
    private Integer priority;

    /** 紧急程度 */
    private String emergency;

    /** 任务类型 */
    private String type;

    /** 工时(小时) */
    private Integer workHour;

    /** 开始时间 */
    private String startTime;

    /** 截止时间 */
    private String deadline;

    /** 负责人ID */
    private String executorId;

    /** 负责人名称 */
    private String executorName;

    /** 负责人头像 */
    private String executorPhoto;

    /** 父任务ID */
    private String parentId;

    /** 进度 */
    private Integer progress;

    /** 标签 */
    private String label;

    /** 颜色 */
    private String color;
}
