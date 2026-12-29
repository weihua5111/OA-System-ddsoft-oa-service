package org.flowengine.workai.domain.port;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.Approval;
import org.flowengine.workai.domain.model.ai.AiModels.AuditLog;
import org.flowengine.workai.domain.model.ai.AiModels.Conversation;
import org.flowengine.workai.domain.model.ai.AiModels.ConversationState;
import org.flowengine.workai.domain.model.ai.AiModels.FeedbackCandidate;
import org.flowengine.workai.domain.model.ai.AiModels.HotQuestion;
import org.flowengine.workai.domain.model.ai.AiModels.Message;
import org.flowengine.workai.domain.model.ai.AiModels.Run;
import org.flowengine.workai.domain.model.ai.AiModels.RunStep;

/** 会话、消息、运行追踪、审批与审计的持久化端口。 */
public interface AiChatRepository {

    // ---- 会话 / 消息 ----
    long insertConversation(String tenantId, Long userId, Long agentId, Long agentVersionId, String title);

    List<Conversation> listConversations(String tenantId, Long userId, int limit);

    Conversation findConversation(String tenantId, Long id);

    int renameConversation(String tenantId, Long id, Long userId, String title);

    int pinConversation(String tenantId, Long id, Long userId, boolean pinned);

    int updateConversationAgent(String tenantId, Long id, Long userId, Long agentId, Long agentVersionId);

    int touchConversation(String tenantId, Long id, Long userId, String titleIfBlank);

    int deleteConversation(String tenantId, Long id, Long userId, Long operatorId);

    void insertMessage(String tenantId, Message m);

    int updateAssistantMessage(String tenantId, Long id, String content, String reasoning, String toolCalls,
                               String citations, Long approvalId, int promptTokens, int completionTokens, Long runId);

    int updateMessageFeedback(String tenantId, Long id, Long userId, String feedback, String reason);

    Message findMessage(String tenantId, Long id);

    List<Message> listMessages(String tenantId, Long conversationId, int limit);

    // ---- 会话跨轮变量 ----
    ConversationState findConversationState(String tenantId, Long conversationId);

    /** CAS 保存：expectedRevision<=0 时插入，否则按 revision 条件更新；返回受影响行数（0 表示冲突） */
    int saveConversationState(String tenantId, Long conversationId, int expectedRevision, String variablesJson);

    /** 取指定消息之前最近的一条用户消息（用于差评转评测用例） */
    Message findPreviousUserMessage(String tenantId, Long conversationId, Long beforeMessageId);

    /** 查询点踩反馈候选（可按 agentId 过滤，limit 上限由调用方约束） */
    List<FeedbackCandidate> listDownFeedbackCandidates(String tenantId, Long agentId, int limit);

    // ---- 运行 / 步骤 / 审计 ----
    void insertRun(String tenantId, Run run);

    int updateRun(String tenantId, Run run);

    Run findRun(String tenantId, Long id);

    /** 20261230-chenweihua：支持按智能体 / 工作流 / 自动化任务维度查询运行明细 */
    List<Run> listRuns(String tenantId, Long userId, Long agentId, Long workflowId, Long automationId,
                       String status, String triggerType, LocalDateTime from, LocalDateTime to, int offset, int limit);

    long countRuns(String tenantId, Long userId, Long agentId, Long workflowId, Long automationId,
                   String status, String triggerType, LocalDateTime from, LocalDateTime to);

    void insertRunStep(String tenantId, RunStep step);

    List<RunStep> listRunSteps(String tenantId, Long runId);

    /** 删除 create_time 早于 cutoff 的运行记录及其步骤，返回删除的运行条数 */
    int purgeRunsBefore(LocalDateTime cutoff);

    void insertAudit(String tenantId, AuditLog log);

    List<AuditLog> listAudits(String tenantId, Long userId, String toolCode, Boolean success,
                              LocalDateTime from, LocalDateTime to, int offset, int limit);

    long countAudits(String tenantId, Long userId, String toolCode, Boolean success,
                     LocalDateTime from, LocalDateTime to);

    // ---- 审批 ----
    void insertApproval(String tenantId, Approval approval);

    Approval findApproval(String tenantId, Long id);

    List<Approval> listApprovals(String tenantId, Long userId, String status, String toolCode,
                                 int offset, int limit);

    long countApprovals(String tenantId, Long userId, String status, String toolCode);

    int countPendingByUser(String tenantId, Long userId);

    /** 分配给我处理的审批（提交人是我，或审批人为我/我属于审批人列表） */
    List<Approval> listApprovalsForHandler(String tenantId, Long userId, String status, int offset, int limit);

    long countApprovalsForHandler(String tenantId, Long userId, String status);

    int countPendingForHandler(String tenantId, Long userId);

    long countPending(String tenantId);

    /** 原子占用：仅 PENDING 能进入 EXECUTING，返回 1 表示抢占成功（并发只执行一次） */
    int markApprovalExecuting(String tenantId, Long id, Long approverId);

    int finishApproval(String tenantId, Long id, String status, String resultText, String errorMessage);

    int rejectApproval(String tenantId, Long id, Long approverId, String reason);

    int cancelApproval(String tenantId, Long id, Long userId);

    /** 管理员取消：不校验提交人，仅 PENDING 可取消 */
    int cancelApprovalByAdmin(String tenantId, Long id, Long operatorId);

    int expireApprovals(String tenantId);

    // ---- 统计 ----
    Map<String, Object> dashboardSummary(String tenantId, LocalDateTime todayStart);

    List<Map<String, Object>> runTrend(String tenantId, LocalDateTime from);

    List<Map<String, Object>> usageByModel(String tenantId, LocalDateTime from, LocalDateTime to);

    List<Map<String, Object>> usageByAgent(String tenantId, LocalDateTime from, LocalDateTime to);

    List<Map<String, Object>> usageByUser(String tenantId, LocalDateTime from, LocalDateTime to);

    List<Map<String, Object>> usageByDate(String tenantId, LocalDateTime from, LocalDateTime to);

    List<Map<String, Object>> usageByDept(String tenantId, LocalDateTime from, LocalDateTime to);

    Map<String, Object> usageSummary(String tenantId, LocalDateTime from, LocalDateTime to);

    Map<String, Object> userUsageSummary(String tenantId, Long userId, LocalDateTime from, LocalDateTime to);

    List<Map<String, Object>> usageFailureCategories(String tenantId, LocalDateTime from, LocalDateTime to);

    List<HotQuestion> hotQuestions(String tenantId, LocalDateTime from, int limit);

    /** 流程进化原始对话运行样本（单次查询，供应用层聚类相似问题） */
    List<Map<String, Object>> evolutionRuns(String tenantId, LocalDateTime from, int limit);
}
