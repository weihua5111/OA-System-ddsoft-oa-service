package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 定时提交 Mapper
 */
@Mapper
public interface TimingSubmitMapper extends BaseMapper<TimingSubmitPO> {

    /**
     * 查询待提交的定时任务
     * 用于调度器执行定时提交
     *
     * @param now 当前时间
     * @return 待提交的定时任务列表
     */
    @Select("SELECT * FROM flow_timing_submit " +
            "WHERE status = 'pending' " +
            "AND submit_time <= #{now} " +
            "AND del_flag = 0 " +
            "ORDER BY submit_time ASC " +
            "LIMIT #{limit}")
    List<TimingSubmitPO> selectPendingSubmits(@Param("now") LocalDateTime now,
                                              @Param("limit") int limit);

    /**
     * 根据任务ID和登录名查询
     *
     * @param taskId 任务ID
     * @param loginName 登录名
     * @return 定时提交记录
     */
    @Select("SELECT * FROM flow_timing_submit " +
            "WHERE task_id = #{taskId} " +
            "AND login_name = #{loginName} " +
            "AND del_flag = 0")
    List<TimingSubmitPO> selectByTaskIdAndLoginName(@Param("taskId") String taskId,
                                                    @Param("loginName") String loginName);

    /**
     * 统计待提交的定时任务数量
     *
     * @param taskId 任务ID
     * @param loginName 登录名
     * @return 待提交数量
     */
    @Select("SELECT COUNT(*) FROM flow_timing_submit " +
            "WHERE task_id = #{taskId} " +
            "AND login_name = #{loginName} " +
            "AND status = 'pending' " +
            "AND del_flag = 0")
    int countPendingByTaskIdAndLoginName(@Param("taskId") String taskId,
                                         @Param("loginName") String loginName);

    /**
     * 根据用户ID查询定时提交记录
     *
     * @param userId 用户ID
     * @param status 状态（传入null查询所有状态）
     * @param limit 返回记录数
     * @param offset 偏移量
     * @return 定时提交记录列表
     */
    @Select("<script>" +
            "SELECT * FROM flow_timing_submit " +
            "WHERE user_id = #{userId} " +
            "<if test='status != null'> AND status = #{status} </if>" +
            "AND del_flag = 0 " +
            "ORDER BY create_time DESC " +
            "LIMIT #{limit} OFFSET #{offset}" +
            "</script>")
    List<TimingSubmitPO> selectByUserId(@Param("userId") String userId,
                                       @Param("status") String status,
                                       @Param("limit") int limit,
                                       @Param("offset") int offset);
}
