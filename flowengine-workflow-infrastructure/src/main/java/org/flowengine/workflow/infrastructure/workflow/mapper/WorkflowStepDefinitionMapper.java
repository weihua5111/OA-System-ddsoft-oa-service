package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowStepDefinitionPO;
import java.util.List;

/**
 * 流程步骤定义Mapper
 */
@Mapper
public interface WorkflowStepDefinitionMapper extends BaseMapper<WorkflowStepDefinitionPO> {

    @Select("SELECT * FROM fe_workflow_step_definition WHERE proc_id = #{procId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY step_order ASC")
    List<WorkflowStepDefinitionPO> selectByProcId(@Param("procId") String procId);

    @Select("SELECT * FROM fe_workflow_step_definition WHERE id = #{id} AND (del_flag = 0 OR del_flag IS NULL)")
    WorkflowStepDefinitionPO selectById(@Param("id") Long id);

    @Select("SELECT * FROM fe_workflow_step_definition WHERE proc_id = #{procId} AND step_key = #{stepKey} AND (del_flag = 0 OR del_flag IS NULL) LIMIT 1")
    WorkflowStepDefinitionPO selectByProcIdAndStepKey(@Param("procId") String procId, @Param("stepKey") String stepKey);

    @Update("UPDATE fe_workflow_step_definition SET step_order = #{stepOrder} WHERE id = #{id}")
    int updateStepOrder(@Param("id") Long id, @Param("stepOrder") Integer stepOrder);
}
