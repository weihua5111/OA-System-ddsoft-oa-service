package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.SignalLogPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 信号事件日志Mapper接口
 *
 * @author 陈伟华 Backup Implementation
 * @since JDK 25
 */
@Mapper
public interface SignalLogMapper extends BaseMapper<SignalLogPO> {

    /**
     * 根据信号名称查询触发历史（按触发时间倒序）
     */
    @Select("SELECT id, signal_name, signal_type, source, process_instance_id, execution_id, " +
            "task_id, proc_def_key, proc_def_id, element_id, element_name, trigger_time, " +
            "result, variables_json, error_message, trigger_user_id, trigger_login_name, " +
            "trigger_nick_name, remark, tenant_id, create_time, update_time, del_flag " +
            "FROM fe_wf_signal_log " +
            "WHERE signal_name = #{signalName} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY trigger_time DESC")
    List<SignalLogPO> selectBySignalName(@Param("signalName") String signalName);

    /**
     * 根据流程实例ID查询信号历史
     */
    @Select("SELECT id, signal_name, signal_type, source, process_instance_id, execution_id, " +
            "task_id, proc_def_key, proc_def_id, element_id, element_name, trigger_time, " +
            "result, variables_json, error_message, trigger_user_id, trigger_login_name, " +
            "trigger_nick_name, remark, tenant_id, create_time, update_time, del_flag " +
            "FROM fe_wf_signal_log " +
            "WHERE process_instance_id = #{processInstanceId} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY trigger_time DESC")
    List<SignalLogPO> selectByProcessInstanceId(@Param("processInstanceId") String processInstanceId);

    /**
     * 查询指定时间范围内的信号历史
     */
    @Select("SELECT id, signal_name, signal_type, source, process_instance_id, execution_id, " +
            "task_id, proc_def_key, proc_def_id, element_id, element_name, trigger_time, " +
            "result, variables_json, error_message, trigger_user_id, trigger_login_name, " +
            "trigger_nick_name, remark, tenant_id, create_time, update_time, del_flag " +
            "FROM fe_wf_signal_log " +
            "WHERE trigger_time BETWEEN #{beginTime} AND #{endTime} " +
            "AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY trigger_time DESC")
    List<SignalLogPO> selectByTimeRange(
            @Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime);

    /**
     * 根据触发人查询信号历史
     */
    @Select("SELECT id, signal_name, signal_type, source, process_instance_id, execution_id, " +
            "task_id, proc_def_key, proc_def_id, element_id, element_name, trigger_time, " +
            "result, variables_json, error_message, trigger_user_id, trigger_login_name, " +
            "trigger_nick_name, remark, tenant_id, create_time, update_time, del_flag " +
            "FROM fe_wf_signal_log " +
            "WHERE trigger_user_id = #{userId} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY trigger_time DESC")
    List<SignalLogPO> selectByTriggerUserId(@Param("userId") String userId);

    /**
     * 根据执行ID查询信号历史
     */
    @Select("SELECT id, signal_name, signal_type, source, process_instance_id, execution_id, " +
            "task_id, proc_def_key, proc_def_id, element_id, element_name, trigger_time, " +
            "result, variables_json, error_message, trigger_user_id, trigger_login_name, " +
            "trigger_nick_name, remark, tenant_id, create_time, update_time, del_flag " +
            "FROM fe_wf_signal_log " +
            "WHERE execution_id = #{executionId} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY trigger_time DESC")
    List<SignalLogPO> selectByExecutionId(@Param("executionId") String executionId);

    /**
     * 查询失败的信号事件
     */
    @Select("SELECT id, signal_name, signal_type, source, process_instance_id, execution_id, " +
            "task_id, proc_def_key, proc_def_id, element_id, element_name, trigger_time, " +
            "result, variables_json, error_message, trigger_user_id, trigger_login_name, " +
            "trigger_nick_name, remark, tenant_id, create_time, update_time, del_flag " +
            "FROM fe_wf_signal_log " +
            "WHERE result = 'error' AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY trigger_time DESC")
    List<SignalLogPO> selectFailedSignals();

    /**
     * 物理删除：根据 proc_def_key 删除该流程所有信号日志（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_signal_log WHERE proc_def_key = #{procKey}")
    int deleteByProcDefKey(@Param("procKey") String procKey);

    /**
     * 物理删除：根据 processInstanceId 删除该实例所有信号日志（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_signal_log WHERE process_instance_id = #{processInstanceId}")
    int deleteByProcessInstanceId(@Param("processInstanceId") String processInstanceId);
}
