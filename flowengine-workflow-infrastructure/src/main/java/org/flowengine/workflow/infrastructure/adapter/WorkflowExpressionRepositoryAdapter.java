package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.WorkNameExpression;
import org.flowengine.workflow.domain.repository.WorkflowExpressionRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowExpressionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowWorkNameExpressionPO;
import org.springframework.stereotype.Component;

/**
 * 工作名称表达式仓储适配器（DDD Infrastructure 层，走 WorkflowExpressionMapper）
 * <p>
 * 将 WorkflowWorkNameExpressionPO 转换为领域模型 WorkNameExpression，
 * 通过 WorkflowExpressionMapper 操作 fe_workflow_work_name_expression 表。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class WorkflowExpressionRepositoryAdapter implements WorkflowExpressionRepository {

    private final WorkflowExpressionMapper workflowExpressionMapper;

    @Override
    public WorkNameExpression findByProcId(String procId) {
        return toDomain(workflowExpressionMapper.selectByProcId(procId));
    }

    @Override
    public void clearDefaultByProcId(String procId) {
        workflowExpressionMapper.clearDefaultByProcId(procId);
    }

    @Override
    public int insert(WorkNameExpression expression) {
        WorkflowWorkNameExpressionPO po = toPO(expression);
        int rows = workflowExpressionMapper.insert(po);
        expression.setId(po.getId());
        return rows;
    }

    @Override
    public WorkNameExpression findById(Long id) {
        return toDomain(workflowExpressionMapper.selectById(id));
    }

    /**
     * 持久化对象转领域模型（逐字段，禁反射/BeanUtils）。
     */
    private static WorkNameExpression toDomain(WorkflowWorkNameExpressionPO po) {
        if (po == null) {
            return null;
        }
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

    /**
     * 领域模型转持久化对象（逐字段，禁反射/BeanUtils）。
     */
    private static WorkflowWorkNameExpressionPO toPO(WorkNameExpression expression) {
        if (expression == null) {
            return null;
        }
        WorkflowWorkNameExpressionPO po = new WorkflowWorkNameExpressionPO();
        po.setId(expression.getId());
        po.setProcId(expression.getProcId());
        po.setExpressionText(expression.getExpressionText());
        po.setExpressionName(expression.getExpressionName());
        po.setIsDefault(expression.getIsDefault());
        po.setCreateUser(expression.getCreateUser());
        po.setCreateTime(expression.getCreateTime());
        po.setUpdateTime(expression.getUpdateTime());
        return po;
    }
}
