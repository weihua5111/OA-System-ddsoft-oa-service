package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 业务审核配置更新DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务审核配置更新DTO")
public class BusinessAuditConfigUpdateDTO {

    @Schema(description = "配置ID")
    @NotNull(message = "配置ID不能为空")
    private Long id;

    @Schema(description = "业务ID")
    private Long businessId;

    @Schema(description = "业务类型")
    private String businessType;

    @Schema(description = "审核流程ID")
    private Long flowId;

    @Schema(description = "审核类型（1-自动审核 2-人工审核 3-混合审核）")
    private Integer auditType;

    @Schema(description = "状态（0-禁用 1-启用）")
    private Integer status;

    @Schema(description = "备注")
    private String remark;
}
