package org.flowengine.community.application.oa.tasklog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务日志 VO
 */
@Data
@Schema(description = "任务日志")
public class TaskLogVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "日志ID")
    private Long id;

    @Schema(description = "任务ID")
    private Long taskId;

    @Schema(description = "操作类型")
    private String actionType;

    @Schema(description = "操作人ID")
    private String operatorId;

    @Schema(description = "操作人名称")
    private String operatorName;

    @Schema(description = "操作内容")
    private String content;

    @Schema(description = "操作时间")
    private LocalDateTime operateTime;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}