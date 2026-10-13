package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.DataOperation;
import org.flowengine.workflow.domain.repository.DataOperationRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.DataOperationMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.DataOperationPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 数据操作配置仓储适配器实现（DDD Infrastructure 层）
 * 通过 DataOperationMapper 操作 fe_wf_data_operation 表。
 * <p>
 * 20261013-A0-2 架构整改：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转，SQL 过滤条件一字不加不减——
 * {@code AND (del_flag = 0 OR del_flag IS NULL)}、{@code AND is_enabled = TRUE}、
 * {@code ORDER BY sort_order ASC, id ASC} 等全部留在 Mapper 里，
 * 避免同一条过滤口径出现两份实现后各自漂移。
 * <p>
 * 刻意不加 {@code @Primary}：本仓存在 CQRS 多实现并存的历史设计，端口注入靠类型消歧，
 * 不在适配器层替上游做选择。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class DataOperationRepositoryAdapter implements DataOperationRepository {

    private final DataOperationMapper dataOperationMapper;

    @Override
    public DataOperation save(DataOperation dataOperation) {
        DataOperationPO po = convertToPO(dataOperation);
        // 20261013-A0-2 MP 的 ASSIGN_ID 会把生成的主键回填到 po 上，随后转回领域模型带回 id
        dataOperationMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public List<DataOperation> findByDefinitionId(String definitionId) {
        return convertToDomainList(dataOperationMapper.selectByDefinitionId(definitionId));
    }

    @Override
    public List<DataOperation> findByDefinitionIdAndTriggerTiming(String definitionId, String triggerTiming) {
        return convertToDomainList(
                dataOperationMapper.selectByDefinitionIdAndTriggerTiming(definitionId, triggerTiming));
    }

    @Override
    public List<DataOperation> findByProcIdAndTriggerTiming(String procId, String triggerTiming) {
        return convertToDomainList(
                dataOperationMapper.selectByProcIdAndTriggerTiming(procId, triggerTiming));
    }

    @Override
    public List<DataOperation> findByStepId(String stepId) {
        return convertToDomainList(dataOperationMapper.selectByStepId(stepId));
    }

    @Override
    public int deleteByDefinitionId(String definitionId) {
        return dataOperationMapper.deleteByDefinitionId(definitionId);
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private DataOperation convertToDomain(DataOperationPO po) {
        if (po == null) {
            return null;
        }
        return DataOperation.builder()
                .id(po.getId())
                .definitionId(po.getDefinitionId())
                .stepId(po.getStepId())
                .procId(po.getProcId())
                .operationName(po.getOperationName())
                .operationType(po.getOperationType())
                .tableName(po.getTableName())
                .fieldName(po.getFieldName())
                .operationValue(po.getOperationValue())
                .valueType(po.getValueType())
                .triggerTiming(po.getTriggerTiming())
                .conditionExpression(po.getConditionExpression())
                .sqlContent(po.getSqlContent())
                .apiEndpoint(po.getApiEndpoint())
                .apiMethod(po.getApiMethod())
                .apiHeaders(po.getApiHeaders())
                .apiBody(po.getApiBody())
                .isEnabled(po.getIsEnabled())
                .sortOrder(po.getSortOrder())
                .extraConfig(po.getExtraConfig())
                .remark(po.getRemark())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .build();
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private DataOperationPO convertToPO(DataOperation dataOperation) {
        if (dataOperation == null) {
            return null;
        }
        DataOperationPO po = new DataOperationPO();
        po.setId(dataOperation.getId());
        po.setDefinitionId(dataOperation.getDefinitionId());
        po.setStepId(dataOperation.getStepId());
        po.setProcId(dataOperation.getProcId());
        po.setOperationName(dataOperation.getOperationName());
        po.setOperationType(dataOperation.getOperationType());
        po.setTableName(dataOperation.getTableName());
        po.setFieldName(dataOperation.getFieldName());
        po.setOperationValue(dataOperation.getOperationValue());
        po.setValueType(dataOperation.getValueType());
        po.setTriggerTiming(dataOperation.getTriggerTiming());
        po.setConditionExpression(dataOperation.getConditionExpression());
        po.setSqlContent(dataOperation.getSqlContent());
        po.setApiEndpoint(dataOperation.getApiEndpoint());
        po.setApiMethod(dataOperation.getApiMethod());
        po.setApiHeaders(dataOperation.getApiHeaders());
        po.setApiBody(dataOperation.getApiBody());
        po.setIsEnabled(dataOperation.getIsEnabled());
        po.setSortOrder(dataOperation.getSortOrder());
        po.setExtraConfig(dataOperation.getExtraConfig());
        po.setRemark(dataOperation.getRemark());
        po.setCreateBy(dataOperation.getCreateBy());
        po.setCreateTime(dataOperation.getCreateTime());
        po.setUpdateBy(dataOperation.getUpdateBy());
        po.setUpdateTime(dataOperation.getUpdateTime());
        po.setDelFlag(dataOperation.getDelFlag());
        return po;
    }

    private List<DataOperation> convertToDomainList(List<DataOperationPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }
}