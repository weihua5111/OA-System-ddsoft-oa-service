package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 关联数据数据传输对象
 */
@Data
@Schema(name = "RelatedDataDTO", description = "关联数据数据传输对象")
public class RelatedDataDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "数据ID")
    private Long id;

    @Schema(description = "流程实例ID")
    private String instId;

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "数据类型: FLOW/BOOKMARK/ATTACHMENT/OTHER")
    private String dataType;

    @Schema(description = "数据键")
    private String dataKey;

    @Schema(description = "数据值(JSON)")
    private String dataValue;

    @Schema(description = "创建人")
    private Long createUser;
}
