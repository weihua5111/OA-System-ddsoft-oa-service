package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 印章使用记录数据传输对象
 */
@Data
@Schema(name = "StampUsageDTO", description = "印章使用记录数据传输对象")
public class StampUsageDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "使用记录ID")
    private Long id;

    @Schema(description = "印章ID")
    private Long stampId;

    @Schema(description = "流程实例ID")
    private String instId;

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "X坐标")
    private Integer stampX;

    @Schema(description = "Y坐标")
    private Integer stampY;

    @Schema(description = "页码")
    private Integer stampPage;

    @Schema(description = "使用人ID")
    private Long userId;

    @Schema(description = "印章名称")
    private String stampName;

    @Schema(description = "印章路径")
    private String stampPath;
}
