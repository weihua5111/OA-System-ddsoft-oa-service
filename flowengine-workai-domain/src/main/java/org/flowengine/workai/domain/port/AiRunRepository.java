package org.flowengine.workai.domain.port;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.flowengine.workai.domain.model.ai.AiRunModels.AgentRun;
import org.flowengine.workai.domain.model.ai.AiRunModels.RunApproval;
import org.flowengine.workai.domain.model.ai.AiRunModels.RunEvent;

/**
 * Agent Runtime 持久化端口（§8.2 / §9）：
 * 运行主记录复用 fe_ai_run（扩展列），事件日志落 fe_ai_run_event（seq 单 run 单调递增），
 * 确认/审批复用 fe_ai_approval（扩展列，run_code 非空即为 Run 审批，与既有对话审批同一台账）。
 *
 * <p>注意：审批行还需要既有 {@code AiChatRepository.findApproval} 能读到（供审批中心展示），
 * 插入时必须写齐 fe_ai_approval 的既有非空列（tool_code/tool_name/params_json/params_digest/summary/
 * status/expire_time/tenant_id/create_time），运行时列写 run_code/step_id/proposal_id/idempotency_key/
 * risk/required_approvals/review_round/approver_ids/confirmed_by/confirmed_at。
 */
public interface AiRunRepository {

    // ---- 运行主记录（fe_ai_run） ----
    void insertRun(String tenantId, AgentRun run);

    /** 按 tenant_id + id 读取（不存在或非本租户返回 null） */
    AgentRun findRun(String tenantId, Long id);

    /** 按 tenant_id + run_code 读取 */
    AgentRun findRunByCode(String tenantId, String runCode);

    /** 同用户 + clientRequestId 幂等查找（不存在返回 null） */
    AgentRun findRunByClientRequest(String tenantId, Long userId, String clientRequestId);

    /** 更新运行可变字段（status/error/search 结果/plan/pending_proposal/meta/summary/输出/耗时/seq 等） */
    int updateRun(String tenantId, AgentRun run);

    /** 当日同 agent 累计成本（fe_ai_run.cost 汇总，用于 max_cost_cny_per_day 预算校验） */
    BigDecimal costSince(String tenantId, String agentCode, LocalDateTime since);

    // ---- 事件日志（fe_ai_run_event） ----
    /**
     * 追加事件：seq 在单 run 内从 1 单调递增（并发安全，唯一索引 (run_id, seq) 兜底重试），
     * 并同步推进 fe_ai_run.next_seq = GREATEST(next_seq, seq)；返回本次分配的 seq。
     */
    int appendEvent(String tenantId, Long runId, String eventType, String payloadJson);

    /** 按 seq 升序读取 seq > afterSeq 的事件（limit 由调用方控制） */
    List<RunEvent> listEvents(String tenantId, Long runId, int afterSeq, int limit);

    // ---- Run 确认/审批（fe_ai_approval，run_code 非空） ----
    void insertRunApproval(String tenantId, RunApproval approval);

    /** 读取 Run 审批行（非 Run 审批 / 不存在返回 null） */
    RunApproval findRunApproval(String tenantId, Long id);

    List<RunApproval> listRunApprovalsByRun(String tenantId, String runCode);

    /** CONFIRMED → PENDING（需人工审批）：写入过期时间/所需审批人数/指定审批人列表；返回受影响行数 */
    int markRunApprovalPending(String tenantId, Long id, LocalDateTime expireTime, int requiredApprovals,
                               String approverIds);

    /** 直接执行路径 CAS：CONFIRMED → APPROVED（仅一次成功；用于确认后无需人工审批的动作） */
    int claimRunApprovalExecution(String tenantId, Long id, Long executorId);

    /**
     * 记录一票审批：仅当 status='PENDING' 且 review_round=expectedRound 且未过期时成功；
     * finalApprove=true 时同时置 status='APPROVED'（单人或 L4 最后一人），否则保持 PENDING 并推进 review_round；
     * approver_ids 写入累计审批人 CSV（去重由调用方保证）。
     */
    int recordRunApprovalVote(String tenantId, Long id, Long approverId, int expectedRound, boolean finalApprove,
                              String approverIdsCsv);

    /** 执行完成回写：APPROVED → status（EXECUTED / EXECUTION_FAILED），记录结果与动作 traceId */
    int finishRunApproval(String tenantId, Long id, String status, String resultText, String errorMessage,
                          String traceId);

    /** 审批人驳回：PENDING → REJECTED */
    int rejectRunApproval(String tenantId, Long id, Long approverId, String reason);

    /** 取消单条 Run 审批：status IN ('PENDING','CONFIRMED') → CANCELLED */
    int cancelRunApproval(String tenantId, Long id, Long operatorId);

    /** 取消某 run 下所有未终态审批（PENDING/CONFIRMED → CANCELLED） */
    int cancelRunApprovalsByRun(String tenantId, String runCode, Long operatorId);
}
