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
}