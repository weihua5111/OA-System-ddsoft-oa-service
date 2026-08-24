package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 业务审核配置创建DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务审核配置创建DTO")
public class BusinessAuditConfigCreateDTO {

    @Schema(description = "业务ID")
    @NotNull(message = "业务ID不能为空")
    private Long businessId;

    @Schema(description = "业务类型")
    @NotBlank(message = "业务类型不能为空")
    private String businessType;

    @Schema(description = "审核流程ID")
    private Long flowId;

    @Schema(description = "审核类型（1-自动审核 2-人工审核 3-混合审核）")
    private Integer auditType = 2;

    @Schema(description = "状态（0-禁用 1-启用）")
    private Integer status = 1;

    @Schema(description = "备注")
    private String remark;
}
