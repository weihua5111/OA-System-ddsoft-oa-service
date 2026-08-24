package org.flowengine.workflow.application.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程模型版本DTO
 */
@Data
@Schema(description = "流程模型版本DTO")
public class FlowModelVersionDTO {

    @Schema(description = "模型ID（19位Long的字符串形式，避免前端JS Number精度丢失）")
    private String id;

    @Schema(description = "版本号")
    private Integer version;

    @Schema(description = "版本名称")
    private String name;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "创建人")
    private Long createBy;

    @Schema(description = "模型XML")
    private String xml;
}
