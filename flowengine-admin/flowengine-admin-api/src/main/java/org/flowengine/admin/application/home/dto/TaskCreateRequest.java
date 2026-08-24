package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 创建任务请求DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "创建任务请求DTO")
public class TaskCreateRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "任务标题不能为空")
    @Schema(description = "任务标题", required = true)
    private String title;

    @Schema(description = "任务描述")
    private String description;

    @Schema(description = "所属项目ID")
    private String projectId;

    @Schema(description = "所属阶段ID")
    private String stageId;

    @Schema(description = "负责人ID")
    private Long assigneeId;

    @Schema(description = "优先级: 1-低, 2-中, 3-高, 4-紧急")
    private Integer priority;

    @Schema(description = "开始日期")
    private String startDate;

    @Schema(description = "截止日期")
    private String dueDate;

    @Schema(description = "预估工时(小时)")
    private Double estimatedHours;

    @Schema(description = "完成进度(%)")
    private Integer progress;

    @Schema(description = "标签列表")
    private List<String> tags;

    @Schema(description = "参与人ID列表")
    private List<Long> participantIds;
}
