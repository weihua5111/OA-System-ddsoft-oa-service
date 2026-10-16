package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.TimingSubmitRule;
import org.flowengine.workflow.domain.repository.TimingSubmitRuleRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.TimingSubmitRuleMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitRulePO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 定时提交规则仓储适配器
 * 通过 TimingSubmitRuleMapper 操作 fe_wf_timing_submit_rule 表
 *
 * @author weihua
 * @date 2026-09-04
 */
@Component
@RequiredArgsConstructor
public class TimingSubmitRuleRepositoryAdapter implements TimingSubmitRuleRepository {

    private final TimingSubmitRuleMapper timingSubmitRuleMapper;

    @Override
    public Optional<TimingSubmitRule> findByDefinitionId(String definitionId, Integer procVersion) {
        if (definitionId == null || definitionId.isBlank()) {
            return Optional.empty();
        }
        TimingSubmitRulePO po = timingSubmitRuleMapper.selectByDefinitionId(definitionId, procVersion);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public List<TimingSubmitRule> findByModelKey(String modelKeyOrModelId) {
        if (modelKeyOrModelId == null || modelKeyOrModelId.isBlank()) {
            return List.of();
        }
        List<TimingSubmitRulePO> list = timingSubmitRuleMapper.selectByModelKey(modelKeyOrModelId);
        if (list == null) {
            return List.of();
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<TimingSubmitRule> findByModelKey(String modelKeyOrModelId, Integer procVersion) {
        if (modelKeyOrModelId == null || modelKeyOrModelId.isBlank() || procVersion == null || procVersion < 1) {
            return List.of();
        }
        List<TimingSubmitRulePO> list =
                timingSubmitRuleMapper.selectByModelKeyAndVersion(modelKeyOrModelId, procVersion);
        if (list == null) {
            return List.of();
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public TimingSubmitRule save(TimingSubmitRule rule) {
        TimingSubmitRulePO po = toPO(rule);
        timingSubmitRuleMapper.insert(po);
        rule.setId(po.getId());
        return rule;
    }

    @Override
    public int update(TimingSubmitRule rule) {
        TimingSubmitRulePO po = toPO(rule);
        return timingSubmitRuleMapper.updateById(po);
    }

    @Override
    public int deleteByDefinitionId(String definitionId, Integer procVersion) {
        if (definitionId == null || definitionId.isBlank()) {
            return 0;
        }
        return timingSubmitRuleMapper.deleteByDefinitionId(definitionId, procVersion);
    }

    @Override
    public List<TimingSubmitRule> findAllEnabled() {
        List<TimingSubmitRulePO> list = timingSubmitRuleMapper.selectList(
                Wrappers.<TimingSubmitRulePO>lambdaQuery()
                        .eq(TimingSubmitRulePO::getEnabled, 1)
                        .eq(TimingSubmitRulePO::getDelFlag, 0)
        );
        if (list == null) {
            return List.of();
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    /**
     * PO 转领域模型
     */
    private TimingSubmitRule toDomain(TimingSubmitRulePO po) {
        if (po == null) {
            return null;
        }
        return TimingSubmitRule.builder()
                .id(po.getId())
                .definitionId(po.getDefinitionId())
                .procVersion(po.getProcVersion())
                .enabled(po.getEnabled())
                .rulesJson(po.getRulesJson())
                .stepDefaultsJson(po.getStepDefaultsJson())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .tenantId(po.getTenantId())
                .delFlag(po.getDelFlag())
                .build();
    }

    /**
     * 领域模型转 PO
     */
    private TimingSubmitRulePO toPO(TimingSubmitRule rule) {
        TimingSubmitRulePO po = new TimingSubmitRulePO();
        po.setId(rule.getId());
        po.setDefinitionId(rule.getDefinitionId());
        po.setProcVersion(rule.getProcVersion());
        po.setEnabled(rule.getEnabled());
        po.setRulesJson(rule.getRulesJson());
        po.setStepDefaultsJson(rule.getStepDefaultsJson());
        po.setCreateBy(rule.getCreateBy());
        po.setCreateTime(rule.getCreateTime());
        po.setUpdateBy(rule.getUpdateBy());
        po.setUpdateTime(rule.getUpdateTime());
        po.setTenantId(rule.getTenantId());
        po.setDelFlag(rule.getDelFlag());
        return po;
    }
}
