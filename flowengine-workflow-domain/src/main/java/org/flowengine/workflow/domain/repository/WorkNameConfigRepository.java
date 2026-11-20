package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.WorkNameConfig;

/**
 * 工作名称配置仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_work_name_config 表的读写。
 * <p>
 * <b>为什么新建独立端口而非复用 {@link WorkNameExpressionRepository}：</b>
 * 后者绑定的是 {@code WorkflowWorkNameExpressionMapper}（表 fe_workflow_work_name_expression），
 * 领域模型 {@code WorkNameExpression} 的字段为 expressionText/expressionName/isDefault/createUser，
 * 语义是「多条命名表达式记录」；而本端口绑定 {@code WorkNameConfigMapper}
 * （表 fe_wf_work_name_config），模型 {@code WorkNameConfig} 的字段为
 * autoBeginNumber/autoNumberLength/workNameExpression/maxNumber，语义是「按 proc_id 唯一的
 * 自动编号 + 工作名称表达式 upsert 配置」。两者表、字段、操作（upsert/按 procId 反查）均不一致，
 * 强行合并会破坏既有端口契约，故独立建模。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface WorkNameConfigRepository {

    /**
     * 根据流程定义 ID 查询配置（仅返回一条）
     *
     * @param procId 流程定义 ID
     * @return 配置；无记录返回 null
     */
    WorkNameConfig selectByProcId(String procId);

    /**
     * 保存或更新工作名称表达式配置（PostgreSQL upsert）
     *
     * @return 影响行数（1=新增/更新，0=未变化）
     */
    int upsertWorkNameConfig(String procId, Integer autoBeginNumber, Integer autoNumberLength,
                             String workNameExpression, Integer maxNumber);

    /**
     * 20261121-chenweihua：{N} 自动编号原子取号。
     * <p>
     * 单条 SQL 递增 max_number 并返回新值（不低于 auto_begin_number），
     * 并发发起不重号；必须与发起流程同事务，发起失败回滚时编号一并回滚。
     *
     * @param procId 流程定义 ID（模型主键）
     * @return 本次分配到的新编号；无配置行时返回 null
     */
    Integer nextNumber(String procId);
}
