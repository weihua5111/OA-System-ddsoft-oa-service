package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.user.StepSignUser;

import java.util.List;

/**
 * 步骤会签人员仓储接口（domain 端口）。
 *
 * <p>AD-002 第一批（TaskSignService 注入端口化）新增：把 TaskSignService 对
 * infrastructure StepSignUserMapper/StepSignUserPO 的依赖收敛为领域语义。
 * 按绞杀者范式<b>只放当前真正被调用的方法</b>，SQL 口径逐字沿用 Mapper，
 * 不得「顺手」追加过滤条件。
 *
 * <p><b>与 {@link StepSignUserQueryRepository} 的分工</b>：后者是读侧最小投影
 * （{@code StepSignUserRow} 四列）与角标计数，服务步骤跳过/条件用户等判定场景；
 * 本端口承载加签链路需要的<b>整行读写</b>（任务元信息、sort_no、版本锁字段、
 * 幂等待办插入）。两端口落同一张 fe_wf_step_sign_user 表，但投影与调用方不同，
 * 刻意不合并——改本端口的方法不影响最小投影的既有调用方。
 */
public interface StepSignUserRepository {

    /**
     * 根据 taskId 查询单条签字人行（id 最小的一行，仅够「取任务元信息」用）。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#selectByTaskId}：
     * del_flag 正常行，ORDER BY id ASC LIMIT 1。
     * <p><b>注意</b>：该 SQL 的 SELECT 列表不含 proc_version / model_id，
     * 返回模型的这两个字段恒为 null——这是迁移前的既有口径，原样保留，
     * 不得「顺手」补列（会改变加签待办行的版本锁落库值）。
     *
     * @param taskId 任务ID
     * @return 签字人行；未命中返回 null
     */
    StepSignUser findByTaskId(String taskId);

    /**
     * 按实例+步骤读全部签字人行（含已办/未办，整行投影）。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#selectByInstIdAndStepId}：
     * del_flag 正常行，不去重（主办+经办双写是两条不同 userType 语义），无 ORDER BY。
     * 加签链路需要 sort_no 推导新行排序号，故不能用最小投影
     * {@link StepSignUserQueryRepository#listByInstIdAndStepId}。
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 签字人行列表；Mapper 返回 null 时原样返回 null（薄委托，不做兜底替换）
     */
    List<StepSignUser> listByInstIdAndStepId(String instId, String stepId);

    /**
     * 待办插入，遇并发重复直接跳过而不抛异常（ON CONFLICT DO NOTHING）。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#insertIgnore}：
     * 部分唯一索引 uk_sign_inst_step_user_type (inst_id, step_id, user_id, user_type)
     * WHERE del_flag = 0；id 不在列中，由数据库序列默认值生成。
     * 返回 0 表示该待办已存在（并发重复），属预期结果。
     *
     * @param row 待办行（stepSignUserId 为空时由模型 setter 兜底生成 UUID）
     * @return 影响行数（0 或 1）
     */
    int insertIgnore(StepSignUser row);

    // ====================  AD-002 第二批新增（执行/转交/委托服务注入端口化） ====================
    // 背景：TaskExecutionService / TaskForwardService / BatchDelegateTaskApplicationService /
    // ProcessRejectApplicationService 此前直接注入 StepSignUserMapper，按绞杀者范式
    // 把它们当前真正调用的读写动作逐个提升为端口方法，SQL 口径逐字沿用 Mapper。

    /**
     * 更新签字状态（CAS：仅命中 deal_status=0 的未办行）。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#updateByTaskIdAndUserId}：
     * SET deal_status + deal_time=CURRENT_TIMESTAMP，WHERE task_id + user_id + deal_status=0。
     * 返回 0 表示待办不存在或已是已办（重复提交），由调用方决定如何留痕。
     *
     * @param taskId     任务ID
     * @param userId     办理人ID
     * @param dealStatus 目标办理状态
     * @return 影响行数
     */
    int updateByTaskIdAndUserId(String taskId, String userId, Integer dealStatus);

    /**
     * 步骤推进时关闭同任务其余未办行（保留操作人自己的行）。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#closePendingByTaskId}：
     * SET deal_status=1 + deal_time，WHERE task_id + deal_status=0 + user_id &lt;&gt; keepUserId
     * + del_flag 正常。单人步骤无其余行，为空操作。
     *
     * @param taskId     任务ID
     * @param keepUserId 保留的操作人ID（其行由 updateByTaskIdAndUserId 先行标记）
     * @return 影响行数
     */
    int closePendingByTaskId(String taskId, String keepUserId);

