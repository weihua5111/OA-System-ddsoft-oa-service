package org.flowengine.community.application.oa.taskreport.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;

/**
 * 任务汇报创建 DTO
 */
@Data
@Schema(description = "任务汇报创建DTO")
public class TaskReportCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "任务ID")
    private Long taskId;

    @Schema(description = "汇报内容")
    private String content;

    @Schema(description = "附件")
    private String attachment;
}