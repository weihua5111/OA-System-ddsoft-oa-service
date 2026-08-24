package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Insert;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstUrgePO;
import java.util.List;

/**
 * 流程催办Mapper
 */
@Mapper
public interface InstUrgeMapper extends BaseMapper<InstUrgePO> {

    List<InstUrgePO> selectByInstId(@Param("instId") String instId);

    List<InstUrgePO> selectByUserId(@Param("userId") String userId);

    int countByToUserId(@Param("userId") String userId);

    /**
     * 获取用户在流程实例下的待办任务信息（用于催办）
     */
    @Select("SELECT t.TASK_ID_ as taskId, t.ASSIGNEE_ as assignee, t.NAME_ as stepName, " +
            "t.TASK_DEF_KEY_ as taskDefinitionKey, t.CREATE_TIME_ as createTime " +
            "FROM act_ru_task t WHERE t.PROC_INST_ID_ = #{procInstId} AND t.ASSIGNEE_ = #{userId}")
    List<InstUrgePO> selectPendingTasksByUser(@Param("procInstId") String procInstId, @Param("userId") String userId);

    /**
     * 批量插入催办记录
     */
    @Insert("<script>" +
            "INSERT INTO fe_wf_inst_urge (id, inst_id, step_id, step_name, from_user_id, to_user_id, " +
            "user_ids, message, operator, urge_time, task_id, create_time, del_flag) " +
            "VALUES " +
            "<foreach collection='records' item='item' separator=','>" +
            "(#{item.id}, #{item.instId}, #{item.stepId}, #{item.stepName}, #{item.fromUserId}, " +
            "#{item.toUserId}, #{item.userIds}, #{item.message}, #{item.operator}, " +
            "#{item.urgeTime}, #{item.taskId}, #{item.createTime}, 0)" +
            "</foreach>" +
            "</script>")
    int batchInsert(@Param("records") List<InstUrgePO> records);
}
