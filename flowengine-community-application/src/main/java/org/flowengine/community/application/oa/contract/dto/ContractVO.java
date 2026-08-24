package org.flowengine.community.application.oa.contract.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 合同 VO
 */
@Data
@Schema(description = "合同")
public class ContractVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "合同ID")
    private Long id;

    @Schema(description = "合同编号")
    private String contractNo;

    @Schema(description = "合同名称")
    private String contractName;

    @Schema(description = "客户名称")
    private String customerName;

    @Schema(description = "合同金额")
    private BigDecimal amount;

    @Schema(description = "签订日期")
    private LocalDateTime signDate;

    @Schema(description = "开始日期")
    private LocalDateTime startDate;

    @Schema(description = "结束日期")
    private LocalDateTime endDate;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "创建人")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}