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
     * 根据 taskId 查询 step_sign_user 单条记录。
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
     * D1/D3 修复配套——按 taskId 查询该任务的全部办理人行。
     * 多人办理同一步骤（会签）时 fe_wf_step_sign_user 有多行（主办 user_type=1 + 经办 user_type=2），
     * selectByTaskId 只取 id 最小的一行，仅够"取任务元信息"用；授权校验与会签门槛判定
     * 必须基于全量行，故新增本方法。按 sort_no 排序供顺序/逆序会签按序判定。
     */
    @Select("SELECT id, step_sign_user_id, inst_id, proc_key, step_id, user_id, user_type, sort_no, deal_status, " +
            "create_time, read_time, deal_time, show_status, jump_status, temp_status, transfer_status, " +
            "task_id, del_flag, urge_num FROM fe_wf_step_sign_user " +
            "WHERE task_id = #{taskId} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY sort_no ASC, id ASC")
    List<StepSignUserPO> selectAllByTaskId(@Param("taskId") String taskId);

    /**
     * 查询用户的待办签字列表。
     * <p>
     * 同人作为主办人(user_type=1)+经办人(user_type=2)在 fe_wf_step_sign_user
     * 表里会写 2 行（见 WorkflowStartStepApplicationService 的同人双写逻辑）。
     * 这里查询时要按 (inst_id, step_id, user_id) 去重，避免同人同一流程同一节点重复展示。
     * <p>
     * 用窗口函数 row_number() 而不用 GROUP BY，是因为 GROUP BY 不能直接选非聚合列；
     * row_number 在 PostgreSQL/MySQL 8.0+ 都支持，保留全部非聚合字段。
     */
    // 待办只保留"流程仍停在用户任务步骤"的记录。
    // 规则：流程处于开始/结束（含撤回=0、结束=9）或冻结（hold_up_status=1）时不应再有待办。
    // 历史实现只按 deal_status=0 查，终止/撤回的流程会残留待办，与业务语义不符。
    // LEFT JOIN + i.inst_id IS NULL 的兜底：实例行缺失属于历史脏数据，宁可展示也不静默吞掉。
    @Select("SELECT * FROM ( " +
            "  SELECT s.id, s.step_sign_user_id, s.inst_id, s.proc_key, s.step_id, s.user_id, s.user_type, s.sort_no, s.deal_status, " +
            "         s.create_time, s.read_time, s.deal_time, s.show_status, s.jump_status, s.temp_status, s.transfer_status, " +
            "         s.task_id, s.del_flag, " +
            "         ROW_NUMBER() OVER (PARTITION BY s.inst_id, s.step_id, s.user_id ORDER BY s.id ASC) AS rn " +
            "  FROM fe_wf_step_sign_user s " +
            "  LEFT JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id " +
            "  WHERE s.user_id = #{userId} AND s.deal_status = 0 AND (s.del_flag = 0 OR s.del_flag IS NULL) " +
            "    AND (i.inst_id IS NULL OR ( " +
            "         (i.status IS NULL OR i.status NOT IN (0, 3, 9)) " +
            "         AND (i.hold_up_status = 0 OR i.hold_up_status IS NULL) " +
            "         AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            "         AND (i.delete_status = 0 OR i.delete_status IS NULL))) " +
            ") t WHERE rn = 1")
    List<StepSignUserPO> selectByUserId(@Param("userId") String userId);

    /**
     * 待办计数（避免前端为拿 badge 数字拉全量列表）。
     * SQL 与 selectByUserId 一致（GROUP BY 去重），只取 COUNT(*) 而不拿字段。
     */
    @Select("SELECT COUNT(*) FROM ( " +
            "  SELECT 1 FROM fe_wf_step_sign_user s " +
            "  LEFT JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id " +
            "  WHERE s.user_id = #{userId} AND s.deal_status = 0 AND (s.del_flag = 0 OR s.del_flag IS NULL) " +
            "    AND (i.inst_id IS NULL OR ( " +
            "         (i.status IS NULL OR i.status NOT IN (0, 3, 9)) " +
            "         AND (i.hold_up_status = 0 OR i.hold_up_status IS NULL) " +
            "         AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            "         AND (i.delete_status = 0 OR i.delete_status IS NULL))) " +
            "  GROUP BY s.inst_id, s.step_id, s.user_id " +
            ") t")
    long countTodoByUserId(@Param("userId") String userId);
    /**
     * 同人双写后的同人去重。
     *
     * 增加 del_flag=0 过滤。原因：
     *   1. 历史脏数据场景：流程被"软删除"（管理员在删除接口走的是 fe_wf_inst_step.fe_wf_inst_info.del_flag=1，
     *      但 fe_wf_step_sign_user 也会被级联清理为 del_flag=1）。
     *   2. 用户在"我已办理" / "全部" tab 仍能看到该流程（因为 selectDoneByUserId 不查 del_flag），
     *      此时前端 isCurrentUserHandler() 拿到的 approvalUserId 恰好是 admin 自己，
     *      → 错误地渲染出【办理 / 加签 / 委托】按钮，误点会报"你不是当前任务办理人"。
     *   3. 修复方案：与 selectByUserId（待办）保持一致，加 del_flag=0 过滤。
     */
    @Select("SELECT inst_id, step_id, user_id, user_type, deal_status, task_id, create_time, read_time, deal_time " +
            "FROM ( " +
            // ① 本人办理过的记录（保持原有"同实例同步骤同人只保留一条"的去重口径）
            "  SELECT u.inst_id, u.step_id, u.user_id, u.user_type, u.deal_status, u.task_id, " +
            "         u.create_time, u.read_time, u.deal_time, u.sort_time " +
            "  FROM ( " +
            "    SELECT s.inst_id, s.step_id, s.user_id, s.user_type, s.deal_status, s.task_id, " +
            "           s.create_time, s.read_time, s.deal_time, " +
            "           COALESCE(s.deal_time, s.create_time) AS sort_time, " +
            "           ROW_NUMBER() OVER (PARTITION BY s.inst_id, s.step_id, s.user_id ORDER BY s.id DESC) AS rn " +
            "    FROM fe_wf_step_sign_user s " +
            "    LEFT JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id " +
            // 20261130-chenweihua：软删除实例不能出现在已办列表，计数同步过滤
            "    WHERE s.user_id = #{userId} AND s.deal_status = 1 AND (s.del_flag = 0 OR s.del_flag IS NULL) " +
            "      AND (i.inst_id IS NULL OR (i.delete_status = 0 OR i.delete_status IS NULL)) " +
            "  ) u WHERE u.rn = 1 " +
            "  UNION ALL " +
            // ② ：本人发起过的流程也应在【我已办理】中可见，
            //    即使他从没办理过任何步骤（例如接口/定时任务发起、发起人不在审批人里）。
            //    用任务主键/当前步骤/发起时间合成一条与 step_sign_user 同构的记录，
            //    NOT EXISTS 保证已办理过的实例不会被重复补一条。
            "  SELECT i.inst_id, i.current_step_id, i.starter, 1, 1, i.taskid, " +
            "         i.create_time, NULL::timestamp, i.create_time, i.create_time " +
            "  FROM fe_wf_inst_info i " +
            "  WHERE i.starter = #{userId} " +
            "    AND NOT EXISTS ( " +
            "      SELECT 1 FROM fe_wf_step_sign_user s2 " +
            "      WHERE s2.inst_id = i.inst_id AND s2.user_id = #{userId} " +
            "        AND s2.deal_status = 1 AND (s2.del_flag = 0 OR s2.del_flag IS NULL) " +
            "    ) " +
            ") t " +
            "ORDER BY t.sort_time DESC NULLS LAST, t.task_id DESC LIMIT #{limit} OFFSET #{offset}")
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

    /**
     * 记录「首次打开详情」的阅读时间。
     *
     * <p>只更新当前用户在该实例该步骤上的待办行，且仅在 read_time 为空时写入，
     * 因此重复打开详情不会刷新时间，符合「第一次打开」的业务语义。
     * 没有匹配行（用户不是该步骤办理人、或已办理完）时影响行数为 0，属正常情况。
     */
    @Update("UPDATE fe_wf_step_sign_user SET read_time = CURRENT_TIMESTAMP " +
            "WHERE inst_id = #{instId} AND step_id = #{stepId} AND user_id = #{userId} " +
            "AND read_time IS NULL AND deal_time IS NULL AND (del_flag = 0 OR del_flag IS NULL)")
    int markRead(@Param("instId") String instId, @Param("stepId") String stepId, @Param("userId") String userId);

    int updateDealStatus(@Param("taskId") String taskId, @Param("userId") String userId, @Param("dealStatus") Integer dealStatus);

    // ==================== 已办接口====================

    /**
     * 统计用户已办数量
     * 与 selectDoneByUserId 同步过滤 del_flag=0，
     * 否则计数会比列表多（前端 badge 数字与表格行数对不上）。
     * 口径与列表同步为「办理过 ∪ 本人发起过」，
     * 已办理部分按 (inst_id, step_id, user_id) 去重，保证 total 与列表行数一致。
     */
    @Select("SELECT COUNT(*) FROM ( " +
            "  SELECT s.inst_id, s.step_id, s.user_id FROM fe_wf_step_sign_user s " +
            "  LEFT JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id " +
            // 20261130-chenweihua：计数口径必须与 selectDoneByUserId 同步，软删除实例不计入已办角标
            "  WHERE s.user_id = #{userId} AND s.deal_status = 1 AND (s.del_flag = 0 OR s.del_flag IS NULL) " +
            "    AND (i.inst_id IS NULL OR (i.delete_status = 0 OR i.delete_status IS NULL)) " +
            "  GROUP BY s.inst_id, s.step_id, s.user_id " +
            "  UNION ALL " +
            "  SELECT i.inst_id, i.current_step_id, i.starter FROM fe_wf_inst_info i " +
            "  WHERE i.starter = #{userId} " +
            // 20261130-chenweihua：本人发起分支同样要排除软删除实例，否则列表 0 行但角标仍计数
            "    AND (i.delete_status = 0 OR i.delete_status IS NULL) " +
            "    AND NOT EXISTS ( " +
            "      SELECT 1 FROM fe_wf_step_sign_user s2 " +
            "      WHERE s2.inst_id = i.inst_id AND s2.user_id = #{userId} " +
            "        AND s2.deal_status = 1 AND (s2.del_flag = 0 OR s2.del_flag IS NULL) " +
            "    ) " +
            ") t")
    long countDoneByUserId(@Param("userId") String userId);

    /**
     * 我已办理中、对应流程 status===1（进行中）的实例数。
     * 等价于 /task/done 列表里 status===1 的行数。
     * <p>与 countDoneByUserId 的差别：后者含 status=3/9/99（已结束流程），本方法精确 status=1。
     * <p>用 DISTINCT 去重：同人同一实例可能有 deal_status=1 的多条记录（多次会签等）。
     * <p>：与已办列表口径同步，把「本人发起过」的实例也计入运行中角标，
     * 否则「我已办理」列表有数据、角标却是 0。
     */
    @Select("SELECT COUNT(DISTINCT x.inst_id) FROM ( " +
            "  SELECT s.inst_id FROM fe_wf_step_sign_user s " +
            "  WHERE s.user_id = #{userId} AND s.deal_status = 1 AND (s.del_flag = 0 OR s.del_flag IS NULL) " +
            "  UNION " +
            "  SELECT i2.inst_id FROM fe_wf_inst_info i2 WHERE i2.starter = #{userId} " +
            ") x " +
            "JOIN fe_wf_inst_info i ON i.inst_id = x.inst_id " +
            // 20261130-chenweihua：软删除实例不得计入「我已办理」进行中角标，两个分支都经此 JOIN 统一过滤
            "WHERE (i.del_flag = 0 OR i.del_flag IS NULL) AND i.status = 1 " +
            "  AND (i.delete_status = 0 OR i.delete_status IS NULL)")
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
     * <p>：补 deal_status=0 前置条件，转为 CAS。
     * 为什么：并发重复提交时两次请求会命中同一条待办，没有前置条件时后写覆盖先写，
     * 调用方拿到的影响行数也无法区分「本次真的把待办转成已办」与「它本来就是已办」。
     * 唯一调用方 TaskExecutionService:156 恒传 dealStatus=1（未办→已办），加条件不改变其语义。
     */
    @Update("UPDATE fe_wf_step_sign_user SET deal_status = #{dealStatus}, deal_time = CURRENT_TIMESTAMP " +
            "WHERE task_id = #{taskId} AND user_id = #{userId} AND deal_status = 0")
    int updateByTaskIdAndUserId(@Param("taskId") String taskId, @Param("userId") String userId, @Param("dealStatus") Integer dealStatus);

    /**
     * D3 步骤推进时关闭同任务其余未办行（保留操作人自己的行，
     * 自己的行由 updateByTaskIdAndUserId 先行标记）。
     * <p>为什么需要：或签（任意经办人提交即推进）/ 主办人强制提交等场景下，
     * 其余经办人的 deal_status=0 行若不清理，会永远挂在他们的待办列表里，
     * 点进去却已无法办理。单人步骤无其余行，本语句为空操作。
     */
    @Update("UPDATE fe_wf_step_sign_user SET deal_status = 1, deal_time = CURRENT_TIMESTAMP " +
            "WHERE task_id = #{taskId} AND deal_status = 0 AND user_id <> #{keepUserId} " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    int closePendingByTaskId(@Param("taskId") String taskId, @Param("keepUserId") String keepUserId);

    /**
     * 仅查询「未办」待办，供提交后处理的幂等守卫使用。
     * <p>为什么单独一个方法而不改 {@code selectByInstIdAndStepId}：后者有 7 个调用方
     * （TaskSignService / ProcessRejectApplicationService / SysRoleFacadeAdapter 等）需要已办记录，
     * 一旦加 deal_status 过滤会连带改变它们的语义。
     * <p>守卫必须只看未办：流程被驳回或循环回退到同一 step_id 时，历史已办记录会让守卫
     * 误判为「本步骤已有待办」而跳过创建，步骤将无人可办，流程永久挂起。
     */
    // SELECT 列表补充 proc_version / model_id（纯增量，不影响既有调用方）。
    // 监控转交重建待办行时需要沿用旧行的流程版本锁字段，避免新行落到错误的流程版本配置上。
    @Select("SELECT id, step_sign_user_id, inst_id, proc_key, step_id, user_id, user_type, sort_no, deal_status, " +
            "create_time, read_time, deal_time, show_status, jump_status, temp_status, transfer_status, " +
            "task_id, del_flag, proc_version, model_id FROM fe_wf_step_sign_user " +
            "WHERE inst_id = #{instId} AND step_id = #{stepId} AND deal_status = 0 " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    List<StepSignUserPO> selectPendingByInstIdAndStepId(@Param("instId") String instId, @Param("stepId") String stepId);

    /**
     * 监控转交配套——软删除实例当前步骤的全部未办待办行。
     * <p>部分唯一索引 uk_sign_inst_step_user_type 只约束 del_flag=0 的行，
     * 先软删旧行再插入新办理人行不会撞唯一约束；已办历史行（deal_status=1）不受影响。
     */
    @Update("UPDATE fe_wf_step_sign_user SET del_flag = 1 " +
            "WHERE inst_id = #{instId} AND step_id = #{stepId} AND deal_status = 0 " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    int softDeletePendingByInstIdAndStepId(@Param("instId") String instId, @Param("stepId") String stepId);

    /**
     * 把「我」在该步骤的未办待办行整体改成受托人。
     *
     * <p>用户要求：委托后「本流程本步骤我（主办或经办）改为被选择的唯一委托人」，
     * 即不是 Flowable 的 delegate（会留 delegationState=PENDING，办理端必须 resolve），
     * 而是把待办归属直接换人。主办/经办双写会产生两行，这里一次全改，user_type/sort_no 保持不变。
     *
     * <p>前提：调用方已确认受托人在该步骤没有未办行（否则会撞部分唯一索引
     * uk_sign_inst_step_user_type），有冲突时走 {@link #softDeletePendingByUserId}。
     */
    @Update("UPDATE fe_wf_step_sign_user SET user_id = #{targetUserId} " +
            "WHERE inst_id = #{instId} AND step_id = #{stepId} AND user_id = #{sourceUserId} " +
            "AND deal_status = 0 AND (del_flag = 0 OR del_flag IS NULL)")
    int updatePendingUserId(@Param("instId") String instId,
                            @Param("stepId") String stepId,
                            @Param("sourceUserId") String sourceUserId,
                            @Param("targetUserId") String targetUserId);

    /**
     * 受托人本来就是该步骤的未办办理人时，
     * 直接软删「我」的未办行即可（受托人已有待办，再改一行会造成同人重复待办/唯一索引冲突）。
     */
    @Update("UPDATE fe_wf_step_sign_user SET del_flag = 1 " +
            "WHERE inst_id = #{instId} AND step_id = #{stepId} AND user_id = #{userId} " +
            "AND deal_status = 0 AND (del_flag = 0 OR del_flag IS NULL)")
    int softDeletePendingByUserId(@Param("instId") String instId,
                                  @Param("stepId") String stepId,
                                  @Param("userId") String userId);

    /**
     * 待办插入，遇并发重复直接跳过而不抛异常。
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
     * 与 selectByUserId 保持同一口径——只查仍在用户任务步骤中的流程，
     * 排除已撤回(0)/已结束(3)/已结束(9)/已冻结(hold_up_status=1)的实例，避免已完结或冻结的流程残留在待办。
     * <p>
     * D7 —— 补上与 selectByUserId / countTodoByUserId 一致的
     * (inst_id, step_id, user_id) 去重（同人主办+经办双写会产生 2 行）。
     * 原实现不去重：列表出现重复待办，且与去重后的 count 不一致导致分页错位。
     * ROW_NUMBER 取 id 最小行，与 selectByUserId 的保留口径完全一致；
     * 外层排序追加 id DESC 兜底，保证 create_time 相同时分页顺序稳定。
     */
    @Select("SELECT id, step_sign_user_id, inst_id, step_id, user_id, user_type, sort_no, deal_status, " +
            "create_time, read_time, deal_time, show_status, jump_status, temp_status, transfer_status, " +
            "task_id, del_flag FROM ( " +
            "  SELECT s.id, s.step_sign_user_id, s.inst_id, s.step_id, s.user_id, s.user_type, s.sort_no, s.deal_status, " +
            "         s.create_time, s.read_time, s.deal_time, s.show_status, s.jump_status, s.temp_status, s.transfer_status, " +
            "         s.task_id, s.del_flag, " +
            "         ROW_NUMBER() OVER (PARTITION BY s.inst_id, s.step_id, s.user_id ORDER BY s.id ASC) AS rn " +
            "  FROM fe_wf_step_sign_user s " +
            "  LEFT JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id " +
            "  WHERE s.user_id = #{userId} AND s.deal_status = 0 " +
            "    AND (s.del_flag = 0 OR s.del_flag IS NULL) " +
            "    AND (i.inst_id IS NULL OR ( " +
            "         (i.status IS NULL OR i.status NOT IN (0, 3, 9)) " +
            "         AND (i.hold_up_status = 0 OR i.hold_up_status IS NULL) " +
            "         AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            "         AND (i.delete_status = 0 OR i.delete_status IS NULL))) " +
            ") t WHERE rn = 1 " +
            "ORDER BY t.create_time DESC, t.id DESC LIMIT #{limit} OFFSET #{offset}")
    List<StepSignUserPO> selectTodoByUserIdPage(@Param("userId") String userId,
                                                @Param("offset") int offset,
                                                @Param("limit") int limit);

    // countTodoByUserId 已在第 56 行用 GROUP BY 去重版本实现(,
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
     * fix (#20)：按 (instId, stepId, userType) 精确查询。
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
     * 步骤跳过/条件用户用：按 instId+stepId 读签字人最小列。
     * 纠正：原注释称「表无 proc_key 列、复用即报错」系误报——
     * 查库确认该列存在，exist=false 只影响 MP 自动 CRUD，不影响自定义 @Select。
     * 保留最小列查询的真实原因：判定仅需这 4 列，少取字段减少 IO。
     */
    @Select("SELECT user_id, user_type, deal_status, task_id FROM fe_wf_step_sign_user " +
            "WHERE inst_id = #{instId} AND step_id = #{stepId} AND (del_flag = 0 OR del_flag IS NULL)")
    List<StepSignUserPO> selectSignRowsByInstIdAndStepId(@Param("instId") String instId,
                                                         @Param("stepId") String stepId);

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
     * <p>：原 WHERE 仅 inst_id + user_id，会把已办理（deal_status=1）、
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

    /**
     * 批量取每个实例「实际下推人」。
     *
     * <p><b>口径</b>：把流程从上一环节推进到<b>当前环节</b>的那个人。
     * 取该实例已办（deal_status=1）且 step_id 不等于 inst_info.current_step_id 的签字行里
     * deal_time 最大的一行 —— 会签时最后一个办理的人才真正触发下推，所以按时间取最后一位；
     * 驳回/退回场景同样成立：最后办理的那一行就是发起回退的人，也就是把流程推到当前环节的人。
     *
     * <p>同时要求流程未结束（status 非 3-已完成 / 9-已退回 / 99-已作废），
     * 已结束实例直接不出现在结果里，调用方据此判定「不能收回」。
     *
     * <p><b>为什么走业务表而不是 Flowable 历史任务</b>：列表每页都要判一次，
     * 一条批量 SQL 就能覆盖整页；逐实例查 Flowable 会把一次列表请求放大成 N 次引擎往返。
     *
     * @param instIds 实例ID列表（调用方保证非空，过长时由调用方分片）
     * @return 每个实例最多一行，且只有 inst_id / user_id 有值
     */
    @Select("<script>" +
            "SELECT inst_id, user_id FROM ( " +
            "  SELECT s.inst_id, s.user_id, " +
            "         ROW_NUMBER() OVER (PARTITION BY s.inst_id ORDER BY s.deal_time DESC, s.id DESC) rn " +
            "  FROM fe_wf_step_sign_user s " +
            "  JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id " +
            "  WHERE s.inst_id IN " +
            "  <foreach collection='instIds' item='instId' open='(' separator=',' close=')'>#{instId}</foreach> " +
            "    AND s.deal_status = 1 AND s.deal_time IS NOT NULL " +
            "    AND s.step_id != i.current_step_id " +
            "    AND i.status NOT IN (3, 9, 99) " +
            "    AND (s.del_flag = 0 OR s.del_flag IS NULL) " +
            ") t WHERE t.rn = 1" +
            "</script>")
    List<StepSignUserPO> selectLastPusherByInstIds(@Param("instIds") List<String> instIds);

    /**
     * 批量取「下一步骤已有人阅读」的实例。
     *
     * <p>收回的前提之一是<b>当前环节（即收回要退掉的那个下一步骤）的主办人/经办人都还没阅读流程</b>。
     * 已读口径沿用 {@code fe_wf_step_sign_user.read_time}：只要下一步骤有任意一个办理人
     * 打开过流程详情（详情页会调用 markRead 写入 read_time），就算已读，不允许收回。
     *
     * <p>用 {@code step_id = i.current_step_id} 做关联而不是让调用方逐个实例传步骤ID：
     * 一页可能有几十个不同步骤，逐实例拼参数会把一条 SQL 拆成 N 条；
     * 且以 inst_info.current_step_id 为准可以避免前端行上的 stepId 与实例实际所在步骤不一致时误判。
     *
     * @param instIds 实例ID列表（调用方保证非空，过长时由调用方分片）
     * @return 已读的实例ID（去重）
     */
    @Select("<script>" +
            "SELECT DISTINCT s.inst_id FROM fe_wf_step_sign_user s " +
            "JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id " +
            "WHERE s.inst_id IN " +
            "<foreach collection='instIds' item='instId' open='(' separator=',' close=')'>#{instId}</foreach> " +
            "  AND s.step_id = i.current_step_id AND s.read_time IS NOT NULL " +
            "  AND (s.del_flag = 0 OR s.del_flag IS NULL)" +
            "</script>")
    List<String> selectReadInstIdsAtCurrentStep(@Param("instIds") List<String> instIds);
}
