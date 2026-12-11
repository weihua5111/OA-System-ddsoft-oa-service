package org.flowengine.workflow.infrastructure.workflow.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.workflow.WorkflowBadge;
import org.flowengine.workflow.domain.repository.WorkflowBadgeRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowBadgeMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowBadgePO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 角标仓储适配器（DDD Infrastructure 层）
 * <p>
 * 负责 WorkflowBadgePO 与领域模型 WorkflowBadge 的逐字段互转，
 * 通过 WorkflowBadgeMapper 操作 fe_workflow_badge 表。
 *
 */
@Component
@RequiredArgsConstructor
public class WorkflowBadgeRepositoryAdapter implements WorkflowBadgeRepository {

    private final WorkflowBadgeMapper badgeMapper;

    @Override
    public WorkflowBadge selectByProcId(String procId) {
        return toDomain(badgeMapper.selectByProcId(procId));
    }

    @Override
    public List<WorkflowBadge> selectByProcIds(List<String> procIds) {
        return badgeMapper.selectByProcIds(procIds).stream()
                .map(WorkflowBadgeRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<WorkflowBadge> selectByUserId(Long userId) {
        return badgeMapper.selectByUserId(userId).stream()
                .map(WorkflowBadgeRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public Long selectTotalCountByUserId(Long userId) {
        return badgeMapper.selectTotalCountByUserId(userId);
    }

    @Override
    public int updateBadge(String procId, Long userId, Integer todoCount,
                           Integer doneCount, Integer ccCount, Integer totalCount) {
        return badgeMapper.updateBadge(procId, userId, todoCount, doneCount, ccCount, totalCount);
    }

    @Override
    public int insert(WorkflowBadge badge) {
        return badgeMapper.insert(toPO(badge));
    }

    private static WorkflowBadge toDomain(WorkflowBadgePO po) {
        if (po == null) {
            return null;
        }
        WorkflowBadge badge = new WorkflowBadge();
        badge.setId(po.getId());
        badge.setProcId(po.getProcId());
        badge.setUserId(po.getUserId());
        badge.setTodoCount(po.getTodoCount());
        badge.setDoneCount(po.getDoneCount());
        badge.setCcCount(po.getCcCount());
        badge.setTotalCount(po.getTotalCount());
        badge.setUpdateTime(po.getUpdateTime());
        return badge;
    }

    private static WorkflowBadgePO toPO(WorkflowBadge badge) {
        if (badge == null) {
            return null;
        }
        WorkflowBadgePO po = new WorkflowBadgePO();
        po.setId(badge.getId());
        po.setProcId(badge.getProcId());
        po.setUserId(badge.getUserId());
        po.setTodoCount(badge.getTodoCount());
        po.setDoneCount(badge.getDoneCount());
        po.setCcCount(badge.getCcCount());
        po.setTotalCount(badge.getTotalCount());
        po.setUpdateTime(badge.getUpdateTime());
        return po;
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} 自定义 SQL 原样转交，影响行数不做加工。 */
    @Override
    public int deleteByProcId(String procId) {
        return badgeMapper.deleteByProcId(procId);
    }
}
