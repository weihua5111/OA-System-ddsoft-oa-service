package org.flowengine.indicator.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.indicator.domain.model.IndAlertInhibition;
import org.flowengine.indicator.domain.model.IndAlertResult;
import org.flowengine.indicator.domain.model.IndAlertRoute;
import org.flowengine.indicator.domain.model.IndAlertRule;
import org.flowengine.indicator.domain.model.IndAlertSilence;
import org.flowengine.indicator.domain.model.IndPage;
import org.flowengine.indicator.domain.model.IndQuery;
import org.flowengine.indicator.domain.model.IndRuleTemplate;
import org.flowengine.indicator.domain.repository.IndAlertRepository;
import org.flowengine.indicator.infrastructure.mapper.IndAlertInhibitionMapper;
import org.flowengine.indicator.infrastructure.mapper.IndAlertResultMapper;
import org.flowengine.indicator.infrastructure.mapper.IndAlertRouteMapper;
import org.flowengine.indicator.infrastructure.mapper.IndAlertRuleMapper;
import org.flowengine.indicator.infrastructure.mapper.IndAlertSilenceMapper;
import org.flowengine.indicator.infrastructure.mapper.IndRuleTemplateMapper;
import org.flowengine.indicator.infrastructure.persistence.IndAlertInhibitionPO;
import org.flowengine.indicator.infrastructure.persistence.IndAlertResultPO;
import org.flowengine.indicator.infrastructure.persistence.IndAlertRoutePO;
import org.flowengine.indicator.infrastructure.persistence.IndAlertRulePO;
import org.flowengine.indicator.infrastructure.persistence.IndAlertSilencePO;
import org.flowengine.indicator.infrastructure.persistence.IndRuleTemplatePO;
import org.flowengine.indicator.infrastructure.persistence.converter.IndGovernanceModelConverter;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 20261115-chenweihua
 * 告警治理仓储实现。分页口径与演示层一致：无 sort 时 DB 分页，有 sort 时带上限取回由应用层内存排序。
 */
@RequiredArgsConstructor
@Repository
public class IndAlertRepositoryImpl implements IndAlertRepository {

    private final IndAlertRuleMapper ruleMapper;
    private final IndRuleTemplateMapper ruleTemplateMapper;
    private final IndAlertResultMapper resultMapper;
    private final IndAlertSilenceMapper silenceMapper;
    private final IndAlertInhibitionMapper inhibitionMapper;
    private final IndAlertRouteMapper routeMapper;

    private static final String NOT_DELETED = "0";

    @Override
    public IndPage<IndAlertRule> findRules(IndQuery query) {
        LambdaQueryWrapper<IndAlertRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(IndAlertRulePO::getDelFlag, NOT_DELETED)
            .eq(query.getIndicatorId() != null && !query.getIndicatorId().isBlank(),
                IndAlertRulePO::getIndicatorId, query.getIndicatorId())
            .orderByAsc(IndAlertRulePO::getId);
        List<IndAlertRule> list = ruleMapper.selectList(wrapper).stream()
            .map(IndGovernanceModelConverter::toRule)
            .toList();
        return IndPage.of(list, list.size());
    }

    @Override
    public List<IndRuleTemplate> findRuleTemplates() {
        return ruleTemplateMapper.selectList(Wrappers.<IndRuleTemplatePO>lambdaQuery()
                .orderByAsc(IndRuleTemplatePO::getId))
                .stream()
                .map(IndGovernanceModelConverter::toRuleTemplate)
                .toList();
    }

    @Override
    public IndPage<IndAlertResult> findResults(IndQuery query) {
        LambdaQueryWrapper<IndAlertResultPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(IndAlertResultPO::getDelFlag, NOT_DELETED)
            .eq(query.getLevel() != null && !query.getLevel().isBlank(),
                IndAlertResultPO::getLevel, query.getLevel())
            .eq(query.getIndicatorId() != null && !query.getIndicatorId().isBlank(),
                IndAlertResultPO::getIndicatorId, query.getIndicatorId())
            .eq(query.getUnitId() != null && !query.getUnitId().isBlank() && !"HQ".equals(query.getUnitId()),
                IndAlertResultPO::getUnitId, query.getUnitId())
            .orderByAsc(IndAlertResultPO::getId);
        List<IndAlertResult> list = resultMapper.selectList(wrapper).stream()
            .map(IndGovernanceModelConverter::toResult)
            .toList();
        return IndPage.of(list, list.size());
    }

