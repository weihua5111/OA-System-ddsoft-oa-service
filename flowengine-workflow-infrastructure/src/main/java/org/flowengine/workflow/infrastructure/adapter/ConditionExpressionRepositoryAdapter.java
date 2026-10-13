package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.ConditionExpression;
import org.flowengine.workflow.domain.repository.ConditionExpressionRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ConditionExpressionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ConditionExpressionPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 条件表达式仓储适配器实现（DDD Infrastructure 层）
 * 通过 ConditionExpressionMapper 操作 fe_wf_condition_expr 表。
 * <p>
 * 20261013-A0-2 架构整改：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转，SQL 过滤条件一字不加不减——
 * {@code AND (del_flag = 0 OR del_flag IS NULL)}、{@code ORDER BY priority ASC, flow_sequence ASC}
 * 等全部留在 Mapper 里，避免同一条过滤口径出现两份实现后各自漂移。
 * <p>
 * 刻意不加 {@code @Primary}：本仓存在 CQRS 多实现并存的历史设计，端口注入靠类型消歧，
 * 不在适配器层替上游做选择。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class ConditionExpressionRepositoryAdapter implements ConditionExpressionRepository {

    private final ConditionExpressionMapper conditionExpressionMapper;

    @Override
    public ConditionExpression save(ConditionExpression conditionExpression) {
        ConditionExpressionPO po = convertToPO(conditionExpression);
        // 20261013-A0-2 MP 的 ASSIGN_ID 会把生成的主键回填到 po 上，随后转回领域模型带回 id
        conditionExpressionMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public Optional<ConditionExpression> findById(Long id) {
        return Optional.ofNullable(convertToDomain(conditionExpressionMapper.selectById(id)));
    }

    @Override
    public List<ConditionExpression> findByDefinitionId(String definitionId) {
        return convertToDomainList(conditionExpressionMapper.selectByDefinitionId(definitionId));
    }

    @Override
    public List<ConditionExpression> findByStepId(String stepId) {
        return convertToDomainList(conditionExpressionMapper.selectByStepId(stepId));
    }

    @Override
    public List<ConditionExpression> findBySourceStepId(String sourceStepId) {
        return convertToDomainList(conditionExpressionMapper.selectBySourceStepId(sourceStepId));
    }

    @Override
    public int deleteByDefinitionId(String definitionId) {
        return conditionExpressionMapper.deleteByDefinitionId(definitionId);
    }

    @Override
    public int deleteByStepId(String stepId) {
        return conditionExpressionMapper.deleteByStepId(stepId);
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private ConditionExpression convertToDomain(ConditionExpressionPO po) {
        if (po == null) {
            return null;
        }
        return ConditionExpression.builder()
                .id(po.getId())
                .definitionId(po.getDefinitionId())
                .stepId(po.getStepId())
                .sourceStepId(po.getSourceStepId())
                .targetStepId(po.getTargetStepId())
                .flowSequence(po.getFlowSequence())
                .expressionType(po.getExpressionType())
                .expressionContent(po.getExpressionContent())
                .expressionDesc(po.getExpressionDesc())
                .priority(po.getPriority())
                .isDefault(po.getIsDefault())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .remark(po.getRemark())
                .build();
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private ConditionExpressionPO convertToPO(ConditionExpression conditionExpression) {
        if (conditionExpression == null) {
            return null;
        }
        ConditionExpressionPO po = new ConditionExpressionPO();
        po.setId(conditionExpression.getId());
        po.setDefinitionId(conditionExpression.getDefinitionId());
        po.setStepId(conditionExpression.getStepId());
        po.setSourceStepId(conditionExpression.getSourceStepId());
        po.setTargetStepId(conditionExpression.getTargetStepId());
        po.setFlowSequence(conditionExpression.getFlowSequence());
        po.setExpressionType(conditionExpression.getExpressionType());
        po.setExpressionContent(conditionExpression.getExpressionContent());
        po.setExpressionDesc(conditionExpression.getExpressionDesc());
        po.setPriority(conditionExpression.getPriority());
        po.setIsDefault(conditionExpression.getIsDefault());
        po.setCreateBy(conditionExpression.getCreateBy());
        po.setCreateTime(conditionExpression.getCreateTime());
        po.setUpdateBy(conditionExpression.getUpdateBy());
        po.setUpdateTime(conditionExpression.getUpdateTime());
        po.setDelFlag(conditionExpression.getDelFlag());
        po.setRemark(conditionExpression.getRemark());
        return po;
    }

    private List<ConditionExpression> convertToDomainList(List<ConditionExpressionPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }
}