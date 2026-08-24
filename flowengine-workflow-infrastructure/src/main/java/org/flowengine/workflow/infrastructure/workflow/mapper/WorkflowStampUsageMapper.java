package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowStampUsagePO;
import java.util.List;

/**
 * 印章使用记录Mapper
 */
@Mapper
public interface WorkflowStampUsageMapper extends BaseMapper<WorkflowStampUsagePO> {

    @Select("SELECT * FROM fe_workflow_stamp_usage WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC")
    List<WorkflowStampUsagePO> selectByInstId(@Param("instId") String instId);

    @Select("SELECT * FROM fe_workflow_stamp_usage WHERE inst_id = #{instId} AND step_id = #{stepId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC")
    List<WorkflowStampUsagePO> selectByInstIdAndStepId(@Param("instId") String instId, @Param("stepId") String stepId);

    @Select("SELECT * FROM fe_workflow_stamp_usage WHERE stamp_id = #{stampId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC")
    List<WorkflowStampUsagePO> selectByStampId(@Param("stampId") Long stampId);

    /**
     * 物理删除：根据 instId 删除该实例所有印章使用记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_workflow_stamp_usage WHERE inst_id = #{instId}")
    int deleteByInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有印章使用记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_workflow_stamp_usage WHERE inst_id IN (SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);
}
