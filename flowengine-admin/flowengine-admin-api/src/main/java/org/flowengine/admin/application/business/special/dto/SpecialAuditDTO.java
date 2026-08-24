package org.flowengine.admin.application.business.special.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 专题审核 DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "专题审核DTO")
public class SpecialAuditDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "专题ID", required = true)
    @NotBlank(message = "专题ID不能为空")
    private String id;

    @Schema(description = "专题类型: service-服务专题, work-办事专题, app-应用专题", required = true)
    @NotBlank(message = "专题类型不能为空")
    private String specialType;

    @Schema(description = "审核状态: approved-通过, rejected-拒绝", required = true)
    @NotBlank(message = "审核状态不能为空")
    private String auditStatus;

    @Schema(description = "审核意见")
    private String auditRemark;
}