    /**
     * 按实例+步骤读签字人最小列（user_id / user_type / deal_status / task_id 四列）。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#selectSignRowsByInstIdAndStepId}：
     * del_flag 正常行，无 ORDER BY。步骤跳过判定仅需这四列，
     * 返回模型的其余字段恒为 null（未选列），不得「顺手」补列。
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 签字行列表；Mapper 返回 null 时原样返回 null（薄委托）
     */
    List<StepSignUser> listSignRowsByInstIdAndStepId(String instId, String stepId);

    /**
     * 按实例+步骤仅读「未办」待办行（含 proc_version / model_id 版本锁字段）。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#selectPendingByInstIdAndStepId}：
     * deal_status=0 + del_flag 正常，无 ORDER BY。与 {@link #listByInstIdAndStepId}
     * （含已办）不是同一口径，故分立方法。
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 未办待办行列表；Mapper 返回 null 时原样返回 null（薄委托）
     */
    List<StepSignUser> listPendingByInstIdAndStepId(String instId, String stepId);

    /**
     * 批量取每个实例「实际下推人」（已办且非当前步骤、deal_time 最晚的一行）。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#selectLastPusherByInstIds}：
     * 已结束实例（status 3/9/99）不出现在结果里；每个实例最多一行，
     * 且只有 instId / userId 有值（其余字段恒 null）。
     *
     * @param instIds 实例ID列表（调用方保证非空，过长时由调用方分片）
     * @return 下推人行列表；Mapper 返回 null 时原样返回 null（薄委托）
     */
    List<StepSignUser> listLastPusherByInstIds(List<String> instIds);

    /**
     * 批量取「当前步骤已有人阅读」的实例ID（去重）。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#selectReadInstIdsAtCurrentStep}：
     * step_id = inst_info.current_step_id + read_time IS NOT NULL + del_flag 正常。
     *
     * @param instIds 实例ID列表（调用方保证非空，过长时由调用方分片）
     * @return 已读的实例ID列表；Mapper 返回 null 时原样返回 null（薄委托）
     */
    List<String> listReadInstIdsAtCurrentStep(List<String> instIds);

    /**
     * 软删除「我」在该步骤的未办行（受托人本就有待办时的委托分支）。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#softDeletePendingByUserId}：
     * SET del_flag=1，WHERE inst_id + step_id + user_id + deal_status=0 + del_flag 正常。
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @param userId 要软删其未办行的用户ID
     * @return 影响行数
     */
    int softDeletePendingByUserId(String instId, String stepId, String userId);

    /**
     * 软删除实例当前步骤的全部未办待办行（监控转交重建前清理）。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#softDeletePendingByInstIdAndStepId}：
     * SET del_flag=1，WHERE inst_id + step_id + deal_status=0 + del_flag 正常。
     * 已办历史行不受影响。
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 影响行数
     */
    int softDeletePendingByInstIdAndStepId(String instId, String stepId);

    /**
     * 把「我」在该步骤的未办待办行整体改成受托人（user_type/sort_no 不变）。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#updatePendingUserId}：
     * SET user_id=targetUserId，WHERE inst_id + step_id + user_id=sourceUserId
     * + deal_status=0 + del_flag 正常。前提：调用方已确认受托人在该步骤没有未办行。
     *
     * @param instId       流程实例ID
     * @param stepId       步骤ID
     * @param sourceUserId 原办理人ID
     * @param targetUserId 受托人ID
     * @return 影响行数
     */
    int updatePendingUserId(String instId, String stepId, String sourceUserId, String targetUserId);

    // ====================  AD-002 第三批新增（TaskSupportService 注入端口化） ====================

    /**
     * 按 taskId 查询该任务的全部办理人行（会签多行）。
     *
     * <p>20261212-chenweihua：口径逐字沿用 {@code StepSignUserMapper#selectAllByTaskId}：
     * WHERE task_id + (del_flag=0 OR del_flag IS NULL)，ORDER BY sort_no ASC, id ASC。
     * 与 {@link #findByTaskId}（只取 id 最小一行）刻意不同——授权校验必须基于全量行，
     * 两者不可互换。SELECT 列表不含 proc_version/model_id，转换后这两个字段自然为 null。
     *
     * @param taskId 任务ID
     * @return 该任务全部正常办理人行；无命中返回空列表（Mapper 口径）
     */
    List<StepSignUser> listAllByTaskId(String taskId);

