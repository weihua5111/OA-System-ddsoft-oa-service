package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.WfStepDefinition;
import org.flowengine.workflow.domain.repository.WfStepDefinitionRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.step.StepDefinitionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.step.StepDefinitionPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * {@link WfStepDefinitionRepository} 适配器（AD-002 第十四批）。
 *
 * <p>薄委托 {@code mapper.step.StepDefinitionMapper}（注解 SQL 线）：Wrapper/SQL 全部留在
 * Mapper 原处不动，本适配器只做 21 字段行模型与 PO 的逐字段手写互转。
 * NULL 语义直通（Mapper 返回 null 时原样返回 null），保证应用层
 * 「主源 null/空回落 proc_id」与「verified=null 全文文案」口径不因端口化漂移；
 * 列表直通为 MyBatis 产出的可变 ArrayList，应用层补虚拟步骤的 {@code add} 行为不变。
 */
@Component
@RequiredArgsConstructor
public class WfStepDefinitionRepositoryAdapter implements WfStepDefinitionRepository {

    private final StepDefinitionMapper stepDefinitionMapper;

    @Override
    public List<WfStepDefinition> findByDefinitionId(String definitionId) {
        return toDomainList(stepDefinitionMapper.selectByDefinitionId(definitionId));
    }

    @Override
    public List<WfStepDefinition> findByProcId(String procId) {
        return toDomainList(stepDefinitionMapper.selectByProcId(procId));
    }

    @Override
    public WfStepDefinition findByStepId(String stepId) {
        return toDomain(stepDefinitionMapper.selectByStepId(stepId));
    }

    @Override
    public WfStepDefinition findByDefinitionIdAndStepKey(String definitionId, String stepKey) {
        return toDomain(stepDefinitionMapper.selectByDefinitionIdAndStepKey(definitionId, stepKey));
    }

    @Override
    public WfStepDefinition findById(Long id) {
        return toDomain(stepDefinitionMapper.selectById(id));
    }

    @Override
    public int existsByStepKey(String definitionId, String stepKey, Long excludeId) {
        return stepDefinitionMapper.existsByStepKey(definitionId, stepKey, excludeId);
    }

    @Override
    public int insert(WfStepDefinition stepDefinition) {
        StepDefinitionPO po = toPO(stepDefinition);
        int rows = stepDefinitionMapper.insert(po);
        // ASSIGN_ID 主键回填平移回领域对象，供应用层 rows>0 判定与 id 日志
        stepDefinition.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(WfStepDefinition stepDefinition) {
        return stepDefinitionMapper.updateById(toPO(stepDefinition));
    }

    @Override
    public int deleteById(Long id) {
        return stepDefinitionMapper.deleteById(id);
    }

    @Override
    public int updateSortOrder(Long id, Integer sortOrder, Integer stepOrder, String updateBy) {
        return stepDefinitionMapper.updateSortOrder(id, sortOrder, stepOrder, updateBy);
    }

    private List<WfStepDefinition> toDomainList(List<StepDefinitionPO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    /**
     * PO 转领域行模型：21 个服务触碰字段逐一平移（含 stepOrder/dueDate/timeoutAction/status
     * 等 exist=false 列的值——它们在注解 SQL 结果集自动映射下的取值口径不变）。
     */
    private WfStepDefinition toDomain(StepDefinitionPO po) {
        if (po == null) {
            return null;
        }
        WfStepDefinition model = new WfStepDefinition();
        model.setId(po.getId());
        model.setStepId(po.getStepId());
        model.setDefinitionId(po.getDefinitionId());
        model.setProcId(po.getProcId());
        model.setStepName(po.getStepName());
        model.setStepKey(po.getStepKey());
        model.setStepType(po.getStepType());
        model.setStepOrder(po.getStepOrder());
        model.setAssigneeType(po.getAssigneeType());
        model.setAssigneeValue(po.getAssigneeValue());
        model.setFormId(po.getFormId());
        model.setDueDate(po.getDueDate());
        model.setTimeoutAction(po.getTimeoutAction());
        model.setAllowBack(po.getAllowBack());
        model.setAllowTransfer(po.getAllowTransfer());
        model.setStatus(po.getStatus());
        model.setDelFlag(po.getDelFlag());
        model.setCreateBy(po.getCreateBy());
        model.setCreateTime(po.getCreateTime());
        model.setUpdateBy(po.getUpdateBy());
        model.setUpdateTime(po.getUpdateTime());
        return model;
    }

    /**
     * 领域行模型转 PO：仅落 21 个服务触碰字段，其余 17 字段保持 null——与迁移前
     * 服务直接 new PO 逐字段赋值的实例状态逐字一致（NOT_NULL 策略下列集不变）。
     */
    private StepDefinitionPO toPO(WfStepDefinition model) {
        StepDefinitionPO po = new StepDefinitionPO();
        po.setId(model.getId());
        po.setStepId(model.getStepId());
        po.setDefinitionId(model.getDefinitionId());
        po.setProcId(model.getProcId());
        po.setStepName(model.getStepName());
        po.setStepKey(model.getStepKey());
        po.setStepType(model.getStepType());
        po.setStepOrder(model.getStepOrder());
        po.setAssigneeType(model.getAssigneeType());
        po.setAssigneeValue(model.getAssigneeValue());
        po.setFormId(model.getFormId());
        po.setDueDate(model.getDueDate());
        po.setTimeoutAction(model.getTimeoutAction());
        po.setAllowBack(model.getAllowBack());
        po.setAllowTransfer(model.getAllowTransfer());
        po.setStatus(model.getStatus());
        po.setDelFlag(model.getDelFlag());
        po.setCreateBy(model.getCreateBy());
        po.setCreateTime(model.getCreateTime());
        po.setUpdateBy(model.getUpdateBy());
        po.setUpdateTime(model.getUpdateTime());
        return po;
    }
}
