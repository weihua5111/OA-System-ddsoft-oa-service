package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcTaskPO;

import java.util.List;

/**
 * 流程任务Mapper接口
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface ProcTaskMapper extends BaseMapper<ProcTaskPO> {

    /**
     * 根据任务ID查询
     */
    @Select("SELECT id, task_id, task_name, task_def_key, proc_inst_id, proc_def_id, proc_def_key, " +
            "status, task_type, node_type, assignee, candidate_users, candidate_groups, " +
            "create_time, end_time, due_date, priority, business_key, business_type, " +
            "tenant_id, create_by, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_task WHERE task_id = #{taskId} AND (del_flag = 0 OR del_flag IS NULL)")
    ProcTaskPO selectByTaskId(@Param("taskId") String taskId);

    /**
     * 根据办理人查询待办任务
     */
    @Select("SELECT id, task_id, task_name, task_def_key, proc_inst_id, proc_def_id, proc_def_key, " +
            "status, task_type, node_type, assignee, candidate_users, candidate_groups, " +
            "create_time, end_time, due_date, priority, business_key, business_type, " +
            "tenant_id, create_by, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_task WHERE assignee = #{assignee} AND status IN (0, 1) " +
            "AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC")
    List<ProcTaskPO> selectTodoByAssignee(@Param("assignee") String assignee);

    /**
     * 根据流程实例ID查询任务列表
     */
    @Select("SELECT id, task_id, task_name, task_def_key, proc_inst_id, proc_def_id, proc_def_key, " +
            "status, task_type, node_type, assignee, candidate_users, candidate_groups, " +
            "create_time, end_time, due_date, priority, business_key, business_type, " +
            "tenant_id, create_by, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_task WHERE proc_inst_id = #{procInstId} " +
            "AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time ASC")
    List<ProcTaskPO> selectByProcInstId(@Param("procInstId") String procInstId);

    /**
     * 根据业务Key查询任务列表
     */
    @Select("SELECT id, task_id, task_name, task_def_key, proc_inst_id, proc_def_id, proc_def_key, " +
            "status, task_type, node_type, assignee, candidate_users, candidate_groups, " +
            "create_time, end_time, due_date, priority, business_key, business_type, " +
            "tenant_id, create_by, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_task WHERE business_key = #{businessKey} " +
            "AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC")
    List<ProcTaskPO> selectByBusinessKey(@Param("businessKey") String businessKey);

    /**
     * 更新任务状态
     *
     * <p>20261015-chenweihua：补 {@code del_flag} 前置条件。
     * 为什么：原来只要知道 task_id 就能无条件 UPDATE，一张已逻辑删除的任务行会被这条语句重新写回
     * 有效状态；而所有查询都带 {@code del_flag = 0} 过滤，于是复活的行查不出来、也删不掉，成为
     * 永久存在的幽灵数据。加上与查询口径一致的过滤后，逻辑删除行的 UPDATE 影响行数为 0。
     *
     * @return 影响行数，0 表示任务不存在或已被逻辑删除
     */
    @Update("UPDATE fe_wf_task SET status = #{status}, end_time = CURRENT_TIMESTAMP, " +
            "update_by = #{updateBy}, update_time = CURRENT_TIMESTAMP " +
            "WHERE task_id = #{taskId} AND (del_flag = 0 OR del_flag IS NULL)")
    int updateStatus(@Param("taskId") String taskId, @Param("status") Integer status,
                     @Param("updateBy") String updateBy);

    /**
     * 物理删除：根据 instId 删除该实例所有任务记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_task WHERE proc_inst_id = #{instId}")
    int deleteByProcInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有任务记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_task WHERE proc_def_key = #{procKey}")
    int deleteByProcKey(@Param("procKey") String procKey);
}
