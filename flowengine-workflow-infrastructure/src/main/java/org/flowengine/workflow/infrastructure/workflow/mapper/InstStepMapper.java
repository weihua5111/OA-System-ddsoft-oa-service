package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepEndTimePO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import java.util.List;

/**
 * 流程实例步骤Mapper - 对应 oa_inststep 表
 */
@Mapper
public interface InstStepMapper extends BaseMapper<InstStepPO> {

    /**
     * 根据流程实例ID查询所有步骤
     */
    @Select("SELECT id, step_instance_id, inst_id, proc_id, step_id, step_name, sort_no, " +
            "receive_time, deal_time, deal_user, del_flag " +
            "FROM fe_wf_inst_step WHERE inst_id = #{instId} ORDER BY sort_no ASC")
    List<InstStepPO> selectByInstId(@Param("instId") String instId);

    /**
     * 根据步骤ID查询
     */
    @Select("SELECT id, step_instance_id, inst_id, proc_id, step_id, step_name, sort_no, " +
            "receive_time, deal_time, deal_user, del_flag " +
            "FROM fe_wf_inst_step WHERE step_id = #{stepId} ORDER BY sort_no ASC")
    List<InstStepPO> selectByStepId(@Param("stepId") String stepId);

    /**
     * 查询用户待办步骤
     */
    @Select("SELECT id, step_instance_id, inst_id, proc_id, step_id, step_name, sort_no, " +
            "receive_time, deal_time, deal_user, del_flag " +
            "FROM fe_wf_inst_step WHERE deal_user = #{userId} AND del_flag = 0 ORDER BY receive_time DESC")
    List<InstStepPO> selectTodoByUserId(@Param("userId") String userId);

    /**
     * 查询用户已办步骤
     */
    @Select("SELECT id, step_instance_id, inst_id, proc_id, step_id, step_name, sort_no, " +
            "receive_time, deal_time, deal_user, del_flag " +
            "FROM fe_wf_inst_step WHERE deal_user = #{userId} AND del_flag = 0 ORDER BY deal_time DESC")
    List<InstStepPO> selectDoneByUserId(@Param("userId") String userId);

    /**
     * 根据实例ID和步骤ID查询步骤
     * 用于 FormDataApplicationService
     */
    // fe_wf_inst_step 实际没有 form_data 列（表单值在 fe_wf_instance_draft），
    // 原 SQL 会抛“column form_data does not exist”并被上层吞掉，取表单值恒为空。这里移除该列。
    @Select("SELECT id, step_instance_id, inst_id, proc_id, step_id, step_name, sort_no, " +
            "receive_time, deal_time, deal_user, del_flag " +
            "FROM fe_wf_inst_step WHERE inst_id = #{instId} AND step_id = #{stepId} " +
            "AND (del_flag = 0 OR del_flag IS NULL) ORDER BY sort_no ASC")
    InstStepPO selectByInstIdAndStepId(@Param("instId") String instId, @Param("stepId") String stepId);

    /**
     * 按状态统计步骤数量
     *
     * @param status 状态 (0-待处理, 1-已处理)
     * @return 统计数量
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_step WHERE del_flag = 0 AND " +
            "(CASE WHEN deal_time IS NULL THEN 0 ELSE 1 END) = #{status}")
    long countByStatus(@Param("status") Integer status);

    /**
     * 按办理人统计步骤数量
     *
     * @param dealUser 办理人ID
     * @return 统计数量
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_step WHERE del_flag = 0 AND deal_user = #{dealUser}")
    long countByDealUser(@Param("dealUser") String dealUser);

    /**
     * 根据流程ID和时间范围统计步骤数量
     *
     * @param procId 流程定义ID
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 统计数量
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_step WHERE del_flag = 0 AND proc_id = #{procId} " +
            "AND receive_time >= #{startTime} AND receive_time <= #{endTime}")
    long countByProcIdAndDateRange(@Param("procId") String procId,
                                    @Param("startTime") java.time.LocalDateTime startTime,
                                    @Param("endTime") java.time.LocalDateTime endTime);

    /**
     * 统计用户的待处理步骤数量
     *
     * @param dealUser 办理人ID
     * @return 待处理数量
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_step WHERE del_flag = 0 AND deal_user = #{dealUser} AND deal_time IS NULL")
    long countTodoByDealUser(@Param("dealUser") String dealUser);

    /**
     * 统计用户的已处理步骤数量
     *
     * @param dealUser 办理人ID
     * @return 已处理数量
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_step WHERE del_flag = 0 AND deal_user = #{dealUser} AND deal_time IS NOT NULL")
    long countDoneByDealUser(@Param("dealUser") String dealUser);

    /**
     * 批量查询当前步骤的办理人
     * jiusysSQL：SELECT inst_id, curhandler FROM oa_inst_step WHERE inst_id IN (...) AND is_current=1
     * 
     * 对齐说明：
     * 1. 查询条件：inst_id IN (instIds列表) AND is_current=1（当前步骤标识）
     * 2. 返回字段：inst_id（流程实例ID）、curhandler（当前办理人，多人用逗号分隔）
     * 3. curhandler口径：从步骤表的curhandler字段直接获取，对齐jiusysoa_inst_step.curhandler
     * 4. 性能优化：使用IN查询批量获取，避免N+1查询问题
     * 
     * @param instIds 流程实例ID列表
     * @return 当前步骤列表（包含inst_id和curhandler字段）
     */
    List<InstStepPO> selectCurrentStepsByInstIds(@Param("instIds") List<String> instIds);

