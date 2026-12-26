package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * CSA 问卷题目：维度、权重、1–5 评分标准与证据要求。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CsaQuestion extends AuditEntity {

    private String schemeId;

    private String code;

    private String dimension;

    private String title;

    private String description;

    private BigDecimal weight;

    private String scoreStd;

    private Integer evidenceRequired;

    private String evidenceDesc;

    private String riskId;

    private String controlId;

    private Integer sort;

    private String status;
}
