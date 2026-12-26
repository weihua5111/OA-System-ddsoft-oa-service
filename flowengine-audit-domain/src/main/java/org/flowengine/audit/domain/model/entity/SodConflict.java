package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * SoD 冲突记录：用户、冲突对、来源角色、等级、状态、处理措施、豁免期限与审批人。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class SodConflict extends AuditEntity {

    private String ruleId;

    private String ruleCode;

    private String ruleName;

    private String scanLogId;

    private String userId;

    private String userName;

    private String roleA;

    private String roleB;

    private String conflictDesc;

    /** HIGH 高 / MEDIUM 中 / LOW 低 */
    private String riskLevel;

    /** OPEN 待处理 / RESOLVED 已整改 / WAIVED 已豁免 / IGNORED 已忽略 */
    private String status;

    /** SCAN 扫描 / MANUAL 人工登记 */
    private String source;

    private String handleMeasure;

    private String handler;

    private LocalDateTime handledAt;

    private String waiveReason;

    private String waiveApprover;

    private LocalDate waiveDeadline;

    private LocalDateTime waivedAt;

    private String remark;
}
