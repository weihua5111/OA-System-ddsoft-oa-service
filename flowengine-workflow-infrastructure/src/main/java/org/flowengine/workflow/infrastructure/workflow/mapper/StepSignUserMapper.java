package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import java.util.List;

/**
 * 步骤签字用户Mapper - 对应 fe_wf_step_sign_user 表
 */
@Mapper
public interface StepSignUserMapper extends BaseMapper<StepSignUserPO> {

    /**
     * 20260723-补：根据 taskId 查询 step_sign_user 单条记录。
     * 早期版本(改 mapper 之前)这里只写了接口声明没写 @Select 注解/没 XML，
     * 导致 MyBatis 启动时找不到 SQL → getNextSteps/complete 接口报 BindingException。
     * 这里补全注解。
     */
    @Select("SELECT id, step_sign_user_id, inst_id, proc_key, step_id, user_id, user_type, sort_no, deal_status, " +
            "create_time, read_time, deal_time, show_status, jump_status, temp_status, transfer_status, " +
            "task_id, del_flag, urge_num FROM fe_wf_step_sign_user " +
            "WHERE task_id = #{taskId} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY id ASC LIMIT 1")
    StepSignUserPO selectByTaskId(@Param("taskId") String taskId);

    /**
     * 查询用户的待办签字列表。
     * <p>
     * 20260723-业务变更：同人作为主办人(user_type=1)+经办人(user_type=2)在 fe_wf_step_sign_user
     * 表里会写 2 行（见 WorkflowStartStepApplicationService 的同人双写逻辑）。
     * 这里查询时要按 (inst_id, step_id, user_id) 去重，避免同人同一流程同一节点重复展示。
     * <p>
     * 用窗口函数 row_number() 而不用 GROUP BY，是因为 GROUP BY 不能直接选非聚合列；
     * row_number 在 PostgreSQL/MySQL 8.0+ 都支持，保留全部非聚合字段。
     */
    @Select("SELECT * FROM ( " +
            "  SELECT id, step_sign_user_id, inst_id, proc_key, step_id, user_id, user_type, sort_no, deal_status, " +
            "         create_time, read_time, deal_time, show_status, jump_status, temp_status, transfer_status, " +
            "         task_id, del_flag, " +
            "         ROW_NUMBER() OVER (PARTITION BY inst_id, step_id, user_id ORDER BY id ASC) AS rn " +
            "  FROM fe_wf_step_sign_user " +
            "  WHERE user_id = #{userId} AND deal_status = 0 AND (del_flag = 0 OR del_flag IS NULL) " +
            ") t WHERE rn = 1")
    List<StepSignUserPO> selectByUserId(@Param("userId") String userId);

    /**
     * 20260801-性能优化：待办计数（避免前端为拿 badge 数字拉全量列表）。
     * SQL 与 selectByUserId 一致（GROUP BY 去重），只取 COUNT(*) 而不拿字段。
     */
    @Select("SELECT COUNT(*) FROM ( " +
            "  SELECT 1 FROM fe_wf_step_sign_user " +
            "  WHERE user_id = #{userId} AND deal_status = 0 AND (del_flag = 0 OR del_flag IS NULL) " +
            "  GROUP BY inst_id, step_id, user_id " +
            ") t")
    long countTodoByUserId(@Param("userId") String userId);
    /**
     * 20260723-业务变更：同人双写后的同人去重。
     *
     * 20260801-业务规则变更：增加 `del_flag=0` 过滤。原因：
     *   1. 历史脏数据场景：流程被"软删除"（管理员在删除接口走的是 fe_wf_inst_step.fe_wf_inst_info.del_flag=1，
     *      但 fe_wf_step_sign_user 也会被级联清理为 del_flag=1）。
     *   2. 用户在"我已办理" / "全部" tab 仍能看到该流程（因为 selectDoneByUserId 不查 del_flag），
     *      此时前端 isCurrentUserHandler() 拿到的 approvalUserId 恰好是 admin 自己，
     *      → 错误地渲染出【办理 / 加签 / 委托】按钮，误点会报"你不是当前任务办理人"。
     *   3. 修复方案：与 selectByUserId（待办）保持一致，加 `del_flag=0` 过滤。
     */
    @Select("SELECT * FROM ( " +
            "  SELECT id, step_sign_user_id, inst_id, proc_key, step_id, user_id, user_type, sort_no, deal_status, " +
            "         create_time, read_time, deal_time, show_status, jump_status, temp_status, transfer_status, " +
            "         task_id, del_flag, " +
            "         ROW_NUMBER() OVER (PARTITION BY inst_id, step_id, user_id ORDER BY id DESC) AS rn " +
            "  FROM fe_wf_step_sign_user " +
            "  WHERE user_id = #{userId} AND deal_status = 1 AND (del_flag = 0 OR del_flag IS NULL) " +
            ") t WHERE rn = 1 " +
            "ORDER BY deal_time DESC LIMIT #{limit} OFFSET #{offset}")
    List<StepSignUserPO> selectDoneByUserId(@Param("userId") String userId,
                                            @Param("offset") Integer offset,
                                            @Param("limit") Integer limit);

