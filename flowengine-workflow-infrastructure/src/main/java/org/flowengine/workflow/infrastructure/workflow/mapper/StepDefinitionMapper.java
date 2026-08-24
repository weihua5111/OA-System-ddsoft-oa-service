package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepDefinitionPO;

import java.util.List;

/**
 * 步骤定义 Mapper 接口
 *
 * <p>20260724-扩展（ADR-0010）：新增按 model_key 反查全部 step_definition 的方法。
 */
@Mapper
public interface StepDefinitionMapper extends BaseMapper<StepDefinitionPO> {

    /**
     * 根据步骤 ID 查询
     */
    StepDefinitionPO selectByStepId(@Param("stepId") String stepId);

    /**
     * 根据流程定义 ID 查询所有步骤
     */
    List<StepDefinitionPO> selectByDefinitionId(@Param("definitionId") String definitionId);

    /**
     * 根据流程定义 Key 查询所有步骤
     */
    List<StepDefinitionPO> selectByDefinitionKey(@Param("definitionKey") String definitionKey);

    // ==================== 20260724 新增（ADR-0010 流程定义版本化快照）====================

    /**
     * 按 model_key（= fe_wf_model.model_key）查询该流程下所有 step_definition 行。
     * <p>用于 ProcessVersionApplicationService 启动快照写入。
     *
     * @param modelKey 流程模型 key
     * @return 该流程下所有 step_definition 行；无返回空集合（不会是 null）
     */
    @Select("SELECT * FROM fe_wf_step_definition " +
            "WHERE definition_key = #{modelKey} " +
            "  AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY priority ASC, step_id ASC")
    List<StepDefinitionPO> selectByModelKey(@Param("modelKey") String modelKey);
}
