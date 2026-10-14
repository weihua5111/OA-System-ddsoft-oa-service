package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.WorkNameExpression;

/**
 * 工作名称表达式仓储接口（DDD 端口，走 WorkflowExpressionMapper）
 * <p>
 * 封装 fe_workflow_work_name_expression 表的读写操作，应用层通过此接口访问表达式配置，
 * 不直接依赖 Mapper/PO。
 * <p>
 * 与 {@link WorkNameExpressionRepository} 的差异说明：两者落同一张表，但绑定的是两个不同的
 * Mapper 接口（本端口走 {@code WorkflowExpressionMapper}，后者走 {@code WorkflowWorkNameExpressionMapper}），
 * 且方法形状不同——本端口需要「insert 回填主键 id + 事务内按 id 反查」，后者只暴露按条件插入返回行数。
 * 因不得改动 Mapper 接口，故本端口独立建，避免混用两个 Mapper 的 SQL。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface WorkflowExpressionRepository {

    /**
     * 根据流程定义ID查询单条表达式（默认表达式优先）。
     * <p>
     * 等价替换原 {@code WorkflowExpressionMapper.selectByProcId} 自定义 SQL 原样转发。
     *
     * @param procId 流程定义ID
     * @return 表达式配置，不存在时返回 null
     */
    WorkNameExpression findByProcId(String procId);

    /**
     * 清除指定流程定义的默认表达式标志。
     * <p>
     * 等价替换原 {@code WorkflowExpressionMapper.clearDefaultByProcId} 自定义 SQL 原样转发。
     *
     * @param procId 流程定义ID
     */
    void clearDefaultByProcId(String procId);

    /**
     * 插入表达式配置（MyBatis-Plus BaseMapper.insert 语义，id 由 ASSIGN_ID 回填）。
     *
     * @param expression 待保存的表达式（id 允许为 null，由存储端生成）
     * @return 受影响行数
     */
    int insert(WorkNameExpression expression);

    /**
     * 根据主键查询表达式配置。
     * <p>
     * 等价替换原 {@code WorkflowExpressionMapper.selectById}。
     *
     * @param id 主键
     * @return 表达式配置，不存在时返回 null
     */
    WorkNameExpression findById(Long id);
}
