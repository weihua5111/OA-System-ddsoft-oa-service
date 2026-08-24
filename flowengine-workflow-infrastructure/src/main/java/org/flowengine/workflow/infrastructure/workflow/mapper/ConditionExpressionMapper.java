package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.ConditionExpressionPO;

import java.util.List;

/**
 * 条件表达式Mapper
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface ConditionExpressionMapper extends BaseMapper<ConditionExpressionPO> {

    /**
     * 根据流程定义ID查询条件表达式列表
     */
    @Select("SELECT * FROM fe_wf_condition_expr WHERE definition_id = #{definitionId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY priority ASC, flow_sequence ASC")
    List<ConditionExpressionPO> selectByDefinitionId(@Param("definitionId") String definitionId);

    /**
     * 根据ID查询条件表达式
     */
    @Select("SELECT * FROM fe_wf_condition_expr WHERE id = #{id} AND (del_flag = 0 OR del_flag IS NULL)")
    ConditionExpressionPO selectById(@Param("id") Long id);

    /**
     * 根据步骤ID查询条件表达式列表
     */
    List<ConditionExpressionPO> selectByStepId(@Param("stepId") String stepId);

    /**
     * 根据源步骤ID查询条件表达式列表（用于路由配置）
     */
    List<ConditionExpressionPO> selectBySourceStepId(@Param("sourceStepId") String sourceStepId);

    /**
     * 根据流程定义ID和表达式类型查询
     */
    List<ConditionExpressionPO> selectByDefinitionIdAndType(@Param("definitionId") String definitionId, @Param("expressionType") String expressionType);

    /**
     * 查询默认路由条件
     */
    List<ConditionExpressionPO> selectDefaultRoute(@Param("sourceStepId") String sourceStepId);

    /**
     * 根据目标步骤ID查询条件表达式列表
     */
    List<ConditionExpressionPO> selectByTargetStepId(@Param("targetStepId") String targetStepId);

    /**
     * 批量插入条件表达式
     */
    int insert(ConditionExpressionPO conditionExpression);

    /**
     * 更新条件表达式
     */
    int updateById(ConditionExpressionPO conditionExpression);

    /**
     * 根据流程定义ID编辑删除条件表达式
     */
    @Update("UPDATE fe_wf_condition_expr SET del_flag = 1, update_time = NOW() WHERE definition_id = #{definitionId}")
    int deleteByDefinitionId(@Param("definitionId") String definitionId);

    /**
     * 根据步骤ID编辑删除条件表达式
     */
    @Update("UPDATE fe_wf_condition_expr SET del_flag = 1, update_time = NOW() WHERE step_id = #{stepId}")
    int deleteByStepId(@Param("stepId") String stepId);
}
