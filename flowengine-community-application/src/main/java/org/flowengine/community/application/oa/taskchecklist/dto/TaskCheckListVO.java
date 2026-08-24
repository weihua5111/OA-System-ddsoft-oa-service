package org.flowengine.community.application.oa.taskchecklist.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务检查项 VO
 */
@Data
@Schema(description = "任务检查项")
public class TaskCheckListVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "检查项ID")
    private Long id;

    @Schema(description = "任务ID")
    private Long taskId;

    @Schema(description = "检查项内容")
    private String content;

    @Schema(description = "是否完成(0-未完成 1-已完成)")
    private Integer completed;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "完成时间")
    private LocalDateTime completedTime;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}