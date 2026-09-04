package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.WorkNameExpression;
import org.flowengine.workflow.domain.repository.WorkNameExpressionRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowWorkNameExpressionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowWorkNameExpressionPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 工作名称表达式仓储适配器（DDD Infrastructure 层）
 * <p>
 * 将 WorkflowWorkNameExpressionPO 转换为领域模型 WorkNameExpression，
 * 通过 WorkflowWorkNameExpressionMapper 操作 fe_workflow_work_name_expression 表。
 *
 * @author Devin
 * @date 2026-09-04
 */
@Component
@RequiredArgsConstructor
public class WorkNameExpressionRepositoryAdapter implements WorkNameExpressionRepository {

    private final WorkflowWorkNameExpressionMapper workNameExpressionMapper;

    @Override
    public List<WorkNameExpression> findByProcId(String procId) {
        return workNameExpressionMapper.selectByProcId(procId).stream()
                .map(WorkNameExpressionRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public int insertExpression(String procId, String expressionText,
                                String expressionName, Boolean isDefault, Long createUser) {
        return workNameExpressionMapper.insertExpression(
                procId, expressionText, expressionName, isDefault, createUser);
    }

    @Override
    public int updateExpression(Long id, String expressionText,
                                String expressionName, Boolean isDefault) {
        return workNameExpressionMapper.updateExpression(
                id, expressionText, expressionName, isDefault);
    }

    @Override
    public int deleteById(Long id) {
        return workNameExpressionMapper.deleteById(id);
    }

    @Override
    public int clearDefaultByProcId(String procId) {
        return workNameExpressionMapper.clearDefaultByProcId(procId);
    }

    /**
     * 持久化对象转领域模型
     */
    private static WorkNameExpression toDomain(WorkflowWorkNameExpressionPO po) {
        return WorkNameExpression.builder()
                .id(po.getId())
                .procId(po.getProcId())
                .expressionText(po.getExpressionText())
                .expressionName(po.getExpressionName())
                .isDefault(po.getIsDefault())
                .createUser(po.getCreateUser())
                .createTime(po.getCreateTime())
                .updateTime(po.getUpdateTime())
                .build();
    }
}
