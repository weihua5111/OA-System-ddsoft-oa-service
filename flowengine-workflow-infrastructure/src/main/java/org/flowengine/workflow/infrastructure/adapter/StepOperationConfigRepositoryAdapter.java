package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.step.StepOperationConfig;
import org.flowengine.workflow.domain.repository.StepOperationConfigRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepOperationConfigMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.step.StepOperationConfigPO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 步骤操作配置仓储适配器（AD-002 第十二批）。
 * <p>
 * 七条自定义注解 SQL 原样转交 {@link StepOperationConfigMapper}；
 * 领域模型与 PO 字段集差分=0（18 属性逐一平移，含 updateTime/remark），
 * batchInsert 由领域模型转回 PO 后整批透传，不追加任何默认值加工。
 */
@Component
@RequiredArgsConstructor
public class StepOperationConfigRepositoryAdapter implements StepOperationConfigRepository {

    private final StepOperationConfigMapper stepOperationConfigMapper;

    @Override
    public List<StepOperationConfig> findByDefinitionIdAndStepId(String definitionId, String stepId) {
        return toDomainList(stepOperationConfigMapper.selectByDefinitionIdAndStepId(definitionId, stepId));
    }

    @Override
    public List<StepOperationConfig> findByDefinitionId(String definitionId) {
        return toDomainList(stepOperationConfigMapper.selectByDefinitionId(definitionId));
    }

    @Override
    public List<StepOperationConfig> findByDefinitionIds(List<String> definitionIds) {
        return toDomainList(stepOperationConfigMapper.selectByDefinitionIds(definitionIds));
    }

    @Override
    public List<StepOperationConfig> findByStepId(String stepId) {
        return toDomainList(stepOperationConfigMapper.selectByStepId(stepId));
    }

    @Override
    public List<StepOperationConfig> findEnabledByStepId(String stepId) {
        return toDomainList(stepOperationConfigMapper.selectEnabledByStepId(stepId));
    }

    @Override
    public int deleteByDefinitionIdAndStepId(String definitionId, String stepId) {
        return stepOperationConfigMapper.deleteByDefinitionIdAndStepId(definitionId, stepId);
    }

    @Override
    public int batchInsert(List<StepOperationConfig> configs) {
        List<StepOperationConfigPO> poList = new ArrayList<>();
        if (configs != null) {
            for (StepOperationConfig config : configs) {
                poList.add(toPO(config));
            }
        }
        return stepOperationConfigMapper.batchInsert(poList);
    }

    private List<StepOperationConfig> toDomainList(List<StepOperationConfigPO> poList) {
        if (poList == null) {
            return new ArrayList<>();
        }
        List<StepOperationConfig> result = new ArrayList<>(poList.size());
        for (StepOperationConfigPO po : poList) {
            result.add(toDomain(po));
        }
        return result;
    }

    /** PO→领域模型：18 属性全量平移。 */
    private StepOperationConfig toDomain(StepOperationConfigPO po) {
        if (po == null) {
            return null;
        }
        StepOperationConfig config = new StepOperationConfig();
        config.setConfigId(po.getConfigId());
        config.setStepId(po.getStepId());
        config.setDefinitionId(po.getDefinitionId());
        config.setProcId(po.getProcId());
        config.setOperationType(po.getOperationType());
        config.setOperationCode(po.getOperationCode());
        config.setOperationName(po.getOperationName());
        config.setIsEnabled(po.getIsEnabled());
        config.setPermissionType(po.getPermissionType());
        config.setPermissionValue(po.getPermissionValue());
        config.setConfigParams(po.getConfigParams());
        config.setSortOrder(po.getSortOrder());
        config.setCreateBy(po.getCreateBy());
        config.setCreateTime(po.getCreateTime());
        config.setUpdateBy(po.getUpdateBy());
        config.setUpdateTime(po.getUpdateTime());
        config.setDelFlag(po.getDelFlag());
        config.setRemark(po.getRemark());
        return config;
    }

    /** 领域模型→PO：18 属性全量平移（null 原样保留，交 MyBatis 处理）。 */
    private StepOperationConfigPO toPO(StepOperationConfig config) {
        if (config == null) {
            return null;
        }
        StepOperationConfigPO po = new StepOperationConfigPO();
        po.setConfigId(config.getConfigId());
        po.setStepId(config.getStepId());
        po.setDefinitionId(config.getDefinitionId());
        po.setProcId(config.getProcId());
        po.setOperationType(config.getOperationType());
        po.setOperationCode(config.getOperationCode());
        po.setOperationName(config.getOperationName());
        po.setIsEnabled(config.getIsEnabled());
        po.setPermissionType(config.getPermissionType());
        po.setPermissionValue(config.getPermissionValue());
        po.setConfigParams(config.getConfigParams());
        po.setSortOrder(config.getSortOrder());
        po.setCreateBy(config.getCreateBy());
        po.setCreateTime(config.getCreateTime());
        po.setUpdateBy(config.getUpdateBy());
        po.setUpdateTime(config.getUpdateTime());
        po.setDelFlag(config.getDelFlag());
        po.setRemark(config.getRemark());
        return po;
    }
}
