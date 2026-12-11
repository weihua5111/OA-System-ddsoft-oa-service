package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.opinion.ProcOpinion;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程意见（ProcOpinion 列集）仓储接口（domain 端口）。
 *
 * <p>AD-002 第五批（ProcessInstancePurgeService 注入端口化）新增：
 * 把彻底删除服务对 infrastructure ProcOpinionMapper 的依赖收敛为领域语义。
 * 按绞杀者范式<b>只放当前真正被调用的方法</b>。
 *
 * <p><b>与 {@link OpinionRepository} 刻意分立</b>：两者背后是 fe_wf_opinion 表的
 * 两套不同列集 Mapper（OpinionMapper / ProcOpinionMapper），列集不可互换，
 * 删除 SQL 也各自绑定在自己的 Mapper 上，不得合并到同一端口实现。
 */
public interface ProcOpinionRepository {

    /**
     * 按流程实例 ID 物理删除意见行（彻底删除专用）。
     *
     * <p>口径逐字沿用 {@code ProcOpinionMapper#deleteByInstId}
     * （DELETE FROM fe_wf_opinion WHERE inst_id = ?），本端口不做加工。
     *
     * @param instId 流程实例ID
     * @return 删除行数（Mapper 返回值原样透传）
     */
    int deleteByInstId(String instId);

    // ==================== AD-002 第六批新增（ProcessInfoApplicationService 注入端口化） ====================

    /**
     * 插入一条意见（MyBatis-Plus BaseMapper.insert 语义）。
     *
     * <p>口径逐字沿用迁移前 ProcessInfoApplicationService.urgeProcess / urgeSingleUser
     * 的 {@code procOpinionMapper.insert}：id 由 ASSIGN_ID 生成，仅插入非 null 映射列；
     * {@code userId} 在 PO 侧 exist=false 不落列，端口保持该口径。
     *
     * @param opinion 待插入意见
     * @return 影响行数
     */
    int insert(ProcOpinion opinion);

    /**
     * 按结果 + 创建时间区间统计意见数（月度退回件数用）。
     *
     * <p>口径逐字沿用迁移前 getFlowableInfo 的 Wrapper：
     * {@code result = ? AND create_time >= ? AND create_time < ?}（左闭右开），
     * 三条件均无条件追加，selectCount 语义。
     *
     * @param result 核准结果（如 back）
     * @param from   创建时间下界（含）
     * @param to     创建时间上界（不含）
     * @return 命中数量
     */
    long countByResultAndCreateTimeRange(String result, LocalDateTime from, LocalDateTime to);

    /**
     * 取最新一条意见（getTitle 兜底用）。
     *
     * <p>口径逐字沿用迁移前 getTitle 的 Wrapper：instId / stepId 均为「非空白才追加等值」，
     * {@code ORDER BY create_time DESC LIMIT 1}（selectOne + last）。
     *
     * @param instId 流程实例ID（可空/空白，此时不追加该条件）
     * @param stepId 步骤ID（可空/空白，此时不追加该条件）
     * @return 最新意见；未命中返回 null
     */
    ProcOpinion findLatestByInstIdAndStepId(String instId, String stepId);

    /**
     * 按实例（可选步骤）查意见，创建时间升序（时间线/处理结果分组用）。
     *
     * <p>口径逐字沿用迁移前 buildProcessStepsTimeline / buildTimelineFromOpinionsOnly /
     * getInstStepDealResult / getProcessTimeline 的 Wrapper：
     * {@code inst_id = ?} 恒定追加；stepId 非空白才追加等值；{@code ORDER BY create_time ASC}。
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID（可空/空白，此时不追加该条件）
     * @return 意见列表；Mapper 返回 null 时返回空列表
     */
    List<ProcOpinion> listByInstIdAndStepIdOrderByCreateTimeAsc(String instId, String stepId);

    /**
     * 按实例查意见，创建时间倒序（流程处理器去重用）。
     *
     * <p>口径逐字沿用迁移前 getProcessHandler 的 Wrapper：
     * {@code inst_id = ? ORDER BY create_time DESC}。
     *
     * @param instId 流程实例ID
     * @return 意见列表；Mapper 返回 null 时返回空列表
     */
    List<ProcOpinion> listByInstIdOrderByCreateTimeDesc(String instId);

    /**
     * 按实例 + 步骤查意见，创建时间倒序（步骤处理器去重用）。
     *
     * <p>口径逐字沿用迁移前 getStepHandler 的 Wrapper：
     * {@code inst_id = ? AND step_id = ? ORDER BY create_time DESC}，
     * 两条件均无条件追加（调用点已保证非空白）。
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 意见列表；Mapper 返回 null 时返回空列表
     */
    List<ProcOpinion> listByInstIdAndStepIdOrderByCreateTimeDesc(String instId, String stepId);

    /**
     * 按实例查全部意见（无排序，步骤办理数分组计数用）。
     *
     * <p>口径逐字沿用迁移前 countInstStepDealNum 的 Wrapper：
     * {@code inst_id = ?}，无 ORDER BY。与升序/倒序版本刻意分立，不追加排序。
     *
     * @param instId 流程实例ID
     * @return 意见列表；Mapper 返回 null 时返回空列表
     */
    List<ProcOpinion> listByInstId(String instId);
}