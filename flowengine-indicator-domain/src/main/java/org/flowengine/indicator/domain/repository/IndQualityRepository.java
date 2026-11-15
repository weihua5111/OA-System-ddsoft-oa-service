package org.flowengine.indicator.domain.repository;

import org.flowengine.indicator.domain.model.IndPage;
import org.flowengine.indicator.domain.model.IndQualityIssue;
import org.flowengine.indicator.domain.model.IndQualityRow;
import org.flowengine.indicator.domain.model.IndQualityRule;
import org.flowengine.indicator.domain.model.IndQuery;

import java.util.List;

/**
 * 20261115-chenweihua
 * 数据质量仓储端口（矩阵/问题/规则）。
 */
public interface IndQualityRepository {

    /** 质量矩阵全量行 */
    List<IndQualityRow> findMatrix();

    /** 质量问题：按 nature/status/unitId 过滤 + 分页 */
    IndPage<IndQualityIssue> findIssues(IndQuery query);

    /** 全部质量问题（供汇总统计，不分页） */
    List<IndQualityIssue> findAllIssues();

    /** 质量规则全量（按 sort_no 升序） */
    List<IndQualityRule> findRules();
}
