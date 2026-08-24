package org.flowengine.admin.web.personnel.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 合同终止请求 DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "合同终止请求")
public class ContractTerminateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "合同ID", required = true)
    @NotBlank(message = "合同ID不能为空")
    private String contractId;

    @Schema(description = "终止原因", required = true)
    @NotBlank(message = "终止原因不能为空")
    private String terminateReason;

    @Schema(description = "终止人ID")
    private String terminateBy;

    @Schema(description = "终止人姓名")
    private String terminateByName;

    @Schema(description = "终止日期")
    private String terminateDate;

    @Schema(description = "终止备注")
    private String remark;
}
