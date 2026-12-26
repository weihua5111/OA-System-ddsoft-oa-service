package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CSA 内控自评价方案：年度、期间、范围、方法、工作组与完成情况统计。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CsaScheme extends AuditEntity {

    private String orgName;

    private String code;

    private String name;

    private Integer assessYear;

    private LocalDate periodStart;

    private LocalDate periodEnd;

    private String scope;

    private String method;

    private String scopeOrgs;

    private String scopeProcesses;

    private String workGroup;

    private String ownerId;

    private String ownerName;

    private LocalDate plannedStart;

    private LocalDate plannedEnd;

    private String status;

    private Integer questionCount;

    private Integer taskCount;

    private Integer submittedCount;

    private Integer reviewedCount;

    private String remark;
}