    @Update("UPDATE fe_wf_inst_step SET deal_time = CURRENT_TIMESTAMP, deal_user = #{dealUser} " +
            "WHERE inst_id = #{instId} AND step_id = #{stepId} AND deal_time IS NULL")
    int updateDealTime(@Param("instId") String instId,
                       @Param("stepId") String stepId,
                       @Param("dealUser") String dealUser);

    /**
     * 更新「当前办理人」。
     *
     * <p>流程列表/详情的「当前办理人」列取的是 {@code fe_wf_inst_step.deal_user}
     * （见 selectCurrentStepsByInstIds 的 curhandler），委托只改 fe_wf_step_sign_user
     * 时这一列会继续显示原办理人，前端看列表就会以为委托没生效，因此必须同步。
     * deal_user 存的是逗号分隔的用户ID，口径与 SubmitPostProcessService#buildCurhandler 一致。
     */
    @Update("UPDATE fe_wf_inst_step SET deal_user = #{dealUser} " +
            "WHERE inst_id = #{instId} AND step_id = #{stepId} AND deal_time IS NULL " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    int updatePendingCurhandler(@Param("instId") String instId,
                                @Param("stepId") String stepId,
                                @Param("dealUser") String dealUser);

    /**
     * 批量同步 Flowable 历史任务到 inst_step（按实例）
     * 用于 detail 加载时回填"走过哪些步骤"——fe_wf_inst_step 表历史可能漏写。
     */
    @Select("SELECT step_instance_id, step_id, step_name, sort_no, receive_time, deal_time, deal_user " +
            "FROM fe_wf_inst_step WHERE inst_id = #{instId} AND del_flag = 0 ORDER BY sort_no ASC")
    List<InstStepPO> selectByInstIdActive(@Param("instId") String instId);

    /**
     * 新增：批量取每个实例的「最后办理时间」（= 审核结束时间）。
     *
     * <p>为什么不用 fe_wf_inst_info.update_time：实例表没有 end_time 列，update_time 只在
     * updateStatus（改 status）时才会被刷成 CURRENT_TIMESTAMP，退回/挂起等路径并不等于办结时刻，
     * 拿它当结束时间会给出偏早或偏晚的值。步骤表的 deal_time 才是「这一步被审掉了」的事实时间，
     * 取 MAX 即该实例的审核结束时间。
     *
     * <p>过滤条件：deal_time IS NULL 的步骤还没被办理，不参与取最大值；
     * del_flag 软删除的步骤同样不参与（与本 Mapper 其它查询口径一致）。
     *
     * @param instIds 流程实例ID列表
     * @return 每个实例一行（inst_id → last_deal_time）
     */
    @Select("<script>" +
            "SELECT inst_id AS inst_id, MAX(deal_time) AS last_deal_time " +
            "FROM fe_wf_inst_step WHERE inst_id IN " +
            "<foreach collection='instIds' item='instId' open='(' separator=',' close=')'>#{instId}</foreach> " +
            "AND deal_time IS NOT NULL AND (del_flag = 0 OR del_flag IS NULL) GROUP BY inst_id" +
            "</script>")
    List<InstStepEndTimePO> selectLatestDealTimesByInstIds(@Param("instIds") List<String> instIds);

    /**
     * 插入步骤流转记录（如 initNextStepSignUser 内部已用，不重复）
     */
    @Insert("INSERT INTO fe_wf_inst_step(step_instance_id, inst_id, proc_id, step_id, step_name, sort_no, " +
            "receive_time, deal_time, deal_user, del_flag) VALUES(#{stepInstanceId}, #{instId}, #{procId}, " +
            "#{stepId}, #{stepName}, #{sortNo}, #{receiveTime}, #{dealTime}, #{dealUser}, 0) " +
            "ON CONFLICT (step_instance_id) DO NOTHING")
    int insertIfAbsent(InstStepPO po);

    /**
     * 物理删除：根据 instId 删除该实例所有步骤记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_inst_step WHERE inst_id = #{instId}")
    int deleteByInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有步骤记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_inst_step WHERE inst_id IN (SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);
}
