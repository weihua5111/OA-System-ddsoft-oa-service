package org.flowengine.attendance.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 补签审批请求 DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "补签审批请求")
public class ReissueApproveDTO {

    @NotBlank(message = "申请ID不能为空")
    @Schema(description = "补签申请ID")
    private String reissueId;

    @NotBlank(message = "审批意见不能为空")
    @Schema(description = "审批结果: APPROVE-通过, REJECT-驳回")
    private String approveResult;

    @Schema(description = "审批备注")
    private String remark;
}