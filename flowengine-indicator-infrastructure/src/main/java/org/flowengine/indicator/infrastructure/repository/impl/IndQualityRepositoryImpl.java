package org.flowengine.indicator.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.indicator.domain.model.IndPage;
import org.flowengine.indicator.domain.model.IndQualityIssue;
import org.flowengine.indicator.domain.model.IndQualityRow;
import org.flowengine.indicator.domain.model.IndQualityRule;
import org.flowengine.indicator.domain.model.IndQuery;
import org.flowengine.indicator.domain.repository.IndQualityRepository;
import org.flowengine.indicator.infrastructure.mapper.IndQualityIssueMapper;
import org.flowengine.indicator.infrastructure.mapper.IndQualityMatrixMapper;
import org.flowengine.indicator.infrastructure.mapper.IndQualityRuleMapper;
import org.flowengine.indicator.infrastructure.persistence.IndQualityIssuePO;
import org.flowengine.indicator.infrastructure.persistence.IndQualityMatrixPO;
import org.flowengine.indicator.infrastructure.persistence.IndQualityRulePO;
import org.flowengine.indicator.infrastructure.persistence.converter.IndGovernanceModelConverter;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 20261115-chenweihua
 * 数据质量仓储实现。unitId='HQ' 表示全部（不过滤），与演示层口径一致。
 */
@RequiredArgsConstructor
@Repository
public class IndQualityRepositoryImpl implements IndQualityRepository {

    private final IndQualityMatrixMapper matrixMapper;
    private final IndQualityIssueMapper issueMapper;
    private final IndQualityRuleMapper ruleMapper;

    private static final String NOT_DELETED = "0";

    @Override
    public List<IndQualityRow> findMatrix() {
        return matrixMapper.selectList(Wrappers.<IndQualityMatrixPO>lambdaQuery())
                .stream()
                .map(IndGovernanceModelConverter::toQualityRow)
                .toList();
    }

    @Override
    public IndPage<IndQualityIssue> findIssues(IndQuery query) {
        LambdaQueryWrapper<IndQualityIssuePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(IndQualityIssuePO::getDelFlag, NOT_DELETED)
            .eq(query.getNature() != null && !query.getNature().isBlank(),
                IndQualityIssuePO::getNature, query.getNature())
            .eq(query.getStatus() != null && !query.getStatus().isBlank(),
                IndQualityIssuePO::getStatus, query.getStatus())
            .eq(query.getUnitId() != null && !query.getUnitId().isBlank() && !"HQ".equals(query.getUnitId()),
                IndQualityIssuePO::getUnitId, query.getUnitId())
            .orderByAsc(IndQualityIssuePO::getId);
        List<IndQualityIssue> list = issueMapper.selectList(wrapper).stream()
            .map(IndGovernanceModelConverter::toQualityIssue)
            .toList();
        return IndPage.of(list, list.size());
    }

    @Override
    public List<IndQualityIssue> findAllIssues() {
        return issueMapper.selectList(Wrappers.<IndQualityIssuePO>lambdaQuery()
                .eq(IndQualityIssuePO::getDelFlag, NOT_DELETED))
                .stream()
                .map(IndGovernanceModelConverter::toQualityIssue)
                .toList();
    }

    @Override
    public List<IndQualityRule> findRules() {
        return ruleMapper.selectList(Wrappers.<IndQualityRulePO>lambdaQuery()
                .orderByAsc(IndQualityRulePO::getSortNo))
                .stream()
                .map(IndGovernanceModelConverter::toQualityRule)
                .toList();
    }
}
