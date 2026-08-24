package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 价格审核 DTO
 */
@Data
@Schema(description = "价格审核请求参数")
public class PriceAuditDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "价格ID")
    private String priceId;

    @Schema(description = "审核状态: pending-待审核, approved-已通过, rejected-已拒绝")
    private String auditStatus;

    @Schema(description = "审核意见")
    private String auditOpinion;

    @Schema(description = "审核人")
    private String auditor;

    @Schema(description = "审核时间")
    private java.time.LocalDateTime auditTime;

    @Schema(description = "审核备注")
    private String remark;
}