    /**
     * 按 stepId 查询该步骤的全部正常签字行。
     *
     * <p>20261212-chenweihua：口径逐字沿用 {@code StepSignUserMapper#selectByStepId}：
     * WHERE step_id + (del_flag=0 OR del_flag IS NULL)，无显式排序。
     * TaskSupportService.resolveRealTaskId 用虚拟 taskId 推断的 guessedStepId 兜底反查 instId。
     * SELECT 列表不含 proc_version/model_id/urge_num，转换后这些字段自然为 null。
     *
     * @param stepId 步骤ID
     * @return 该步骤全部正常签字行；无命中返回空列表（Mapper 口径）
     */
    List<StepSignUser> listByStepId(String stepId);

    // ====================  AD-002 第四批新增（OperationApplicationService 注入端口化） ====================

    /**
     * 按实例查询全部正常签字行（含已办/未办，不过滤步骤）。
     *
     * <p>20261212：口径逐字沿用 {@code StepSignUserMapper#selectByInstId}：
     * WHERE inst_id + (del_flag=0 OR del_flag IS NULL)，无 ORDER BY。
     * 兼容层催办（OperationApplicationService.urge）用它筛「当前步骤未办人」
     * 与「全实例未办人」两级兜底，过滤/去重口径由调用方承载，本方法不追加条件。
     * SELECT 列表不含 urge_num/proc_version/model_id，转换后这些字段自然为 null，
     * 不得「顺手」补列。
     *
     * @param instId 流程实例ID
     * @return 该实例全部正常签字行；Mapper 返回 null 时原样返回 null（薄委托）
     */
    List<StepSignUser> listByInstId(String instId);

    // ==================== AD-002 第五批新增（TaskQueryService / ProcessInstancePurgeService 注入端口化） ====================

    /**
     * 按用户查询待办签字行（待办列表 / 日历视图共用口径）。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#selectByUserId}：
     * ROW_NUMBER 按 (inst_id, step_id, user_id) 去重取 id 最小行，
     * 排除已撤回/已结束/已冻结实例，过滤与排序全部由 Mapper 既有 SQL 承载。
     *
     * @param userId 用户ID（调用方先经登录态兜底解析）
     * @return 待办签字行；Mapper 返回 null 时原样返回 null（薄委托）
     */
    List<StepSignUser> listByUserId(String userId);

    /**
     * 按用户分页查询已办签字行（含「本人发起过的流程」补集）。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#selectDoneByUserId}：
     * ORDER BY sort_time DESC NULLS LAST, task_id DESC + LIMIT/OFFSET，
     * 三参原样转交，本端口不追加条件、不改排序。
     *
     * @param userId 用户ID
     * @param offset 偏移量（Mapper 参数名 offset，语义由调用方承载）
     * @param limit  条数上限
     * @return 已办签字行；Mapper 返回 null 时原样返回 null（薄委托）
     */
    List<StepSignUser> listDoneByUserId(String userId, Integer offset, Integer limit);

    /**
     * 按用户统计已办数量。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#countDoneByUserId}（含已结束流程）。
     *
     * @param userId 用户ID
     * @return 已办数量（Mapper 返回值原样透传）
     */
    long countDoneByUserId(String userId);

    /**
     * 按用户分页查询待办签字行（兼容层待办分页）。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#selectTodoByUserIdPage}：
     * 与 selectByUserId 同一去重口径，ORDER BY create_time DESC, id DESC + LIMIT/OFFSET。
     *
     * @param userId 用户ID
     * @param offset 偏移量
     * @param limit  条数上限
     * @return 待办签字行；Mapper 返回 null 时原样返回 null（薄委托）
     */
    List<StepSignUser> listTodoByUserIdPage(String userId, int offset, int limit);

    /**
     * 按用户统计待办数量。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#countTodoByUserId}
     * （GROUP BY 去重后 COUNT，与 selectByUserId 同口径）。
     *
     * @param userId 用户ID
     * @return 待办数量（Mapper 返回值原样透传）
     */
    long countTodoByUserId(String userId);

    /**
     * 按流程实例 ID 物理删除签字行（彻底删除专用）。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#deleteByInstId}，本端口不做加工。
     *
     * @param instId 流程实例ID
     * @return 删除行数（Mapper 返回值原样透传）
     */
    int deleteByInstId(String instId);

