package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.user.TempSignUser;

import java.util.List;

/**
 * 临时会签人仓储接口（domain 端口）。
 *
 * <p>AD-002 第一批（TaskSignService 注入端口化）新增：把 TaskSignService 对
 * infrastructure TempSignUserMapper 的<b>可收敛部分</b>依赖换成领域语义。
 * 按绞杀者范式只放当前真正被调用的方法。
 *
 * <p><b>读侧收敛（wfapi1 M3 批次）</b>：{@code selectByInstId / selectPendingByUserId}
 * 两个读方法原以 {@code List<TempSignUserPO>} 经 TaskApplicationService 门面直达
 * api 层 JSON，曾刻意暂留 Mapper 直连；本批门面返回类型同步改为
 * {@code List<TempSignUser>}（23 字段与 PO 全等，JSON 等价测试锁定），
 * 收敛为 {@link #listByInstId} / {@link #listPendingByUserId}。
 *
 * <p>AD-002 第三批：{@code selectByInstIdAndStepId} 在 TaskSupportService 内是
 * <b>纯内部消费</b>（isCurrentStepHandler / resolveStepRoleContext / resolveStepAccess
 * 逐行判定后只返回 boolean / 角色上下文，PO 不出应用层），故收敛为
 * {@link #listByInstIdAndStepId}；门面侧同名列的 PO 直连不在本批范围。
 */
public interface TempSignUserRepository {

    /**
     * 判断用户是否已是该任务的临时会签人。
     *
     * <p>口径逐字沿用 {@code TempSignUserMapper#isTempSignUser}：
     * user_id + parent_task_id + deal_status=0 + del_flag=0，
     * <b>不含 valid_status 过滤</b>（与待办列表口径刻意不同，原样保留）。
     *
     * @param userId 用户ID
     * @param taskId 原会签任务ID（parent_task_id）
     * @return 已存在未办临时会签行返回 true
     */
    boolean isTempSignUser(String userId, String taskId);

    /**
     * 插入临时会签人记录。
     *
     * <p><b>为什么委托 BaseMapper.insert 而不是 insertTempSignUser</b>：
     * 迁移前调用点走的是 MyBatis-Plus 自动 insert——id 按 ASSIGN_ID 生成、
     * update_time/remark 等全部非空字段都落列、del_flag 取对象值；
     * 自定义 insertTempSignUser 硬编码 del_flag=0 且不落 update_time，
     * 两者列集不同，不可互换。本方法保持自动 insert 口径逐字不变。
     *
     * @param tempSignUser 临时会签人记录
     * @return 影响行数
     */
    int insert(TempSignUser tempSignUser);

    /**
     * 统计用户的待处理临时会签数量。
     *
     * <p>口径逐字沿用 {@code TempSignUserMapper#countPendingByUserId}：
     * deal_status=0 AND valid_status=1 AND del_flag=0。
     *
     * @param userId 用户ID
     * @return 待处理数量
     */
    long countPendingByUserId(String userId);

    /**
     * 按实例ID + 步骤ID查询临时会签人行（内部判定用）。
     *
     * <p>20261212-chenweihua：口径逐字沿用 {@code TempSignUserMapper#selectByInstIdAndStepId}：
     * {@code SELECT * WHERE inst_id + step_id + del_flag = 0}，无显式排序、
     * <b>不含 valid_status / deal_status 过滤</b>（过滤由调用方逐行判定，原样保留）。
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 该实例该步骤的全部正常临时会签行；Mapper 返回 null 时原样返回 null
     */
    List<TempSignUser> listByInstIdAndStepId(String instId, String stepId);

    // ==================== AD-002 第五批新增（ProcessInstancePurgeService 注入端口化） ====================

    /**
     * 按流程实例 ID 物理删除临时会签行（彻底删除专用）。
     *
     * <p>口径逐字沿用 {@code TempSignUserMapper#deleteByInstId}，本端口不做加工。
     *
     * @param instId 流程实例ID
     * @return 删除行数（Mapper 返回值原样透传）
     */
    int deleteByInstId(String instId);

    // ==================== wfapi1 M3 批次新增（门面读侧收敛） ====================

    /**
     * 按流程实例 ID 查询临时会签人行（门面 /temp-sign/list 无 stepId 分支）。
     *
     * <p>口径逐字沿用 {@code TempSignUserMapper#selectByInstId}：
     * {@code SELECT * WHERE inst_id + del_flag = 0}，无显式排序、
     * 不含 valid_status / deal_status 过滤。Mapper 返回 null 时原样返回 null。
     */
    List<TempSignUser> listByInstId(String instId);

    /**
     * 按用户 ID 查询待处理临时会签任务（门面 /temp-sign/pending）。
     *
     * <p>口径逐字沿用 {@code TempSignUserMapper#selectPendingByUserId}：
     * {@code SELECT * WHERE user_id + deal_status=0 + valid_status=1 + del_flag=0}。
     * Mapper 返回 null 时原样返回 null。
     */
    List<TempSignUser> listPendingByUserId(String userId);
}