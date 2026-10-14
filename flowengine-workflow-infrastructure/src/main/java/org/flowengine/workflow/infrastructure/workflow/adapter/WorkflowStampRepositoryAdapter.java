package org.flowengine.workflow.infrastructure.workflow.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.workflow.WorkflowStamp;
import org.flowengine.workflow.domain.repository.WorkflowStampRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowStampMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowStampPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 印章仓储适配器（DDD Infrastructure 层）
 * <p>
 * 负责 WorkflowStampPO 与领域模型 WorkflowStamp 的逐字段互转，
 * 通过 WorkflowStampMapper 操作 fe_workflow_stamp 表。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class WorkflowStampRepositoryAdapter implements WorkflowStampRepository {

    private final WorkflowStampMapper stampMapper;

    @Override
    public List<WorkflowStamp> selectByUserId(Long userId) {
        return stampMapper.selectByUserId(userId).stream()
                .map(WorkflowStampRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public WorkflowStamp selectById(Long id) {
        return toDomain(stampMapper.selectById(id));
    }

    @Override
    public WorkflowStamp selectDefaultByUserId(Long userId) {
        return toDomain(stampMapper.selectDefaultByUserId(userId));
    }

    @Override
    public void clearDefaultByUserId(Long userId) {
        stampMapper.clearDefaultByUserId(userId);
    }

    @Override
    public int setDefault(Long id) {
        return stampMapper.setDefault(id);
    }

    @Override
    public int insert(WorkflowStamp stamp) {
        return stampMapper.insert(toPO(stamp));
    }

    /**
     * 20261014-A0-2 第 6 批：新增印章并返回带回填主键的实例。
     * MP ASSIGN_ID 会把生成的主键回填到 PO 上，转回领域模型带给调用方。
     */
    @Override
    public WorkflowStamp insertAndReturn(WorkflowStamp stamp) {
        WorkflowStampPO po = toPO(stamp);
        stampMapper.insert(po);
        return toDomain(po);
    }

    @Override
    public int updateById(WorkflowStamp stamp) {
        return stampMapper.updateById(toPO(stamp));
    }

    private static WorkflowStamp toDomain(WorkflowStampPO po) {
        if (po == null) {
            return null;
        }
        WorkflowStamp stamp = new WorkflowStamp();
        stamp.setId(po.getId());
        stamp.setUserId(po.getUserId());
        stamp.setStampName(po.getStampName());
        stamp.setStampPath(po.getStampPath());
        stamp.setStampType(po.getStampType());
        stamp.setIsDefault(po.getIsDefault());
        stamp.setWidth(po.getWidth());
        stamp.setHeight(po.getHeight());
        stamp.setCreateTime(po.getCreateTime());
        stamp.setUpdateTime(po.getUpdateTime());
        stamp.setDelFlag(po.getDelFlag());
        return stamp;
    }

    private static WorkflowStampPO toPO(WorkflowStamp stamp) {
        if (stamp == null) {
            return null;
        }
        WorkflowStampPO po = new WorkflowStampPO();
        po.setId(stamp.getId());
        po.setUserId(stamp.getUserId());
        po.setStampName(stamp.getStampName());
        po.setStampPath(stamp.getStampPath());
        po.setStampType(stamp.getStampType());
        po.setIsDefault(stamp.getIsDefault());
        po.setWidth(stamp.getWidth());
        po.setHeight(stamp.getHeight());
        po.setCreateTime(stamp.getCreateTime());
        po.setUpdateTime(stamp.getUpdateTime());
        po.setDelFlag(stamp.getDelFlag());
        return po;
    }
}
