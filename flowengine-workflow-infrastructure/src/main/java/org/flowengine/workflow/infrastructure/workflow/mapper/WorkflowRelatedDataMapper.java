package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowRelatedDataPO;
import java.util.List;

/**
 * 关联数据Mapper
 */
@Mapper
public interface WorkflowRelatedDataMapper extends BaseMapper<WorkflowRelatedDataPO> {

    @Select("SELECT * FROM fe_workflow_related_data WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC")
    List<WorkflowRelatedDataPO> selectByInstId(@Param("instId") String instId);

    @Select("SELECT * FROM fe_workflow_related_data WHERE inst_id = #{instId} AND step_id = #{stepId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC")
    List<WorkflowRelatedDataPO> selectByInstIdAndStepId(@Param("instId") String instId, @Param("stepId") String stepId);

    @Select("SELECT * FROM fe_workflow_related_data WHERE inst_id = #{instId} AND data_type = #{dataType} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC")
    List<WorkflowRelatedDataPO> selectByInstIdAndType(@Param("instId") String instId, @Param("dataType") String dataType);

    @Select("SELECT * FROM fe_workflow_related_data WHERE id = #{id} AND (del_flag = 0 OR del_flag IS NULL)")
    WorkflowRelatedDataPO selectById(@Param("id") Long id);

    /**
     * 物理删除：根据 instId 删除该实例所有关联数据（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_workflow_related_data WHERE inst_id = #{instId}")
    int deleteByInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有关联数据（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_workflow_related_data WHERE inst_id IN (SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);
}
