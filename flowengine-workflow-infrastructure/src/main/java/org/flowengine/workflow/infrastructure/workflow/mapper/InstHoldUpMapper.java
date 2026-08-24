package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstHoldUpPO;

/**
 * 流程实例挂起Mapper - 对应 fe_wf_inst_hold_up 表
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface InstHoldUpMapper extends BaseMapper<InstHoldUpPO> {

    /**
     * 根据流程实例ID查询挂起记录
     *
     * @param instId 流程实例ID
     * @return 挂起记录
     */
    @Select("SELECT id, inst_id, hold_up_user_id, hold_up_user_name, hold_up_time, hold_up_reason, " +
            "activate_user_id, activate_user_name, activate_time, activate_reason, create_time, del_flag " +
            "FROM fe_wf_inst_hold_up WHERE inst_id = #{instId} AND del_flag = 0")
    InstHoldUpPO selectByInstId(@Param("instId") String instId);

    /**
     * 查询指定用户发起的挂起记录
     *
     * @param userId 用户ID
     * @return 挂起记录列表
     */
    @Select("SELECT id, inst_id, hold_up_user_id, hold_up_user_name, hold_up_time, hold_up_reason, " +
            "activate_user_id, activate_user_name, activate_time, activate_reason, create_time, del_flag " +
            "FROM fe_wf_inst_hold_up WHERE hold_up_user_id = #{userId} AND del_flag = 0 " +
            "ORDER BY hold_up_time DESC")
    java.util.List<InstHoldUpPO> selectByHoldUpUserId(@Param("userId") Long userId);

    /**
     * 查询指定用户的恢复记录
     *
     * @param userId 用户ID
     * @return 恢复记录列表
     */
    @Select("SELECT id, inst_id, hold_up_user_id, hold_up_user_name, hold_up_time, hold_up_reason, " +
            "activate_user_id, activate_user_name, activate_time, activate_reason, create_time, del_flag " +
            "FROM fe_wf_inst_hold_up WHERE activate_user_id = #{userId} AND del_flag = 0 " +
            "ORDER BY activate_time DESC")
    java.util.List<InstHoldUpPO> selectByActivateUserId(@Param("userId") Long userId);

    /**
     * 检查流程实例是否已挂起
     *
     * @param instId 流程实例ID
     * @return 是否已挂起
     */
    @Select("SELECT COUNT(*) > 0 FROM fe_wf_inst_hold_up WHERE inst_id = #{instId} AND del_flag = 0 " +
            "AND activate_time IS NULL")
    boolean isSuspended(@Param("instId") String instId);

    /**
     * 物理删除：根据 instId 删除该实例所有挂起记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_inst_hold_up WHERE inst_id = #{instId}")
    int deleteByInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有挂起记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_inst_hold_up WHERE inst_id IN (SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);
}
