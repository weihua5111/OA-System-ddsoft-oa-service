package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.ForwardRecordPO;
import java.util.List;

/**
 * 转发记录Mapper
 * 对应 fe_wf_forward_record 表
 */
@Mapper
public interface ForwardRecordMapper extends BaseMapper<ForwardRecordPO> {

    /**
     * 根据任务ID查询转发记录
     */
    @Select("SELECT * FROM fe_wf_forward_record WHERE task_id = #{taskId} AND del_flag = 0 ORDER BY forward_time DESC")
    List<ForwardRecordPO> selectByTaskId(@Param("taskId") String taskId);

    /**
     * 根据实例ID查询所有转发记录
     */
    @Select("SELECT * FROM fe_wf_forward_record WHERE inst_id = #{instId} AND del_flag = 0 ORDER BY forward_time DESC")
    List<ForwardRecordPO> selectByInstId(@Param("instId") String instId);

    /**
     * 根据原办理人ID查询转发记录
     */
    @Select("SELECT * FROM fe_wf_forward_record WHERE from_user_id = #{userId} AND del_flag = 0 ORDER BY forward_time DESC")
    List<ForwardRecordPO> selectByFromUserId(@Param("userId") String userId);

    /**
     * 根据目标用户ID查询转发记录
     */
    @Select("SELECT * FROM fe_wf_forward_record WHERE to_user_id = #{userId} AND del_flag = 0 ORDER BY forward_time DESC")
    List<ForwardRecordPO> selectByToUserId(@Param("userId") String userId);

    /**
     * 根据转发人ID查询转发记录
     */
    @Select("SELECT * FROM fe_wf_forward_record WHERE forward_user_id = #{userId} AND del_flag = 0 ORDER BY forward_time DESC")
    List<ForwardRecordPO> selectByForwardUserId(@Param("userId") String userId);

    /**
     * 查询待处理的转发记录（目标用户未处理）
     */
    @Select("SELECT * FROM fe_wf_forward_record WHERE to_user_id = #{userId} AND forward_status = 0 AND del_flag = 0 ORDER BY forward_time DESC")
    List<ForwardRecordPO> selectPendingByToUserId(@Param("userId") String userId);

    /**
     * 根据原任务ID查询转发记录
     */
    @Select("SELECT * FROM fe_wf_forward_record WHERE parent_forward_id = #{parentForwardId} AND del_flag = 0 ORDER BY forward_time DESC")
    List<ForwardRecordPO> selectByParentForwardId(@Param("parentForwardId") String parentForwardId);

    /**
     * 统计用户作为目标人的待处理转发数
     */
    @Select("SELECT COUNT(*) FROM fe_wf_forward_record WHERE to_user_id = #{userId} AND forward_status = 0 AND del_flag = 0")
    long countPendingByToUserId(@Param("userId") String userId);

    /**
     * 插入转发记录
     */
    @Insert("INSERT INTO fe_wf_forward_record (forward_record_id, inst_id, proc_key, step_id, step_name, task_id, " +
            "from_user_id, from_user_name, from_dept_name, to_user_id, to_user_name, to_dept_name, " +
            "forward_user_id, forward_user_name, forward_time, forward_opinion, forward_status, " +
            "keep_original_permission, original_can_handle, forward_level, parent_forward_id, notify_status, del_flag, create_time) " +
            "VALUES (#{forwardRecordId}, #{instId}, #{procKey}, #{stepId}, #{stepName}, #{taskId}, " +
            "#{fromUserId}, #{fromUserName}, #{fromDeptName}, #{toUserId}, #{toUserName}, #{toDeptName}, " +
            "#{forwardUserId}, #{forwardUserName}, #{forwardTime}, #{forwardOpinion}, #{forwardStatus}, " +
            "#{keepOriginalPermission}, #{originalCanHandle}, #{forwardLevel}, #{parentForwardId}, #{notifyStatus}, 0, #{createTime})")
    int insertForwardRecord(ForwardRecordPO po);

    /**
     * 更新转发状态
     */
    @Update("UPDATE fe_wf_forward_record SET forward_status = #{status}, handle_time = #{handleTime}, " +
            "handle_result = #{handleResult}, update_time = #{updateTime} WHERE forward_record_id = #{forwardRecordId}")
    int updateForwardStatus(@Param("forwardRecordId") String forwardRecordId,
                            @Param("status") Integer status,
                            @Param("handleTime") java.time.LocalDateTime handleTime,
                            @Param("handleResult") String handleResult,
                            @Param("updateTime") java.time.LocalDateTime updateTime);

    /**
     * 更新新任务ID
     */
    @Update("UPDATE fe_wf_forward_record SET new_task_id = #{newTaskId}, update_time = #{updateTime} WHERE forward_record_id = #{forwardRecordId}")
    int updateNewTaskId(@Param("forwardRecordId") String forwardRecordId,
                        @Param("newTaskId") String newTaskId,
                        @Param("updateTime") java.time.LocalDateTime updateTime);

    /**
     * 检查用户是否是转发目标人
     */
    @Select("SELECT COUNT(*) > 0 FROM fe_wf_forward_record WHERE to_user_id = #{userId} AND task_id = #{taskId} AND forward_status = 0 AND del_flag = 0")
    boolean isForwardTarget(@Param("userId") String userId, @Param("taskId") String taskId);

    /**
     * 检查用户是否是原办理人（保留权限的）
     */
    @Select("SELECT COUNT(*) > 0 FROM fe_wf_forward_record WHERE from_user_id = #{userId} AND task_id = #{taskId} AND keep_original_permission = 1 AND del_flag = 0")
    boolean hasOriginalPermission(@Param("userId") String userId, @Param("taskId") String taskId);

    /**
     * 物理删除：根据 instId 删除该实例所有转发记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_forward_record WHERE inst_id = #{instId}")
    int deleteByInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有转发记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_forward_record WHERE inst_id IN (SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);
}
