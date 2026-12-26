package org.flowengine.workai.domain.model.ai;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * AI 平台领域模型集合（纯数据记录，零框架依赖）。
 * <p>所有 id 为雪花 Long；在接口层统一转字符串输出，避免 JS 精度丢失。
 * 密钥密文只存在于基础设施层，领域模型只携带脱敏串或调用期明文。
 */
public final class AiModels {

    private AiModels() {
    }

    /** 能力执行上下文：身份透传的唯一载体，禁止从线程上下文偷取用户 */
    public record CapabilityContext(String tenantId, Long userId, Long deptId, boolean admin, String ip,
                                    Long runId, Long conversationId, Long messageId) {
    }

    public record Provider(Long id, String code, String name, String type, String baseUrl, String apiKeyMasked,
                           int timeoutSeconds, int maxOutputTokens, String status, int sort, String remark) {
    }

    public record ProviderWithKey(Provider provider, String apiKey) {
        @Override
        public String toString() {
            return "ProviderWithKey[provider=" + provider.code() + ", apiKey=***]";
        }
    }

    public record Model(Long id, Long providerId, String providerCode, String modelKey, String displayName,
                        String modelType, Integer contextLength, int maxOutput,
                        BigDecimal inputPrice, BigDecimal outputPrice, String isDefault, String status,
                        int sort, String remark) {
    }

    public record ModelConnection(ProviderWithKey provider, Model model) {
    }

    public record Agent(Long id, String code, String name, String avatar, String description, String category,
                        String welcome, List<String> suggestions, String systemPrompt, Long modelId,
                        BigDecimal temperature, int maxTokens, List<String> toolCodes, List<Long> knowledgeIds,
                        Long workflowId, List<Long> skillIds, String scopeType, List<String> scopeIds,
                        boolean outputSafety, String status, Long publishedVersionId, int publishedVersion, int sort) {
    }

    public record AgentVersion(Long id, Long agentId, int versionNo, String snapshotJson, String publishNote,
                               LocalDateTime createTime) {
    }

    public record CapabilitySetting(String code, boolean enabled, String approvalMode, String remark) {
    }

    public record AclRule(Long id, String subjectType, String subjectId, String toolCode, String effect,
                          String remark) {
    }

    public record Conversation(Long id, Long userId, Long agentId, Long agentVersionId, String title, boolean pinned,
                               LocalDateTime lastMessageTime, LocalDateTime createTime) {
    }

    public record Message(Long id, Long conversationId, Long userId, String role, String content, String reasoning,
                          String toolCalls, String citations, Long approvalId, Long runId, int promptTokens,
                          int completionTokens, String feedback, String feedbackReason, String attachments,
                          LocalDateTime createTime) {
    }

    public record Run(Long id, Long conversationId, Long messageId, Long agentId, Long agentVersionId,
                      Long workflowId, Long automationId, Long userId, String triggerType, String modelName,
                      String status, String errorMessage, int promptTokens, int completionTokens, int totalTokens,
                      BigDecimal cost, int durationMs, String inputText, String outputText, String stateJson,
                      LocalDateTime createTime, LocalDateTime finishedTime) {
    }

    public record RunStep(Long id, Long runId, int seq, String stepType, String name, String status,
                          String inputText, String outputText, int durationMs, String errorMessage,
                          LocalDateTime createTime) {
    }

    public record Approval(Long id, Long runId, Long conversationId, Long messageId, Long userId, Long deptId,
                           Long agentId, String toolCode, String toolName, String paramsJson, String paramsDigest,
                           String summary, String status, Long approverId, LocalDateTime approveTime,
                           String rejectReason, String resultText, String errorMessage, LocalDateTime expireTime,
                           String resumeJson, LocalDateTime createTime) {
    }

    public record AuditLog(Long id, Long userId, Long agentId, Long runId, String toolCode, String paramsDigest,
                           String resultDigest, boolean success, int durationMs, String ip, String errorMessage,
                           LocalDateTime createTime) {
    }

    public record Knowledge(Long id, String name, String description, Long embeddingModelId, int chunkSize,
                            int chunkOverlap, int topK, String scopeType, String scopeIds, LocalDateTime createTime) {
    }

    public record KnowledgeDoc(Long id, Long kbId, String name, String sourceType, String sourceRef, String fileName,
                               String content, int charCount, int chunkCount, String status, String errorMessage,
                               LocalDateTime createTime) {
    }

    public record KnowledgeChunk(Long id, Long kbId, Long docId, int seq, String content, int tokenCount,
                                 String embedding) {
    }

    public record Prompt(Long id, String name, String category, String description, String content,
                         List<String> variables, String tags, int currentVersion, LocalDateTime updateTime) {
    }

    public record PromptVersion(Long id, Long promptId, int versionNo, String content, List<String> variables,
                                String tags, String changeNote, LocalDateTime createTime) {
    }

    public record Workflow(Long id, String name, String description, Long modelId, String graphJson, String status,
                           int version, Long publishedVersionId, LocalDateTime updateTime) {
    }

    public record WorkflowVersion(Long id, Long workflowId, int versionNo, String graphJson, Long modelId,
                                  String publishNote, LocalDateTime createTime) {
    }

    public record Automation(Long id, String tenantId, String name, String triggerType, String cronExpr,
                             LocalDateTime runAt, String webhookKey, String targetType, Long targetId,
                             String inputText, Long runAsUserId, boolean enabled, LocalDateTime lastRunTime,
                             String lastStatus, String lastError, LocalDateTime nextRunTime,
                             int maxRetries, int retryCount, boolean archived, LocalDateTime nextRetryTime) {
    }

    /** 调度抢占结果：runKey 在当前计划执行及其重试链中保持稳定 */
    public record AutomationClaim(Automation automation, String runKey) {
    }

    public record Skill(Long id, String name, String description, String content, String version, String status,
                        String sourceFile, String reviewNote, LocalDateTime updateTime) {
    }

    public record Memory(Long id, Long userId, String category, String content, boolean enabled, String source,
                         LocalDateTime createTime) {
    }

    public record EvalCase(Long id, String name, Long agentId, String inputText, String expectedText,
                           String matchMode, boolean enabled) {
    }

    /** 会话级跨轮变量持久化状态（revision 用于乐观并发控制） */
    public record ConversationState(Long conversationId, String variablesJson, int revision) {
    }

    /** 点踩反馈候选：助手回答 + 对应的用户提问，用于沉淀评测用例 */
    public record FeedbackCandidate(Long messageId, Long conversationId, Long agentId, String question,
                                    String answer, String reason, LocalDateTime createTime) {
    }

    public record EvalRun(Long id, Long caseId, Long agentId, Long agentVersionId, String batchId, Long runId,
                          String answer, boolean passed, BigDecimal score, int durationMs, int totalTokens,
                          String errorMessage, LocalDateTime createTime) {
    }

    /** 知识检索命中 */
    public record KnowledgeHit(Long docId, String docName, Long chunkId, String content, double score) {
    }

    /** 热路径问题聚类项 */
    public record HotQuestion(String question, long count, Integer lastTokens, Integer lastDurationMs) {
    }
}
