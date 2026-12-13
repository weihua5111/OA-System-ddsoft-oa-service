package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.WfStepDefinition;

import java.util.List;

/**
 * 步骤定义仓储端口（DDD 端口，AD-002 第十四批新增）。
 * <p>
 * 承接 {@code StepDefinitionApplicationService} 对
 * {@code infrastructure.workflow.mapper.step.StepDefinitionMapper}
 * （注解 SQL 线、38 列映射 PO）的全部 10 个调用点，方法集为该服务的实际调用子集，
 * 签名不含任何框架类型。
 * <p>
 * <b>为什么不复用 {@link StepDefinitionRepository}</b>：后者绑定同名 Mapper 的
 * 另一条重复登记映射线（{@code persistence.StepDefinitionPO}，allow* 为 String 口径、
 * 自定义方法走 XML、含 tenantId 等列），与本线的 SQL 与列集不等价；
 * {@link WorkflowStepDefinitionRepository} 又对应另一张表
 * {@code fe_workflow_step_definition}。强行复用会改变落库行为，故新建独立薄端口。
 * <p>
 * 各方法为薄委托：自定义 SQL 原样转发，NULL 语义（列表可 null、单行未命中返回 null）
 * 与受影响行数为 Mapper 口径直通，异常不吞。
 */
public interface WfStepDefinitionRepository {

    /**
     * 按流程定义ID查询步骤列表（del_flag=0 OR IS NULL 过滤，等价
     * {@code selectByDefinitionId} 注解 SQL）。
     */
    List<WfStepDefinition> findByDefinitionId(String definitionId);

    /**
     * 按流程ID兜底查询步骤列表。既有 SQL 实际仍按 definition_id 列过滤
     * （proc_id 兼容口径的历史怪癖，等价 {@code selectByProcId}），原样保留。
     */
    List<WfStepDefinition> findByProcId(String procId);

    /**
     * 按步骤ID查询单行（LIMIT 1），未命中返回 null，等价 {@code selectByStepId}。
     */
    WfStepDefinition findByStepId(String stepId);

    /**
     * 按流程定义ID + 步骤Key 查询单行（LIMIT 1），未命中返回 null，
     * 等价 {@code selectByDefinitionIdAndStepKey}。
     */
    WfStepDefinition findByDefinitionIdAndStepKey(String definitionId, String stepKey);

    /**
     * 按主键查询单行。等价 {@code selectById} 的<b>自定义 SQL</b>（含
     * del_flag=0 OR IS NULL 过滤），与 MyBatis-Plus BaseMapper.selectById 语义刻意不同。
     */
    WfStepDefinition findById(Long id);

    /**
     * 统计同 (definitionId, stepKey) 的存活行数（COUNT 原样返回，excludeId 传 -1 表示不排除）。
     */
    int existsByStepKey(String definitionId, String stepKey, Long excludeId);

    /**
     * 新增步骤定义（BaseMapper.insert 语义，仅写非 null 字段；ASSIGN_ID 主键回填进出参对象）。
     *
     * @return 受影响行数
     */
    int insert(WfStepDefinition stepDefinition);

    /**
     * 按主键更新（BaseMapper.updateById 语义，仅更新非 null 字段）。
     *
     * @return 受影响行数
     */
    int updateById(WfStepDefinition stepDefinition);

    /**
     * 按主键删除（BaseMapper.deleteById 语义，本表线无逻辑删除注解，物理删除）。
     *
     * @return 受影响行数
     */
    int deleteById(Long id);

    /**
     * 更新排序（等价 {@code updateSortOrder} 注解 SQL：仅写 step_order 列，
     * sortOrder/updateBy 形参在既有 SQL 中不参与写入，原样保留）。
     *
     * @return 受影响行数
     */
    int updateSortOrder(Long id, Integer sortOrder, Integer stepOrder, String updateBy);
}
