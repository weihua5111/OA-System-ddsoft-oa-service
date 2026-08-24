package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.TempSignUserPO;
import java.util.List;

/**
 * 临时签字用户Mapper
 * 对应 fe_wf_temp_sign_user 表
 */
@Mapper
public interface TempSignUserMapper extends BaseMapper<TempSignUserPO> {

    /**
     * 根据父任务ID查询
     */
    @Select("SELECT * FROM fe_wf_temp_sign_user WHERE parent_task_id = #{taskId} AND del_flag = 0")
    List<TempSignUserPO> selectByParentTaskId(@Param("taskId") String taskId);

    /**
     * 根据流程实例ID查询临时签字用户
     */
    @Select("SELECT * FROM fe_wf_temp_sign_user WHERE inst_id = #{instId} AND del_flag = 0")
    List<TempSignUserPO> selectByInstId(@Param("instId") String instId);

    /**
     * 根据实例ID和步骤ID查询临时签字用户
     */
    @Select("SELECT * FROM fe_wf_temp_sign_user WHERE inst_id = #{instId} AND step_id = #{stepId} AND del_flag = 0")
    List<TempSignUserPO> selectByInstIdAndStepId(@Param("instId") String instId, @Param("stepId") String stepId);

    /**
     * 根据用户ID查询待处理临时签字用户
     */
    @Select("SELECT * FROM fe_wf_temp_sign_user WHERE user_id = #{userId} AND deal_status = 0 AND valid_status = 1 AND del_flag = 0")
    List<TempSignUserPO> selectPendingByUserId(@Param("userId") String userId);

    /**
     * 根据用户ID统计待处理临时签字用户数量
     */
    @Select("SELECT COUNT(*) FROM fe_wf_temp_sign_user WHERE user_id = #{userId} AND deal_status = 0 AND valid_status = 1 AND del_flag = 0")
    long countPendingByUserId(@Param("userId") String userId);

    /**
     * 插入临时签字用户
     */
    @Insert("INSERT INTO fe_wf_temp_sign_user (temp_sign_user_id, inst_id, proc_key, step_id, step_name, user_id, user_name, " +
            "task_id, parent_task_id, add_user_id, add_user_name, add_time, deal_status, valid_status, affect_flow, del_flag, create_time) " +
            "VALUES (#{tempSignUserId}, #{instId}, #{procKey}, #{stepId}, #{stepName}, #{userId}, #{userName}, " +
            "#{taskId}, #{parentTaskId}, #{addUserId}, #{addUserName}, #{addTime}, #{dealStatus}, #{validStatus}, #{affectFlow}, 0, #{createTime})")
    int insertTempSignUser(TempSignUserPO po);

    /**
     * 更新处理状态
     */
    @Update("UPDATE fe_wf_temp_sign_user SET deal_status = #{dealStatus}, deal_time = #{dealTime}, " +
            "deal_opinion = #{dealOpinion}, approval_result = #{approvalResult}, update_time = #{updateTime} " +
            "WHERE temp_sign_user_id = #{tempSignUserId}")
    int updateDealStatus(@Param("tempSignUserId") String tempSignUserId,
                         @Param("dealStatus") Integer dealStatus,
                         @Param("dealTime") java.time.LocalDateTime dealTime,
                         @Param("dealOpinion") String dealOpinion,
                         @Param("approvalResult") Integer approvalResult,
                         @Param("updateTime") java.time.LocalDateTime updateTime);

    /**
     * 使临时签字失效
     */
    @Update("UPDATE fe_wf_temp_sign_user SET valid_status = 0, update_time = #{updateTime} WHERE temp_sign_user_id = #{tempSignUserId}")
    int invalidate(@Param("tempSignUserId") String tempSignUserId, @Param("updateTime") java.time.LocalDateTime updateTime);

    /**
     * 判断用户是否为临时签字用户
     */
    @Select("SELECT COUNT(*) > 0 FROM fe_wf_temp_sign_user WHERE user_id = #{userId} AND parent_task_id = #{taskId} AND deal_status = 0 AND del_flag = 0")
    boolean isTempSignUser(@Param("userId") String userId, @Param("taskId") String taskId);

    /**
     * 物理删除：根据 instId 删除该实例所有临时签字用户记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_temp_sign_user WHERE inst_id = #{instId}")
    int deleteByInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有临时签字用户记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_temp_sign_user WHERE inst_id IN (SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);
}