    // ==================== AD-002 第六批新增（SubmitPostProcess/StartStep/ProcessInfo 注入端口化） ====================

    /**
     * 插入一条签字人行（MyBatis-Plus BaseMapper.insert 语义）。
     *
     * <p>口径逐字沿用迁移前 WorkflowStartStepApplicationService.insertSignUser 的
     * {@code stepSignUserMapper.insert}：全字段转 PO 后原样转交，id 由 ASSIGN_ID 生成，
     * 仅插入非 null 列。与 {@link #insertIgnore}（ON CONFLICT DO NOTHING）刻意分立：
     * 本方法遇唯一冲突按 MP 语义原样上抛，由调用方逐条 try/catch 兜底（启动链路既有口径）。
     *
     * <p>第八批补充：ASSIGN_ID 生成的主键回写入参领域对象（{@code row.setId(po.getId())}，
     * 第七批 InstTimingSubmit 同口径）——ProcessAdvancedService.addTempSignUser insert 后
     * 读 getId() 组装 signUserId 响应；既有调用方（StartStep）不读 id，语义不受影响。
     *
     * @param row 待插入行（stepSignUserId 为空时由模型 setter 兜底生成 UUID）
     * @return 影响行数
     */
    int insert(StepSignUser row);

    /**
     * 记录「首次打开详情」的阅读时间（幂等：read_time 已有值不再覆盖）。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#markRead}：
     * SET read_time=CURRENT_TIMESTAMP，WHERE inst_id + step_id + user_id
     * + read_time IS NULL + deal_time IS NULL + del_flag 正常。
     * 返回 0 表示此前已读过或用户不是该步骤未办办理人，属正常情况。
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @param userId 用户ID
     * @return 影响行数（0 或 1）
     */
    int markRead(String instId, String stepId, String userId);

    // ==================== AD-002 第七批新增（UrgeApplicationService 注入端口化） ====================

    /**
     * 催办成功后递增待办行的催办次数。
     *
     * <p>口径逐字沿用 {@code StepSignUserMapper#incrementUrgeNum}：
     * SET urge_num = COALESCE(urge_num, 0) + 1，
     * WHERE inst_id + user_id + deal_status=0 + del_flag 正常
     * （只命中未办理且未软删的行，已办/软删历史行不计数）。
     *
     * @param instId 流程实例ID
     * @param userId 被催办人ID
     * @return 影响行数（Mapper 返回值原样透传）
     */
    int incrementUrgeNum(String instId, String userId);
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * 按主键更新（MyBatis-Plus updateById 语义：仅更新非 null 字段，WHERE id = 主键）。
     * <p>
     * 第八批：等价替换 TaskNextStepService.getNextSteps「顺手回填真实 taskId」的
     * {@code stepSignUserMapper.updateById(picked)} 直连——行来自 selectByStepId
     * （列集不含 urge_num/proc_version/model_id），全字段域往返后这三字段保持 null，
     * MP 跳过 null 列，实际落库列集与迁移前逐字一致。
     *
     * @param row 待更新的签收行（id 必须非空）
     * @return 受影响行数
     */
    int updateById(StepSignUser row);

    /**
     * 插入一条签字人行（MyBatis-Plus BaseMapper.insert 语义，<b>跳过 step_sign_user_id setter</b>）。
     *
     * <p>AD-002 第十五批：等价替换 ProcessOperationService.backProcess「退回后追加目标办理人」的
     * {@code stepSignUserMapper.insert(new StepSignUserPO())} 直连。迁移前调用点
     * <b>不调用 setStepSignUserId</b>，该列保持 null、经 MP null 列省略后不进 INSERT
     * （由库表默认值/生成策略接管）；而 {@link #insert} 经 convertToPO 无条件调用
     * {@code StepSignUserPO#setStepSignUserId}，触发「null→UUID」兜底 setter，列集不等价。
     * 故本方法在适配器侧逐字复刻调用点 setter 集：仅当领域值非 null 时才转交 setter。
     * 两个口径刻意分立，不得合并。
     *
     * @param row 待插入行（stepSignUserId 为 null 时该列省略，不做 UUID 兜底）
     * @return 影响行数（Mapper 返回值原样透传）
     */
    int insertWithoutStepSignUserId(StepSignUser row);
}
