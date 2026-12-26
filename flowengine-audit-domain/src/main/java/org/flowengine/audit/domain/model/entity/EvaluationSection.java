package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 评价报告章节：正文 + 数据块（自动取数表达式与结果快照）。签发后只读。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class EvaluationSection extends AuditEntity {

    private String reportId;

    private Integer sectionNo;

    private String title;

    private String content;

    private String dataBlockJson;

    private Integer sort;
}
