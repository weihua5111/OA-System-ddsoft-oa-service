package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.HistoricTaskPO;
import java.util.List;

/**
 * 历史任务Mapper
 */
@Mapper
public interface HistoricTaskMapper extends BaseMapper<HistoricTaskPO> {

    @Select("SELECT * FROM fe_wf_historic_task WHERE inst_id = #{instId} ORDER BY start_time ASC")
    List<HistoricTaskPO> selectByInstId(@Param("instId") String instId);

    @Select("SELECT * FROM fe_wf_historic_task WHERE inst_id = #{instId} AND task_definition_key = #{taskDefinitionKey} ORDER BY start_time DESC")
    List<HistoricTaskPO> selectByInstIdAndTaskKey(@Param("instId") String instId, @Param("taskDefinitionKey") String taskDefinitionKey);

    @Select("SELECT * FROM fe_wf_historic_task WHERE assignee = #{assignee} ORDER BY start_time DESC")
    List<HistoricTaskPO> selectByAssignee(@Param("assignee") String assignee);

    /**
     * 物理删除：根据 instId 删除该实例所有历史任务记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_historic_task WHERE inst_id = #{instId}")
    int deleteByInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有历史任务记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_historic_task WHERE inst_id IN (SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);
}