    @Select("SELECT id, step_sign_user_id, inst_id, proc_key, step_id, user_id, user_type, sort_no, deal_status, " +
            "create_time, read_time, deal_time, show_status, jump_status, temp_status, transfer_status, " +
            "task_id, del_flag FROM fe_wf_step_sign_user " +
            "WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL)")
    List<StepSignUserPO> selectByInstId(@Param("instId") String instId);

    @Select("SELECT id, step_sign_user_id, inst_id, proc_key, step_id, user_id, user_type, sort_no, deal_status, " +
            "create_time, read_time, deal_time, show_status, jump_status, temp_status, transfer_status, " +
            "task_id, del_flag FROM fe_wf_step_sign_user " +
            "WHERE step_id = #{stepId} AND (del_flag = 0 OR del_flag IS NULL)")
    List<StepSignUserPO> selectByStepId(@Param("stepId") String stepId);

    int updateDealStatus(@Param("taskId") String taskId, @Param("userId") String userId, @Param("dealStatus") Integer dealStatus);

    // ==================== 已办接口====================

    /**
     * 统计用户已办数量
     * 20260801-业务规则变更：与 selectDoneByUserId 同步过滤 del_flag=0，
     * 否则计数会比列表多（前端 badge 数字与表格行数对不上）。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_step_sign_user WHERE user_id = #{userId} AND deal_status = 1 AND (del_flag = 0 OR del_flag IS NULL)")
    long countDoneByUserId(@Param("userId") String userId);

    /**
     * 20260804-新增：我已办理中、对应流程 status===1（进行中）的实例数。
     * 等价于 /task/done 列表里 status===1 的行数。
     * <p>与 countDoneByUserId 的差别：后者含 status=3/9/99（已结束流程），本方法精确 status=1。
     * <p>用 DISTINCT 去重：同人同一实例可能有 deal_status=1 的多条记录（多次会签等）。
     */
    @Select("SELECT COUNT(DISTINCT s.inst_id) FROM fe_wf_step_sign_user s " +
            "JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id " +
            "WHERE s.user_id = #{userId} " +
            "  AND s.deal_status = 1 " +
            "  AND (s.del_flag = 0 OR s.del_flag IS NULL) " +
            "  AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            "  AND i.status = 1")
    long countDoneByUserIdStatus1(@Param("userId") String userId);

    /**
     * 插入步骤签字用户
     */
    int insertStepSignUser(@Param("po") StepSignUserPO po);

    /**
     * 删除步骤签字用户
     */
    int deleteByTaskIdAndUserId(@Param("taskId") String taskId, @Param("userId") String userId);

    /**
     * 更新签字状态
     * <p>20261015-chenweihua：补 deal_status=0 前置条件，转为 CAS。
     * 为什么：并发重复提交时两次请求会命中同一条待办，没有前置条件时后写覆盖先写，
     * 调用方拿到的影响行数也无法区分「本次真的把待办转成已办」与「它本来就是已办」。
     * 唯一调用方 TaskExecutionService:156 恒传 dealStatus=1（未办→已办），加条件不改变其语义。
     */
    @Update("UPDATE fe_wf_step_sign_user SET deal_status = #{dealStatus}, deal_time = CURRENT_TIMESTAMP " +
            "WHERE task_id = #{taskId} AND user_id = #{userId} AND deal_status = 0")
    int updateByTaskIdAndUserId(@Param("taskId") String taskId, @Param("userId") String userId, @Param("dealStatus") Integer dealStatus);

    /**
     * 20261015-chenweihua：仅查询「未办」待办，供提交后处理的幂等守卫使用。
     * <p>为什么单独一个方法而不改 {@code selectByInstIdAndStepId}：后者有 7 个调用方
     * （TaskSignService / ProcessRejectApplicationService / SysRoleFacadeAdapter 等）需要已办记录，
     * 一旦加 deal_status 过滤会连带改变它们的语义。
     * <p>守卫必须只看未办：流程被驳回或循环回退到同一 step_id 时，历史已办记录会让守卫
     * 误判为「本步骤已有待办」而跳过创建，步骤将无人可办，流程永久挂起。
     */
    @Select("SELECT id, step_sign_user_id, inst_id, proc_key, step_id, user_id, user_type, sort_no, deal_status, " +
            "create_time, read_time, deal_time, show_status, jump_status, temp_status, transfer_status, " +
            "task_id, del_flag FROM fe_wf_step_sign_user " +
            "WHERE inst_id = #{instId} AND step_id = #{stepId} AND deal_status = 0 " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    List<StepSignUserPO> selectPendingByInstIdAndStepId(@Param("instId") String instId, @Param("stepId") String stepId);

    /**
     * 20261015-chenweihua：待办插入，遇并发重复直接跳过而不抛异常。
     * <p>为什么需要它：fe_wf_step_sign_user 上有部分唯一索引
     * uk_sign_inst_step_user_type (inst_id, step_id, user_id, user_type) WHERE del_flag = 0，
     * 会签场景下两个办理人同时提交会撞唯一约束。普通 insert 抛 DuplicateKeyException 后，
     * PostgreSQL 会把整个事务置为 aborted，后续所有语句连带失败，
     * 表现为与真实根因无关的 "current transaction is aborted"，
     * 且若上层把该异常 catch 掉，会退化成「审批人待办静默丢失」。
     * <p>ON CONFLICT DO NOTHING 不产生错误，因此不污染事务，是并发下的正确写法。
     * <p>id 不在列中：表上 id 有 nextval 序列默认值，由数据库生成即可。
     * 返回 0 表示该待办已存在（并发重复），属预期结果。
     */
    @Insert("INSERT INTO fe_wf_step_sign_user (" +
            "step_sign_user_id, inst_id, step_id, user_id, user_type, sort_no, deal_status, " +
            "create_time, show_status, jump_status, temp_status, transfer_status, task_id, del_flag, " +
            "proc_version, model_id" +
            ") VALUES (" +
            "#{po.stepSignUserId}, #{po.instId}, #{po.stepId}, #{po.userId}, #{po.userType}, #{po.sortNo}, " +
            "#{po.dealStatus}, #{po.createTime}, #{po.showStatus}, #{po.jumpStatus}, #{po.tempStatus}, " +
            "#{po.transferStatus}, #{po.taskId}, #{po.delFlag}, #{po.procVersion}, #{po.modelId}" +
            ") ON CONFLICT (inst_id, step_id, user_id, user_type) WHERE del_flag = 0 DO NOTHING")
    int insertIgnore(@Param("po") StepSignUserPO po);

    /**
     * 分页查询用户待办签字
     */
    @Select("SELECT id, step_sign_user_id, inst_id, step_id, user_id, user_type, sort_no, deal_status, " +
            "create_time, read_time, deal_time, show_status, jump_status, temp_status, transfer_status, " +
            "task_id, del_flag FROM fe_wf_step_sign_user WHERE user_id = #{userId} AND deal_status = 0 " +
            "AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC LIMIT #{limit} OFFSET #{offset}")
    List<StepSignUserPO> selectTodoByUserIdPage(@Param("userId") String userId,
                                                @Param("offset") int offset,
                                                @Param("limit") int limit);

    // countTodoByUserId 已在第 56 行用 GROUP BY 去重版本实现(20260801-性能优化),
    // 这里不再重复, 避免 "已在接口中定义" 错误。

    /**
     * 根据流程实例ID和步骤ID查询签字用户
     * 用于 UserResolveDomainService 和 ConditionUserDomainService
     */
    @Select("SELECT id, step_sign_user_id, inst_id, proc_key, step_id, user_id, user_type, sort_no, deal_status, " +
            "create_time, read_time, deal_time, show_status, jump_status, temp_status, transfer_status, " +
            "task_id, del_flag FROM fe_wf_step_sign_user " +
            "WHERE inst_id = #{instId} AND step_id = #{stepId} AND (del_flag = 0 OR del_flag IS NULL)")
    List<StepSignUserPO> selectByInstIdAndStepId(@Param("instId") String instId, @Param("stepId") String stepId);

    /**
     * 20260805-P0-fix (#20)：按 (instId, stepId, userType) 精确查询。
     * <p>用于 resolveStepSignUser 区分主办人 (user_type=1) 与经办人 (user_type=2)。
     * <p>为何不在 selectByInstIdAndStepId 内加 if 分支：user_type 多值场景下需要可重用，
     * 单独一个方法更清晰，也避免 MyBatis 注解 SQL 拼接的复杂性。
     */
    @Select("SELECT id, step_sign_user_id, inst_id, proc_key, step_id, user_id, user_type, sort_no, deal_status, " +
            "create_time, read_time, deal_time, show_status, jump_status, temp_status, transfer_status, " +
            "task_id, del_flag FROM fe_wf_step_sign_user " +
            "WHERE inst_id = #{instId} AND step_id = #{stepId} AND user_type = #{userType} " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    List<StepSignUserPO> selectByInstIdAndStepIdAndUserType(@Param("instId") String instId,
                                                            @Param("stepId") String stepId,
                                                            @Param("userType") Integer userType);

    /**
     * 根据流程实例ID和待办人ID查询签字用户
     * 用于催办功能
     */
    @Select("SELECT id, step_sign_user_id, inst_id, proc_key, step_id, user_id, user_type, sort_no, deal_status, " +
            "create_time, read_time, deal_time, show_status, jump_status, temp_status, transfer_status, " +
            "task_id, del_flag FROM fe_wf_step_sign_user " +
            "WHERE inst_id = #{instId} AND user_id = #{userId} AND deal_status = 0 AND (del_flag = 0 OR del_flag IS NULL)")
    StepSignUserPO selectPendingByInstIdAndUserId(@Param("instId") String instId, @Param("userId") String userId);

    /**
     * 更新催办次数
     * 用于催办功能
     * <p>20261018-chenweihua（N3-11）：原 WHERE 仅 inst_id + user_id，会把已办理（deal_status=1）、
     * 软删除（del_flag=1）的历史行也一并 +1，催办次数被摊到错误的行上。
     * 与 selectPendingByInstIdAndUserId 的待办口径对齐，只命中未办理且未软删的行。
     */
    @Update("UPDATE fe_wf_step_sign_user SET urge_num = COALESCE(urge_num, 0) + 1 " +
            "WHERE inst_id = #{instId} AND user_id = #{userId} " +
            "AND deal_status = 0 AND (del_flag = 0 OR del_flag IS NULL)")
    int incrementUrgeNum(@Param("instId") String instId, @Param("userId") String userId);

    /**
     * 批量更新催办次数
     */
    @Update("<script>" +
            "UPDATE fe_wf_step_sign_user SET urge_num = COALESCE(urge_num, 0) + 1 " +
            "WHERE inst_id = #{instId} AND user_id IN " +
            "<foreach collection='userIds' item='userId' open='(' separator=',' close=')'>" +
            "#{userId}" +
            "</foreach>" +
            "</script>")
    int batchIncrementUrgeNum(@Param("instId") String instId, @Param("userIds") List<String> userIds);

    /**
     * 获取用户在实例中被催办的总次数
     */
    @Select("SELECT COALESCE(SUM(urge_num), 0) FROM fe_wf_step_sign_user " +
            "WHERE inst_id = #{instId} AND user_id = #{userId} AND (del_flag = 0 OR del_flag IS NULL)")
    int sumUrgeNumByInstIdAndUserId(@Param("instId") String instId, @Param("userId") String userId);

    /**
     * 物理删除：根据 instId 删除该实例所有签字用户记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_step_sign_user WHERE inst_id = #{instId}")
    int deleteByInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有签字用户记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_step_sign_user WHERE inst_id IN (SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);
}
