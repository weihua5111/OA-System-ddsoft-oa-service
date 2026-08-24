package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcOpinionPO;

import java.util.List;

/**
 * 流程意见Mapper接口
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface ProcOpinionMapper extends BaseMapper<ProcOpinionPO> {

    /**
     * 根据流程实例ID查询意见列表
     */
    @Select("SELECT id, inst_id, task_id, step_id, step_name, approver, approver_name, opinion, " +
            "result, attachments, approve_time, node_type, task_type, business_key, business_type, " +
            "tenant_id, create_time " +
            "FROM fe_wf_opinion WHERE inst_id = #{instId} ORDER BY create_time ASC")
    List<ProcOpinionPO> selectByInstId(@Param("instId") String instId);

    /**
     * 根据任务ID查询意见
     */
    @Select("SELECT id, inst_id, task_id, step_id, step_name, approver, approver_name, opinion, " +
            "result, attachments, approve_time, node_type, task_type, business_key, business_type, " +
            "tenant_id, create_time " +
            "FROM fe_wf_opinion WHERE task_id = #{taskId} ORDER BY create_time DESC LIMIT 1")
    ProcOpinionPO selectByTaskId(@Param("taskId") String taskId);

    /**
     * 根据流程实例ID和步骤ID查询意见
     */
    @Select("SELECT id, inst_id, task_id, step_id, step_name, approver, approver_name, opinion, " +
            "result, attachments, approve_time, node_type, task_type, business_key, business_type, " +
            "tenant_id, create_time " +
            "FROM fe_wf_opinion WHERE inst_id = #{instId} AND step_id = #{stepId} " +
            "ORDER BY create_time ASC")
    List<ProcOpinionPO> selectByInstIdAndStepId(@Param("instId") String instId, @Param("stepId") String stepId);

    /**
     * 物理删除：根据 instId 删除该实例所有审批意见（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_opinion WHERE inst_id = #{instId}")
    int deleteByInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有审批意见（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_opinion WHERE inst_id IN (SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);
}

