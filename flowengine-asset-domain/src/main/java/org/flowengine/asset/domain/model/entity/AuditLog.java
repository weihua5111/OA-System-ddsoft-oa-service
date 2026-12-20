package org.flowengine.asset.domain.model.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 字段级审计。20261219-chenweihua：金额类字段只记「是否变更」，不把原值写进审计表。
 */
@Data
public class AuditLog {

    private Long id;
    private String tableName;
    private Long recordId;
    private String action;
    private String changes;
    private Long operator;
    private String operatorName;
    private LocalDateTime operationTime;
    private String tenantId;
    private String delFlag = "0";
    private Long createBy;
    private LocalDateTime createTime;
}