    @Override
    public List<IndAlertSilence> findSilences() {
        return silenceMapper.selectList(Wrappers.<IndAlertSilencePO>lambdaQuery()
                .eq(IndAlertSilencePO::getDelFlag, NOT_DELETED)
                .orderByAsc(IndAlertSilencePO::getId))
                .stream()
                .map(IndGovernanceModelConverter::toSilence)
                .toList();
    }

    @Override
    public List<IndAlertInhibition> findInhibitions() {
        return inhibitionMapper.selectList(Wrappers.<IndAlertInhibitionPO>lambdaQuery()
                .eq(IndAlertInhibitionPO::getDelFlag, NOT_DELETED)
                .orderByAsc(IndAlertInhibitionPO::getId))
                .stream()
                .map(IndGovernanceModelConverter::toInhibition)
                .toList();
    }

    @Override
    public List<IndAlertRoute> findRoutes() {
        return routeMapper.selectList(Wrappers.<IndAlertRoutePO>lambdaQuery()
                .eq(IndAlertRoutePO::getDelFlag, NOT_DELETED)
                .orderByAsc(IndAlertRoutePO::getId))
                .stream()
                .map(IndGovernanceModelConverter::toRoute)
                .toList();
    }

    @Override
    public List<IndAlertResult> findAllResults() {
        return resultMapper.selectList(Wrappers.<IndAlertResultPO>lambdaQuery()
                .eq(IndAlertResultPO::getDelFlag, NOT_DELETED))
                .stream()
                .map(IndGovernanceModelConverter::toResult)
                .toList();
    }

    @Override
    public IndAlertRule findRuleById(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        IndAlertRulePO po = ruleMapper.selectOne(Wrappers.<IndAlertRulePO>lambdaQuery()
            .eq(IndAlertRulePO::getId, id)
            .eq(IndAlertRulePO::getDelFlag, NOT_DELETED)
            .last("LIMIT 1"));
        return IndGovernanceModelConverter.toRule(po);
    }

    @Override
    public String findDuplicateRuleId(IndAlertRule rule) {
        LambdaQueryWrapper<IndAlertRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(IndAlertRulePO::getDelFlag, NOT_DELETED);
        // 六元组唯一性：null 值用 isNull（eq(null) 生成 =null 恒不匹配，会漏判重复）
        eqOrNull(wrapper, IndAlertRulePO::getIndicatorId, rule.getIndicatorId());
        eqOrNull(wrapper, IndAlertRulePO::getCaliber, rule.getCaliber());
        eqOrNull(wrapper, IndAlertRulePO::getScene, rule.getScene());
        eqOrNull(wrapper, IndAlertRulePO::getLevel, rule.getLevel());
        eqOrNull(wrapper, IndAlertRulePO::getEffective, rule.getEffective());
        eqOrNull(wrapper, IndAlertRulePO::getCycle, rule.getCycle());
        if (rule.getId() != null && !rule.getId().isBlank()) {
            wrapper.ne(IndAlertRulePO::getId, rule.getId());
        }
        wrapper.last("LIMIT 1");
        IndAlertRulePO dup = ruleMapper.selectOne(wrapper);
        return dup != null ? dup.getId() : null;
    }

    private static void eqOrNull(LambdaQueryWrapper<IndAlertRulePO> wrapper,
                                 com.baomidou.mybatisplus.core.toolkit.support.SFunction<IndAlertRulePO, ?> column,
                                 String value) {
        if (value == null) {
            wrapper.isNull(column);
        } else {
            wrapper.eq(column, value);
        }
    }

