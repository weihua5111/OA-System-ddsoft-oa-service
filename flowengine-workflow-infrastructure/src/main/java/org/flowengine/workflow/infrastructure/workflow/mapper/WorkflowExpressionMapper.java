package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowWorkNameExpressionPO;

/**
 * 工作名称表达式Mapper
 */
@Mapper
public interface WorkflowExpressionMapper extends BaseMapper<WorkflowWorkNameExpressionPO> {

    @Select("SELECT * FROM fe_workflow_work_name_expression WHERE proc_id = #{procId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY is_default DESC, create_time DESC")
    WorkflowWorkNameExpressionPO selectByProcId(@Param("procId") String procId);

    @Select("SELECT * FROM fe_workflow_work_name_expression WHERE proc_id = #{procId} AND is_default = true AND (del_flag = 0 OR del_flag IS NULL) LIMIT 1")
    WorkflowWorkNameExpressionPO selectDefaultByProcId(@Param("procId") String procId);

    @Update("UPDATE fe_workflow_work_name_expression SET is_default = false WHERE proc_id = #{procId} AND (del_flag = 0 OR del_flag IS NULL)")
    void clearDefaultByProcId(@Param("procId") String procId);
}
