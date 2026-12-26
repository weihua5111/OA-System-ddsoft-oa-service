package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * CSA 答卷响应：任务下逐题评分与证据。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CsaResponse extends AuditEntity {

    private String schemeId;

    private String taskId;

    private String questionId;

    private String questionTitle;

    private String dimension;

    private BigDecimal score;

    private String evidenceIds;

    private String comment;

    private LocalDateTime respondedAt;
}
