package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.WorkflowStepDefinition;

import java.util.List;

/**
 * 流程步骤定义仓储接口（DDD 端口），对应 {@code fe_workflow_step_definition} 表。
 * <p>
 * 20261014-A0-2 第 6 批新增：{@code WorkflowStepDefinitionService} 原直接注入
 * {@code WorkflowStepDefinitionMapper}，本端口按 A0-2 范式（端口缺方法追加到接口末尾、
 * 适配器逐字段手写互转）承接其全部数据访问。
 * <p>
 * <b>为什么不复用 {@link StepDefinitionRepository}</b>：后者绑定的是另一张表
 * {@code fe_wf_step_definition}（{@code StepDefinitionMapper}），主键/业务字段为
 * {@code stepId / definitionId / assigneeExpression / nextSteps} 等，与本表
 * {@code proc_id / step_key / assignee_value / allow_cc} 等字段无一一对应关系，
 * 强行复用会让两张表的 SQL 口径互相污染，故新建独立薄端口。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface WorkflowStepDefinitionRepository {

    /**
     * 按流程定义ID查询步骤列表（按 step_order 升序）。
     * <p>
     * 等价替换原 {@code WorkflowStepDefinitionMapper.selectByProcId} 自定义 SQL 原样转发
     * （含 {@code del_flag = 0 OR del_flag IS NULL} 过滤与 {@code ORDER BY step_order ASC}）。
     *
     * @param procId 流程定义ID
     * @return 命中的步骤列表，未命中时返回空列表
     */
    List<WorkflowStepDefinition> findByProcId(String procId);

    /**
     * 按主键查询步骤定义。
     * <p>
     * 等价替换原 {@code WorkflowStepDefinitionMapper.selectById}。
     *
     * @param id 步骤ID
     * @return 步骤定义，不存在时返回 null
     */
    WorkflowStepDefinition findById(Long id);

    /**
     * 保存步骤定义（MyBatis-Plus BaseMapper.insert 语义，id 由 ASSIGN_ID 回填）。
     *
     * @param stepDefinition 待保存的步骤定义（id 允许为 null，由存储端生成）
     * @return 保存后的步骤定义（含回填的主键 id）
     */
    WorkflowStepDefinition save(WorkflowStepDefinition stepDefinition);

    /**
     * 按主键更新步骤定义（MyBatis-Plus BaseMapper.updateById 语义，仅更新非 null 字段）。
     *
     * @param stepDefinition 待更新的步骤定义（id 必须非空）
     */
    void update(WorkflowStepDefinition stepDefinition);

    /**
     * 按主键删除步骤定义（MyBatis-Plus BaseMapper.deleteById 语义）。
     *
     * @param id 步骤ID
     * @return 受影响行数
     */
    int deleteById(Long id);

    /**
     * 按主键更新步骤顺序。
     * <p>
     * 等价替换原 {@code WorkflowStepDefinitionMapper.updateStepOrder} 自定义 SQL 原样转发。
     *
     * @param id        步骤ID
     * @param stepOrder 目标顺序
     * @return 受影响行数
     */
    int updateStepOrder(Long id, Integer stepOrder);
}
