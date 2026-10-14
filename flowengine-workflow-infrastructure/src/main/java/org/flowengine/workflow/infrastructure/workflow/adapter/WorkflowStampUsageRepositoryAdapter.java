package org.flowengine.workflow.infrastructure.workflow.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.workflow.WorkflowStampUsage;
import org.flowengine.workflow.domain.repository.WorkflowStampUsageRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowStampUsageMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowStampUsagePO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 印章使用记录仓储适配器（DDD Infrastructure 层）
 * <p>
 * 通过 {@link WorkflowStampUsageMapper} 操作 fe_workflow_stamp_usage 表，
 * 只做 PO 与领域模型逐字段互转（手写，禁反射/BeanUtils），SQL 过滤条件一字不加不减。
 * 本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class WorkflowStampUsageRepositoryAdapter implements WorkflowStampUsageRepository {

    private final WorkflowStampUsageMapper usageMapper;

    @Override
    public List<WorkflowStampUsage> selectByInstId(String instId) {
        return toDomainList(usageMapper.selectByInstId(instId));
    }

    @Override
    public List<WorkflowStampUsage> selectByInstIdAndStepId(String instId, String stepId) {
        return toDomainList(usageMapper.selectByInstIdAndStepId(instId, stepId));
    }

    @Override
    public WorkflowStampUsage insert(WorkflowStampUsage usage) {
        WorkflowStampUsagePO po = toPO(usage);
        usageMapper.insert(po);
        // MP ASSIGN_ID 会把生成的主键回填到 po 上，转回领域模型带回 id
        return toDomain(po);
    }

    @Override
    public int updateById(WorkflowStampUsage usage) {
        return usageMapper.updateById(toPO(usage));
    }

    private List<WorkflowStampUsage> toDomainList(List<WorkflowStampUsagePO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(WorkflowStampUsageRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    private static WorkflowStampUsage toDomain(WorkflowStampUsagePO po) {
        if (po == null) {
            return null;
        }
        WorkflowStampUsage usage = new WorkflowStampUsage();
        usage.setId(po.getId());
        usage.setStampId(po.getStampId());
        usage.setInstId(po.getInstId());
        usage.setStepId(po.getStepId());
        usage.setStampX(po.getStampX());
        usage.setStampY(po.getStampY());
        usage.setStampPage(po.getStampPage());
        usage.setUserId(po.getUserId());
        usage.setCreateTime(po.getCreateTime());
        usage.setDelFlag(po.getDelFlag());
        return usage;
    }

    private static WorkflowStampUsagePO toPO(WorkflowStampUsage usage) {
        if (usage == null) {
            return null;
        }
        WorkflowStampUsagePO po = new WorkflowStampUsagePO();
        po.setId(usage.getId());
        po.setStampId(usage.getStampId());
        po.setInstId(usage.getInstId());
        po.setStepId(usage.getStepId());
        po.setStampX(usage.getStampX());
        po.setStampY(usage.getStampY());
        po.setStampPage(usage.getStampPage());
        po.setUserId(usage.getUserId());
        po.setCreateTime(usage.getCreateTime());
        po.setDelFlag(usage.getDelFlag());
        return po;
    }
}
