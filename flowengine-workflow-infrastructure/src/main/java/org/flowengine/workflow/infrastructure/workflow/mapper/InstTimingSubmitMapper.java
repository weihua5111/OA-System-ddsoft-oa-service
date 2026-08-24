package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstTimingSubmitPO;

import java.util.List;

/**
 * 流程实例定时提交Mapper接口
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface InstTimingSubmitMapper extends BaseMapper<InstTimingSubmitPO> {

    /**
     * 根据实例ID查询定时提交记录
     *
     * @param instId 流程实例ID
     * @return 定时提交记录列表
     */
    @Select("SELECT id, inst_id, proc_id, step_id, step_instance_id, submit_time, task_id, " +
            "submit_user, status, form_data, remark, tenant_id, create_by, create_time, " +
            "update_by, update_time, del_flag " +
            "FROM fe_wf_timing_submit WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY create_time DESC")
    List<InstTimingSubmitPO> selectByInstId(@Param("instId") String instId);

    /**
     * 根据实例ID删除定时提交记录（逻辑删除）
     *
     * @param instId 流程实例ID
     * @return 删除数量
     */
    @Update("UPDATE fe_wf_timing_submit SET del_flag = 1, update_time = CURRENT_TIMESTAMP " +
            "WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL)")
    int deleteByInstId(@Param("instId") String instId);

    /**
     * 根据实例ID取消定时提交（将状态改为已取消）
     *
     * @param instId 流程实例ID
     * @return 更新数量
     */
    @Update("UPDATE fe_wf_timing_submit SET status = 2, update_time = CURRENT_TIMESTAMP " +
            "WHERE inst_id = #{instId} AND status = 0 AND (del_flag = 0 OR del_flag IS NULL)")
    int cancelByInstId(@Param("instId") String instId);

    /**
     * 查询待执行的定时提交记录
     *
     * @return 待执行记录列表
     */
    @Select("SELECT id, inst_id, proc_id, step_id, step_instance_id, submit_time, task_id, " +
            "submit_user, status, form_data, remark, tenant_id, create_by, create_time, " +
            "update_by, update_time, del_flag " +
            "FROM fe_wf_timing_submit WHERE status = 0 AND submit_time <= CURRENT_TIMESTAMP " +
            "AND (del_flag = 0 OR del_flag IS NULL) ORDER BY submit_time ASC")
    List<InstTimingSubmitPO> selectPendingSubmit();

    /**
     * 根据任务ID查询定时提交记录
     *
     * @param taskId 任务ID
     * @return 定时提交记录
     */
    @Select("SELECT id, inst_id, proc_id, step_id, step_instance_id, submit_time, task_id, " +
            "submit_user, status, form_data, remark, tenant_id, create_by, create_time, " +
            "update_by, update_time, del_flag " +
            "FROM fe_wf_timing_submit WHERE task_id = #{taskId} " +
            "AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC LIMIT 1")
    InstTimingSubmitPO selectByTaskId(@Param("taskId") String taskId);

    /**
     * 更新定时提交状态
     *
     * @param id 记录ID
     * @param status 新状态
     * @return 更新数量
     */
    @Update("UPDATE fe_wf_timing_submit SET status = #{status}, update_time = CURRENT_TIMESTAMP " +
            "WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") Integer status);
}
