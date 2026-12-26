package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.Risk;
import org.flowengine.audit.domain.model.entity.RiskAssessment;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.RiskQuery;
import org.flowengine.audit.domain.model.stat.CountGroup;
import org.flowengine.audit.domain.model.stat.RiskBrief;
import org.flowengine.audit.domain.model.stat.HeatmapCell;

import java.util.List;

/**
 * 风险库 + 风险评估记录仓储端口。
 */
public interface RiskRepository {

    PageData<Risk> page(RiskQuery query);

    Risk findById(String id);

    Risk findByCode(String code);

    void insert(Risk risk);

    void update(Risk risk);

    void softDelete(String id);

    long countByCategory(String categoryId);

    long countAll();

    long countKey();

    long countByStatus(String status);

    List<CountGroup> countByDimension();

    List<CountGroup> countByLevel();

    List<HeatmapCell> heatmap();

    List<Risk> listTop(int limit);

    /** 覆盖分析用：全部有效风险（不含已取消）的简要清单 */
    List<RiskBrief> listBriefs();

    void insertAssessment(RiskAssessment assessment);

    List<RiskAssessment> listAssessments(String riskId, int limit);

    long countAssessments();

    List<RiskAssessment> listRecentAssessments(int limit);
}