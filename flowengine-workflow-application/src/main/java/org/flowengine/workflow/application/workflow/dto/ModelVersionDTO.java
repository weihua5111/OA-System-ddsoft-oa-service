package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程模型版本DTO
 */
@Data
@Schema(description = "流程模型版本")
public class ModelVersionDTO {

    @Schema(description = "版本记录ID")
    private Long id;

    @Schema(description = "版本号")
    private Integer version;

    @Schema(description = "模型XML")
    private String xml;

    @Schema(description = "创建人ID")
    private Long createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
