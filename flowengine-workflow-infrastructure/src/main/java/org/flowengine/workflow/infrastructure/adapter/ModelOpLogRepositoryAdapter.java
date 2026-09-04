package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.ModelOpLog;
import org.flowengine.workflow.domain.repository.ModelOpLogRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ModelOpLogMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ModelOpLogPO;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 模型操作日志仓储适配器实现
 *
 * 开发时间：2026-09-04
 * 职责：将操作日志领域模型与持久化模型互转，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class ModelOpLogRepositoryAdapter implements ModelOpLogRepository {

    private final ModelOpLogMapper modelOpLogMapper;

    @Override
    public ModelOpLog save(ModelOpLog modelOpLog) {
        ModelOpLogPO po = toPO(modelOpLog);
        modelOpLogMapper.insert(po);
        return toDomain(po);
    }

    @Override
    public List<ModelOpLog> findByModelId(Long modelId) {
        LambdaQueryWrapper<ModelOpLogPO> wrapper = new LambdaQueryWrapper<ModelOpLogPO>()
                .eq(ModelOpLogPO::getModelId, modelId)
                .orderByDesc(ModelOpLogPO::getOperateTime);
        return modelOpLogMapper.selectList(wrapper).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<ModelOpLog> findPage(String keyword, String operation,
                                     LocalDateTime startTime, LocalDateTime endTime,
                                     int offset, int pageSize) {
        return modelOpLogMapper.selectPage(keyword, operation, startTime, endTime, offset, pageSize)
                .stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public long countPage(String keyword, String operation,
                          LocalDateTime startTime, LocalDateTime endTime) {
        return modelOpLogMapper.countPage(keyword, operation, startTime, endTime);
    }

    @Override
    public List<ModelOpLog> findAllForExport(String keyword, String operation,
                                             LocalDateTime startTime, LocalDateTime endTime) {
        return modelOpLogMapper.selectAllForExport(keyword, operation, startTime, endTime)
                .stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public int deleteByModelKey(String modelKey) {
        return modelOpLogMapper.deleteByModelKey(modelKey);
    }

    /**
     * 持久化模型转领域模型
     */
    private ModelOpLog toDomain(ModelOpLogPO po) {
        if (po == null) {
            return null;
        }
        return ModelOpLog.builder()
                .id(po.getId())
                .modelId(po.getModelId())
                .modelKey(po.getModelKey())
                .modelName(po.getModelName())
                .operation(po.getOperation())
                .operatorId(po.getOperatorId())
                .operatorName(po.getOperatorName())
                .operateIp(po.getOperateIp())
                .operateTime(po.getOperateTime())
                .remark(po.getRemark())
                .build();
    }

    /**
     * 领域模型转持久化模型
     */
    private ModelOpLogPO toPO(ModelOpLog modelOpLog) {
        if (modelOpLog == null) {
            return null;
        }
        ModelOpLogPO po = new ModelOpLogPO();
        po.setId(modelOpLog.getId());
        po.setModelId(modelOpLog.getModelId());
        po.setModelKey(modelOpLog.getModelKey());
        po.setModelName(modelOpLog.getModelName());
        po.setOperation(modelOpLog.getOperation());
        po.setOperatorId(modelOpLog.getOperatorId());
        po.setOperatorName(modelOpLog.getOperatorName());
        po.setOperateIp(modelOpLog.getOperateIp());
        po.setOperateTime(modelOpLog.getOperateTime());
        po.setRemark(modelOpLog.getRemark());
        return po;
    }
}
