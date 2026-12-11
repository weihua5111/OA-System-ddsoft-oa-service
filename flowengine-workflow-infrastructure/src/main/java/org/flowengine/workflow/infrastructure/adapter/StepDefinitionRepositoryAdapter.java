package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.StepDefinition;
import org.flowengine.workflow.domain.repository.StepDefinitionRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepDefinitionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepDefinitionPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 步骤定义仓储适配器
 * 通过 StepDefinitionMapper 操作 fe_wf_step_definition 表
 *
 * @update 2026-09-05 扩展方法以支持步骤配置模块
 */
@Component
@RequiredArgsConstructor
public class StepDefinitionRepositoryAdapter implements StepDefinitionRepository {

    private final StepDefinitionMapper stepDefinitionMapper;

    /**
     * 第八批：物理删除 SQL（deletePhysicallyByDefinitionId）绑定在 mapper.step 包的同名
     * StepDefinitionMapper 上（两接口同落 StepDefinitionPO/fe_wf_step_definition，
     * 属重复登记存量，不在本批合并）；本适配器按 SysUserRepositoryAdapter 转发
     * SysRoleMapper 的先例追加第二数据源，仅承载该物理删除动作。
     */
    private final org.flowengine.workflow.infrastructure.workflow.mapper.step.StepDefinitionMapper stepStepDefinitionMapper;

    @Override
    public List<StepDefinition> findByModelKey(String modelKey) {
        if (modelKey == null || modelKey.isBlank()) {
            return List.of();
        }
        List<StepDefinitionPO> list = stepDefinitionMapper.selectByModelKey(modelKey);
        if (list == null) {
            return List.of();
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public Optional<StepDefinition> findByStepId(String stepId) {
        if (stepId == null || stepId.isBlank()) {
            return Optional.empty();
        }
        StepDefinitionPO po = stepDefinitionMapper.selectByStepId(stepId);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public List<StepDefinition> findByDefinitionId(String definitionId) {
        if (definitionId == null || definitionId.isBlank()) {
            return List.of();
        }
        List<StepDefinitionPO> list = stepDefinitionMapper.selectByDefinitionId(definitionId);
        if (list == null) {
            return List.of();
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<StepDefinition> findByDefinitionKey(String definitionKey) {
        if (definitionKey == null || definitionKey.isBlank()) {
            return List.of();
        }
        List<StepDefinitionPO> list = stepDefinitionMapper.selectByDefinitionKey(definitionKey);
        if (list == null) {
            return List.of();
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public StepDefinition save(StepDefinition stepDefinition) {
        if (stepDefinition == null) {
            return null;
        }
        StepDefinitionPO po = toPO(stepDefinition);
        stepDefinitionMapper.insert(po);
        return toDomain(po);
    }

    @Override
    public StepDefinition update(StepDefinition stepDefinition) {
        if (stepDefinition == null) {
            return null;
        }
        StepDefinitionPO po = toPO(stepDefinition);
        stepDefinitionMapper.updateById(po);
        return toDomain(po);
    }

    @Override
    public void delete(String stepId) {
        if (stepId == null || stepId.isBlank()) {
            return;
        }
        LambdaQueryWrapper<StepDefinitionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StepDefinitionPO::getStepId, stepId);
        stepDefinitionMapper.delete(wrapper);
    }

    @Override
    public void deleteByDefinitionId(String definitionId) {
        if (definitionId == null || definitionId.isBlank()) {
            return;
        }
        LambdaQueryWrapper<StepDefinitionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StepDefinitionPO::getDefinitionId, definitionId);
        stepDefinitionMapper.delete(wrapper);
    }

    /**
     * PO 转领域模型
     */
    private StepDefinition toDomain(StepDefinitionPO po) {
        if (po == null) {
            return null;
        }
        return StepDefinition.builder()
                .id(po.getId())
                .stepId(po.getStepId())
                .definitionId(po.getDefinitionId())
                .stepKey(po.getStepKey())
                .stepName(po.getStepName())
                .stepType(po.getStepType())
                .assigneeType(po.getAssigneeType())
                .assigneeExpression(po.getAssigneeExpression())
                .candidateUsers(po.getCandidateUsers())
                .candidateGroups(po.getCandidateGroups())
                .formKey(po.getFormKey())
                .formType(po.getFormType())
                .priority(po.getPriority())
                .timeout(po.getTimeout())
                .notification(po.getNotification())
                .allowBack(po.getAllowBack())
                .allowReject(po.getAllowReject())
                .allowDelegate(po.getAllowDelegate())
                .allowTransfer(po.getAllowTransfer())
                .allowCallback(po.getAllowCallback())
                .autoComplete(po.getAutoComplete())
                .skipExpression(po.getSkipExpression())
                .nextSteps(po.getNextSteps())
                .script(po.getScript())
                .extension(po.getExtension())
                .tenantId(po.getTenantId())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .build();
    }

    /**
     * 领域模型转PO
     */
    private StepDefinitionPO toPO(StepDefinition domain) {
        if (domain == null) {
            return null;
        }
        StepDefinitionPO po = new StepDefinitionPO();
        po.setId(domain.getId());
        po.setStepId(domain.getStepId());
        po.setDefinitionId(domain.getDefinitionId());
        po.setStepKey(domain.getStepKey());
        po.setStepName(domain.getStepName());
        po.setStepType(domain.getStepType());
        po.setAssigneeType(domain.getAssigneeType());
        po.setAssigneeExpression(domain.getAssigneeExpression());
        po.setCandidateUsers(domain.getCandidateUsers());
        po.setCandidateGroups(domain.getCandidateGroups());
        po.setFormKey(domain.getFormKey());
        po.setFormType(domain.getFormType());
        po.setPriority(domain.getPriority());
        po.setTimeout(domain.getTimeout());
        po.setNotification(domain.getNotification());
        po.setAllowBack(domain.getAllowBack());
        po.setAllowReject(domain.getAllowReject());
        po.setAllowDelegate(domain.getAllowDelegate());
        po.setAllowTransfer(domain.getAllowTransfer());
        po.setAllowCallback(domain.getAllowCallback());
        po.setAutoComplete(domain.getAutoComplete());
        po.setSkipExpression(domain.getSkipExpression());
        po.setNextSteps(domain.getNextSteps());
        po.setScript(domain.getScript());
        po.setExtension(domain.getExtension());
        po.setTenantId(domain.getTenantId());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} 物理删除自定义 SQL 原样转交（与 Wrapper 逻辑删除 deleteByDefinitionId 刻意不同）。 */
    @Override
    public int deletePhysicallyByDefinitionId(String definitionId) {
        return stepStepDefinitionMapper.deletePhysicallyByDefinitionId(definitionId);
    }
}
