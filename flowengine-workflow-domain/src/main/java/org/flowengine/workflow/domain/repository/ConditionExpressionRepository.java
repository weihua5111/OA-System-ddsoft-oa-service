package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.ConditionExpression;

import java.util.List;
import java.util.Optional;

/**
 * 条件表达式仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_condition_expr 表的读写操作，应用层通过此接口访问条件表达式，不直接依赖 Mapper/PO。
 * <p>
 * 删除可见性（{@code del_flag = 0 OR del_flag IS NULL}）与排序（{@code ORDER BY priority, flow_sequence}）
 * 完全由 infrastructure 侧决定，端口不再重复表达。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface ConditionExpressionRepository {

    /**
     * 新增条件表达式
     *
     * @param conditionExpression 条件表达式
     * @return 新增后的条件表达式（含 ASSIGN_ID 回填的主键 id）
     */
    ConditionExpression save(ConditionExpression conditionExpression);

    /**
     * 根据ID查询单条
     *
     * @param id 表达式ID
     * @return 条件表达式，不存在时返回空
     */
    Optional<ConditionExpression> findById(Long id);

    /**
     * 根据流程定义ID查询条件表达式列表
     *
     * @param definitionId 流程定义ID
     * @return 条件表达式列表
     */
    List<ConditionExpression> findByDefinitionId(String definitionId);

    /**
     * 根据步骤ID查询条件表达式列表
     *
     * @param stepId 步骤ID
     * @return 条件表达式列表
     */
    List<ConditionExpression> findByStepId(String stepId);

    /**
     * 根据源步骤ID查询条件表达式列表（用于路由配置）
     *
     * @param sourceStepId 源步骤ID
     * @return 条件表达式列表
     */
    List<ConditionExpression> findBySourceStepId(String sourceStepId);

    /**
     * 根据流程定义ID逻辑删除
     *
     * @param definitionId 流程定义ID
     * @return 影响行数
     */
    int deleteByDefinitionId(String definitionId);

    /**
     * 根据步骤ID逻辑删除
     *
     * @param stepId 步骤ID
     * @return 影响行数
     */
    int deleteByStepId(String stepId);
}