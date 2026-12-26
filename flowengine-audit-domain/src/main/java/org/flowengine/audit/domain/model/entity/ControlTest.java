package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 控制测试计划 / 结论：受测控制、期间、测试类型、样本量、结论与缺陷候选标记。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ControlTest extends AuditEntity {

    private String orgName;

    private String code;

    private String controlId;

    private String controlCode;

    private String controlName;

    private LocalDate periodStart;

    private LocalDate periodEnd;

    private String testType;

    private String method;

    private Integer populationSize;

    private Integer sampleSize;

    private String confidenceLevel;

    private String seed;

    private String conclusion;

    private String conclusionNote;

    private Integer isKeyControl;

    private Integer deficiencyCandidate;

    private String deficiencyId;

    private String testerId;

    private String testerName;

    private String reviewerId;

    private String reviewerName;

    private String status;

    private Integer deviationCount;

    private LocalDate nextTestAt;

    private String remark;
}
