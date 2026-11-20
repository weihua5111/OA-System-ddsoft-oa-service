package org.flowengine.workflow.infrastructure.workflow.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.WorkNameConfig;
import org.flowengine.workflow.domain.repository.WorkNameConfigRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkNameConfigMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkNameConfigPO;
import org.springframework.stereotype.Component;

/**
 * 工作名称配置仓储适配器（DDD Infrastructure 层）
 * <p>
 * 负责 WorkNameConfigPO 与领域模型 WorkNameConfig 的逐字段互转，
 * 通过 WorkNameConfigMapper 操作 fe_wf_work_name_config 表。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class WorkNameConfigRepositoryAdapter implements WorkNameConfigRepository {

    private final WorkNameConfigMapper workNameConfigMapper;

    @Override
    public WorkNameConfig selectByProcId(String procId) {
        return toDomain(workNameConfigMapper.selectByProcId(procId));
    }

    @Override
    public int upsertWorkNameConfig(String procId, Integer autoBeginNumber, Integer autoNumberLength,
                                    String workNameExpression, Integer maxNumber) {
        return workNameConfigMapper.upsertWorkNameConfig(
                procId, autoBeginNumber, autoNumberLength, workNameExpression, maxNumber);
    }

    /**
     * 20261121-chenweihua：{N} 原子取号，等价转发 Mapper 的 UPDATE ... RETURNING。
     */
    @Override
    public Integer nextNumber(String procId) {
        return workNameConfigMapper.nextNumber(procId);
    }

    private static WorkNameConfig toDomain(WorkNameConfigPO po) {
        if (po == null) {
            return null;
        }
        WorkNameConfig config = new WorkNameConfig();
        config.setId(po.getId());
        config.setProcId(po.getProcId());
        config.setAutoBeginNumber(po.getAutoBeginNumber());
        config.setAutoNumberLength(po.getAutoNumberLength());
        config.setWorkNameExpression(po.getWorkNameExpression());
        config.setMaxNumber(po.getMaxNumber());
        config.setCreateTime(po.getCreateTime());
        config.setUpdateTime(po.getUpdateTime());
        return config;
    }
}
