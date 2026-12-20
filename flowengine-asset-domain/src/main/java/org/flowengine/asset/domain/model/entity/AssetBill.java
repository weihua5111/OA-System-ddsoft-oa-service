package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 单据主表；审批状态与生效状态是两个独立维度；显式字段便于领域策略直接校验，不依赖持久化框架。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetBill extends AssetBaseEntity {

    private String billNo;
    private String billType;
    private String title;
    private Long applicantId;
    private String applicantName;
    private Long deptId;
    private String deptName;
    private String reason;
    private LocalDateTime applyTime;
    private LocalDate expectedDate;
    private String approveStatus = "DRAFT";
    private LocalDateTime approveTime;
    private Long approverId;
    private String effectStatus = "NONE";
    private LocalDateTime effectTime;
    private String flowInstanceId;
    private BigDecimal amount;
    private String remark;
}
