package org.flowengine.oaproject.task.domain.ct.model;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 20261116-chenweihua：验收领域实体（ct_acceptance，ct 重构 T0-04）
 * provider=external 时经 ApprovalProvider SPI 挂流程引擎（用户自行对接）。
 */
@Data
public class Acceptance {

    private Long id;
    private Long taskId;
    private String mode;
    private String provider;
    private String externalInstanceId;
    private String acceptanceItems;
    private Integer result;
    private Integer score;
    private String comment;
    private Long approverId;
    private Integer passCount;
    private Integer requiredCount;
    private LocalDateTime approveTime;
    private Long createBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String tenantId;
}