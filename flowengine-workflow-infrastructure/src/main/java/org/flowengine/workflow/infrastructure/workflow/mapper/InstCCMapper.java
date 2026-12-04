package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstCCPO;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程抄送Mapper - 对应 fe_wf_inst_cc 表
 * 
 */
@Mapper
public interface InstCCMapper extends BaseMapper<InstCCPO> {

    /**
     * 实例详情聚合抄送人时必走的方法。原先只有接口声明、无 XML 也无注解，
     * 运行时 MyBatis 报 InvalidBoundStatement，导致 profile 接口整条失败；这里按本文件其余方法的
     * 约定直接写显式列，并沿用「未软删除」口径。
     */
    @Select("SELECT id, inst_id, step_id, step_name, task_id, cc_form_user_id, cc_to_user_id, cc_user_id, " +
            "operator, opinion, cc_time, create_time, read_status, read_time, del_flag " +
            "FROM fe_wf_inst_cc WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY cc_time DESC")
    List<InstCCPO> selectByInstId(@Param("instId") String instId);

    /**
     * fix (#20)：按 (instId, stepId) 查抄送人，用于 resolveCcUser。
     * <p>user_config 配置 ccUser 会调用此接口解析本步骤的抄送人列表。
     * <p>为何不复用 selectByInstIdAndUserId：缺少 stepId 维度会拉全实例抄送，污染解析结果。
     */
    @Select("SELECT id, inst_id, step_id, step_name, task_id, cc_form_user_id, cc_to_user_id, cc_user_id, " +
            "operator, opinion, cc_time, create_time, read_status, read_time, del_flag " +
            "FROM fe_wf_inst_cc WHERE inst_id = #{instId} AND step_id = #{stepId} " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    List<InstCCPO> selectByInstIdAndStepId(@Param("instId") String instId, @Param("stepId") String stepId);

    @Select("SELECT * FROM fe_wf_inst_cc WHERE cc_to_user_id = #{userId} AND (del_flag = 0 OR del_flag IS NULL) " +
            // 20261130-chenweihua：软删除实例的抄送不再展示；实例行缺失的历史数据仍保留
            "AND NOT EXISTS (SELECT 1 FROM fe_wf_inst_info i WHERE i.inst_id = fe_wf_inst_cc.inst_id AND i.delete_status = 1) " +
            "ORDER BY cc_time DESC")
    List<InstCCPO> selectByUserId(@Param("userId") String userId);

    /**
     * 查某用户作为抄送发起人（cc_form_user_id = 我）的全部抄送记录。
     * <p>【我抄送的】列表原本复用 selectByUserId（按接收人查）再用发起人过滤，
     * 两个条件方向相反，实际只能查到「自己抄给自己」的记录，真实抄送出去的全被过滤掉。
     * 这里补一条按发起人查的全量语句，过滤口径与 selectByUserId 对齐（未删除记录、未软删除实例）。
     *
     * 开发时间：2026-12-04
     * 作者：chenweihua
     */
    @Select("SELECT * FROM fe_wf_inst_cc WHERE cc_form_user_id = #{userId} AND (del_flag = 0 OR del_flag IS NULL) " +
            "AND NOT EXISTS (SELECT 1 FROM fe_wf_inst_info i WHERE i.inst_id = fe_wf_inst_cc.inst_id AND i.delete_status = 1) " +
            "ORDER BY cc_time DESC")
    List<InstCCPO> selectByCcFormUserId(@Param("userId") String userId);

    @Select("SELECT * FROM fe_wf_inst_cc WHERE cc_to_user_id = #{userId} AND (read_status = 0 OR read_status IS NULL) AND (del_flag = 0 OR del_flag IS NULL) " +
            "AND NOT EXISTS (SELECT 1 FROM fe_wf_inst_info i WHERE i.inst_id = fe_wf_inst_cc.inst_id AND i.delete_status = 1) " +
            "ORDER BY cc_time DESC")
    List<InstCCPO> selectUnreadByUserId(@Param("userId") String userId);

    int markAsRead(@Param("ccId") Long ccId);

    /**
     * 根据实例ID和用户ID更新已读时间（批量更新所有未读抄送）
     * 对应流程系统 updateInstInfoCcReadTime
     */
    @Update("UPDATE fe_wf_inst_cc SET read_status = 1, read_time = #{readTime} " +
            "WHERE inst_id = #{instId} AND cc_to_user_id = #{userId} AND (del_flag = 0 OR del_flag IS NULL)")
    int updateReadTimeByInstIdAndUserId(@Param("instId") String instId, 
                                        @Param("userId") String userId,
                                        @Param("readTime") LocalDateTime readTime);

    /**
     * 批量标记用户所有抄送为已读
     */
    @Update("UPDATE fe_wf_inst_cc SET read_status = 1, read_time = #{readTime} " +
            "WHERE cc_to_user_id = #{userId} AND (read_status = 0 OR read_status IS NULL) " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    int batchMarkAsReadByUserId(@Param("userId") String userId, 
                                @Param("readTime") LocalDateTime readTime);

    /**
     * 根据抄送ID更新已读时间
     */
    @Update("UPDATE fe_wf_inst_cc SET read_status = 1, read_time = #{readTime} WHERE id = #{ccId}")
    int updateReadTimeByCcId(@Param("ccId") Long ccId, 
                             @Param("readTime") LocalDateTime readTime);

    @Select("SELECT COUNT(*) FROM fe_wf_inst_cc WHERE cc_to_user_id = #{userId}")
    long countCcToUser(@Param("userId") String userId);

    /**
     * 统计某用户作为抄送接收人的记录数（仅统计未删除）。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_cc WHERE cc_to_user_id = #{userId} AND (del_flag = 0 OR del_flag IS NULL)")
    long countCcToUserActive(@Param("userId") String userId);

    /**
     * 统计某用户作为抄送发起人的记录数（仅统计未删除）。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_cc WHERE cc_form_user_id = #{userId} AND (del_flag = 0 OR del_flag IS NULL)")
    long countCcFromUserActive(@Param("userId") String userId);

    @Select("SELECT COUNT(*) FROM fe_wf_inst_cc WHERE cc_form_user_id = #{userId}")
    long countCcFromUser(@Param("userId") String userId);

    @Select("SELECT COUNT(*) FROM fe_wf_inst_cc c WHERE c.cc_to_user_id = #{userId} " +
            "AND (c.read_status = 0 OR c.read_status IS NULL) " +
            // 20261204-chenweihua：被删除的抄送记录不能计入未读角标，否则角标会比列表行数多
            "AND (c.del_flag = 0 OR c.del_flag IS NULL) " +
            // 20261204-chenweihua：自己抄给自己不算未读事项，与 /task/copy 列表口径一致
            "AND (c.cc_form_user_id IS NULL OR c.cc_to_user_id IS NULL OR c.cc_form_user_id <> c.cc_to_user_id) " +
            // 20261130-chenweihua：未读角标不能把软删除实例算进去
            "AND NOT EXISTS (SELECT 1 FROM fe_wf_inst_info i WHERE i.inst_id = c.inst_id AND i.delete_status = 1)")
    long countUnreadByCcUserId(@Param("userId") String userId);

    /**
     * 统计我抄送出去、但接收人尚未阅读的抄送记录数。
     * 用于【我抄送的】tab 右上角角标：某条抄送被接收人读过（read_status=1）后即不再计入。
     * <p>过滤条件与 {@link #countUnreadByCcUserId} 对称，只把维度从 cc_to_user_id 换成 cc_form_user_id；
     * 软删除实例同样不计入，避免列表里看不到的实例仍然顶着角标。
     *
     * 开发时间：2026-12-04
     * 作者：chenweihua
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_cc c WHERE c.cc_form_user_id = #{userId} " +
            "AND (c.read_status = 0 OR c.read_status IS NULL) " +
            "AND (c.del_flag = 0 OR c.del_flag IS NULL) " +
            // 20261204-chenweihua：自己抄给自己不算「我抄送给别人」，与列表口径一致
            "AND (c.cc_to_user_id IS NULL OR c.cc_form_user_id <> c.cc_to_user_id) " +
            "AND NOT EXISTS (SELECT 1 FROM fe_wf_inst_info i WHERE i.inst_id = c.inst_id AND i.delete_status = 1)")
    long countUnreadByCcFormUserId(@Param("userId") String userId);

    /**
     * 抄送给我的、对应流程仍在运行中的实例数。
     * 用于【抄送我的】tab 右上角显示"运行中"角标。
     * <p>关联 fe_wf_inst_info，过滤 status NOT IN (3, 9, 99)（流程未结束）。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_cc c " +
            "JOIN fe_wf_inst_info i ON i.inst_id = c.inst_id " +
            "WHERE c.cc_to_user_id = #{userId} " +
            "  AND (c.del_flag = 0 OR c.del_flag IS NULL) " +
            "  AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            // 20261130-chenweihua：软删除实例不得计入抄送列表与角标
            "  AND (i.delete_status = 0 OR i.delete_status IS NULL) " +
            "  AND i.status NOT IN (3, 9, 99)")
    long countCcToUserRunning(@Param("userId") String userId);

    /**
     * 抄送给我的、对应流程 status===1（进行中）的实例数。
     * 等价于 /task/copy（抄送我的）列表里 status===1 的行数。
     * <p>与 countCcToUserRunning 的差别：后者含挂起（status=2），本方法精确 status=1。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_cc c " +
            "JOIN fe_wf_inst_info i ON i.inst_id = c.inst_id " +
            "WHERE c.cc_to_user_id = #{userId} " +
            "  AND (c.del_flag = 0 OR c.del_flag IS NULL) " +
            "  AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            // 20261130-chenweihua：软删除实例不得计入抄送列表与角标
            "  AND (i.delete_status = 0 OR i.delete_status IS NULL) " +
            "  AND i.status = 1")
    long countCcToUserRunningStatus1(@Param("userId") String userId);

    /**
     * 我发起的抄送、对应流程仍在运行中的实例数。
     * 用于【我抄送的】tab 右上角显示"运行中"角标。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_cc c " +
            "JOIN fe_wf_inst_info i ON i.inst_id = c.inst_id " +
            "WHERE c.cc_form_user_id = #{userId} " +
            "  AND (c.del_flag = 0 OR c.del_flag IS NULL) " +
            "  AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            // 20261130-chenweihua：软删除实例不得计入抄送列表与角标
            "  AND (i.delete_status = 0 OR i.delete_status IS NULL) " +
            "  AND i.status NOT IN (3, 9, 99)")
    long countCcFromUserRunning(@Param("userId") String userId);

    /**
     * 我发起的抄送、对应流程 status===1（进行中）的实例数。
     * 等价于 /task/my-sent-cc（我抄送的）列表里 status===1 的行数。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_cc c " +
            "JOIN fe_wf_inst_info i ON i.inst_id = c.inst_id " +
            "WHERE c.cc_form_user_id = #{userId} " +
            "  AND (c.del_flag = 0 OR c.del_flag IS NULL) " +
            "  AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            // 20261130-chenweihua：软删除实例不得计入抄送列表与角标
            "  AND (i.delete_status = 0 OR i.delete_status IS NULL) " +
            "  AND i.status = 1")
    long countCcFromUserRunningStatus1(@Param("userId") String userId);

    /**
     * 按模型与时间范围统计抄送阅读量（process-app 首页统计用）。
     */
    @Select("""
            SELECT COUNT(*)
            FROM fe_wf_inst_cc c
            INNER JOIN fe_wf_inst_info i ON c.inst_id = i.inst_id
            WHERE i.modelid = #{modelId}
              AND c.cc_time >= #{start}
              AND c.cc_time < #{end}
              AND (c.del_flag = 0 OR c.del_flag IS NULL)
              AND (i.del_flag = 0 OR i.del_flag IS NULL)
              AND i.delete_status = 0
            """)
    long countByModelIdAndCcTimeRange(@Param("modelId") String modelId,
                                      @Param("start") LocalDateTime start,
                                      @Param("end") LocalDateTime end);

    /**
     * 批量去重：一次取回「该实例下已抄送过的目标用户」。
     * 与 {@link #countByInstIdAndUserId} 用同一套过滤条件，保证把循环里的逐条 COUNT 换成批量后语义不变。
     * IN 项走 #{id} 预编译；调用方负责分批，避免 IN 列表过长。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    @Select("<script>" +
            "SELECT cc_to_user_id FROM fe_wf_inst_cc WHERE inst_id = #{instId} AND cc_to_user_id IN " +
            "<foreach collection='userIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "AND (del_flag = 0 OR del_flag IS NULL)" +
            "</script>")
    List<String> selectCcToUserIds(@Param("instId") String instId, @Param("userIds") List<String> userIds);

    /**
     * 根据实例ID和用户ID查询抄送记录
     * 用于 SendMsgApplicationService
     */
    @Select("SELECT id, inst_id, step_id, step_name, task_id, cc_form_user_id, cc_to_user_id, cc_user_id, " +
            "operator, opinion, cc_time, create_time, read_status, read_time, del_flag " +
            "FROM fe_wf_inst_cc WHERE inst_id = #{instId} AND cc_to_user_id = #{userId} " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    List<InstCCPO> selectByInstIdAndUserId(@Param("instId") String instId, @Param("userId") String userId);

    /**
     * 检查是否存在相同的抄送记录（去重）
     * 同一实例、同一用户只允许一条抄送记录
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_cc WHERE inst_id = #{instId} AND cc_to_user_id = #{userId} " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    int countByInstIdAndUserId(@Param("instId") String instId, @Param("userId") String userId);

    /**
     * 分页查询用户抄送记录（关联实例表获取流程信息）
     */
    @Select("""
            SELECT c.id, c.inst_id, c.step_id, c.step_name, c.task_id, c.cc_form_user_id,
                   c.cc_to_user_id, c.cc_user_id, c.operator, c.opinion, c.cc_time,
                   c.create_time, c.read_status, c.read_time, c.del_flag,
                   i.proc_name, i.title, i.starter_id, i.starter_name, i.urgency
            FROM fe_wf_inst_cc c
            LEFT JOIN fe_wf_inst_info i ON c.inst_id = i.inst_id
            WHERE c.cc_to_user_id = #{userId} AND (c.del_flag = 0 OR c.del_flag IS NULL)
              AND (i.inst_id IS NULL OR (i.delete_status = 0 OR i.delete_status IS NULL))
            ORDER BY c.cc_time DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<InstCCPO> selectByUserIdWithPage(@Param("userId") String userId,
                                          @Param("limit") int limit,
                                          @Param("offset") int offset);

    /**
     * 分页查询我抄送的记录（关联实例表获取流程信息）
     * 用户作为抄送发起人的记录
     */
    @Select("""
            SELECT c.id, c.inst_id, c.step_id, c.step_name, c.task_id, c.cc_form_user_id,
                   c.cc_to_user_id, c.cc_user_id, c.operator, c.opinion, c.cc_time,
                   c.create_time, c.read_status, c.read_time, c.del_flag,
                   i.proc_name, i.title, i.starter_id, i.starter_name, i.urgency
            FROM fe_wf_inst_cc c
            LEFT JOIN fe_wf_inst_info i ON c.inst_id = i.inst_id
            WHERE c.cc_form_user_id = #{userId} AND (c.del_flag = 0 OR c.del_flag IS NULL)
              AND (i.inst_id IS NULL OR (i.delete_status = 0 OR i.delete_status IS NULL))
            ORDER BY c.cc_time DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<InstCCPO> selectByCcFormUserIdWithPage(@Param("userId") String userId,
                                                @Param("limit") int limit,
                                                @Param("offset") int offset);

    /**
     * 统计用户抄送总数
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_cc WHERE cc_to_user_id = #{userId} " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    long countByUserId(@Param("userId") String userId);

    /**
     * 根据抄送ID查询（指定字段）
     */
    @Select("SELECT id, inst_id, step_id, step_name, task_id, cc_form_user_id, cc_to_user_id, " +
            "cc_user_id, operator, opinion, cc_time, create_time, read_status, read_time, del_flag " +
            "FROM fe_wf_inst_cc WHERE id = #{ccId} AND (del_flag = 0 OR del_flag IS NULL)")
    InstCCPO selectByCcId(@Param("ccId") Long ccId);

    /**
     * 逻辑删除抄送记录
     */
    @Update("UPDATE fe_wf_inst_cc SET del_flag = 1 WHERE id = #{ccId}")
    int deleteByCcId(@Param("ccId") Long ccId);

    /**
     * 物理删除：根据 instId 删除该实例所有抄送记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_inst_cc WHERE inst_id = #{instId}")
    int deleteByInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有抄送记录（用于彻底删除级联清理）
     * 需先通过 fe_wf_inst_info WHERE proc_key 查出 instId 列表，再批量清理
     */
    @Delete("DELETE FROM fe_wf_inst_cc WHERE inst_id IN (SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);
}
