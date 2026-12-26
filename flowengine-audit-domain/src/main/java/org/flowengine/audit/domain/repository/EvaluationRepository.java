package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.EvaluationReport;
import org.flowengine.audit.domain.model.entity.EvaluationSection;
import org.flowengine.audit.domain.model.query.EvaluationQuery;
import org.flowengine.audit.domain.model.query.PageData;

import java.util.List;

/**
 * 评价报告 + 章节仓储端口。
 */
public interface EvaluationRepository {

    PageData<EvaluationReport> page(EvaluationQuery query);

    EvaluationReport findById(String id);

    EvaluationReport findByCode(String code);

    void insert(EvaluationReport report);

    void update(EvaluationReport report);

    void softDelete(String id);

    List<EvaluationSection> listSections(String reportId);

    EvaluationSection findSectionById(String sectionId);

    void insertSection(EvaluationSection section);

    void updateSection(EvaluationSection section);

    void softDeleteSection(String sectionId);
}
