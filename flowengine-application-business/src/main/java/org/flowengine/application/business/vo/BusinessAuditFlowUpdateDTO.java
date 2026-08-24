package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 业务审核流程更新DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务审核流程更新DTO")
public class BusinessAuditFlowUpdateDTO {

    @Schema(description = "流程ID")
    @NotNull(message = "流程ID不能为空")
    private Long id;

    @Schema(description = "业务ID")
    private Long businessId;

    @Schema(description = "业务类型")
    private String businessType;

    @Schema(description = "审核类型：1-自动审核 2-人工审核 3-混合审核")
    private Integer auditType;

    @Schema(description = "流程定义ID")
    private String flowDefinitionId;

    @Schema(description = "流程定义KEY")
    private String processKey;

    @Schema(description = "流程定义名称")
    private String processName;

    @Schema(description = "流程版本")
    private Integer processVersion;

    @Schema(description = "流程节点配置(JSON)")
    private String nodeConfig;

    @Schema(description = "状态（0-禁用 1-启用）")
    private Integer status;

    @Schema(description = "备注")
    private String remark;
}