    @Override
    public void saveRule(IndAlertRule rule) {
        IndAlertRulePO po = IndGovernanceModelConverter.toRulePO(rule);
        IndAlertRulePO existing = po.getId() != null ? ruleMapper.selectById(po.getId()) : null;
        if (existing != null && NOT_DELETED.equals(existing.getDelFlag())) {
            po.setUpdateBy(IndWriteSupport.userId());
            po.setUpdateTime(IndWriteSupport.now());
            ruleMapper.updateById(po);
            return;
        }
        if (po.getId() == null || po.getId().isBlank()) {
            po.setId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getIdStr());
        }
        po.setDelFlag(NOT_DELETED);
        po.setTenantId(IndWriteSupport.tenantId());
        po.setVersion(0);
        Long userId = IndWriteSupport.userId();
        java.time.LocalDateTime now = IndWriteSupport.now();
        po.setCreateBy(userId);
        po.setCreateTime(now);
        po.setUpdateBy(userId);
        po.setUpdateTime(now);
        ruleMapper.insert(po);
    }

    @Override
    public void updateRuleEnabled(String id, boolean enabled) {
        IndAlertRulePO po = new IndAlertRulePO();
        po.setId(id);
        po.setEnabled(enabled ? "1" : "0");
        po.setUpdateBy(IndWriteSupport.userId());
        po.setUpdateTime(IndWriteSupport.now());
        ruleMapper.updateById(po);
    }

    @Override
    public void saveSilence(IndAlertSilence silence) {
        IndAlertSilencePO po = IndGovernanceModelConverter.toSilencePO(silence);
        IndAlertSilencePO existing = po.getId() != null ? silenceMapper.selectById(po.getId()) : null;
        if (existing != null && NOT_DELETED.equals(existing.getDelFlag())) {
            po.setUpdateBy(IndWriteSupport.userId());
            po.setUpdateTime(IndWriteSupport.now());
            silenceMapper.updateById(po);
            return;
        }
        if (po.getId() == null || po.getId().isBlank()) {
            po.setId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getIdStr());
        }
        po.setDelFlag(NOT_DELETED);
        po.setTenantId(IndWriteSupport.tenantId());
        Long userId = IndWriteSupport.userId();
        java.time.LocalDateTime now = IndWriteSupport.now();
        po.setCreateBy(userId);
        po.setCreateTime(now);
        po.setUpdateBy(userId);
        po.setUpdateTime(now);
        silenceMapper.insert(po);
    }

    @Override
    public void saveInhibition(IndAlertInhibition inhibition) {
        IndAlertInhibitionPO po = IndGovernanceModelConverter.toInhibitionPO(inhibition);
        IndAlertInhibitionPO existing = po.getId() != null ? inhibitionMapper.selectById(po.getId()) : null;
        if (existing != null && NOT_DELETED.equals(existing.getDelFlag())) {
            po.setUpdateBy(IndWriteSupport.userId());
            po.setUpdateTime(IndWriteSupport.now());
            inhibitionMapper.updateById(po);
            return;
        }
        if (po.getId() == null || po.getId().isBlank()) {
            po.setId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getIdStr());
        }
        po.setDelFlag(NOT_DELETED);
        po.setTenantId(IndWriteSupport.tenantId());
        Long userId = IndWriteSupport.userId();
        java.time.LocalDateTime now = IndWriteSupport.now();
        po.setCreateBy(userId);
        po.setCreateTime(now);
        po.setUpdateBy(userId);
        po.setUpdateTime(now);
        inhibitionMapper.insert(po);
    }

    @Override
    public void saveRoute(IndAlertRoute route) {
        IndAlertRoutePO po = IndGovernanceModelConverter.toRoutePO(route);
        IndAlertRoutePO existing = po.getId() != null ? routeMapper.selectById(po.getId()) : null;
        if (existing != null && NOT_DELETED.equals(existing.getDelFlag())) {
            po.setUpdateBy(IndWriteSupport.userId());
            po.setUpdateTime(IndWriteSupport.now());
            routeMapper.updateById(po);
            return;
        }
        if (po.getId() == null || po.getId().isBlank()) {
            po.setId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getIdStr());
        }
        po.setDelFlag(NOT_DELETED);
        po.setTenantId(IndWriteSupport.tenantId());
        Long userId = IndWriteSupport.userId();
        java.time.LocalDateTime now = IndWriteSupport.now();
        po.setCreateBy(userId);
        po.setCreateTime(now);
        po.setUpdateBy(userId);
        po.setUpdateTime(now);
        routeMapper.insert(po);
    }
}
