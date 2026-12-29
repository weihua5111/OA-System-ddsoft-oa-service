package org.flowengine.workai.domain.model.ai;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Agent Runtime（/workai/assistant/runs）领域模型：
 * 运行主行复用 fe_ai_run（扩展运行时列），事件日志独立表 fe_ai_run_event，
 * 确认/审批复用 fe_ai_approval（扩展运行时列，run_code 非空即为 Run 审批）。
 */
public final class AiRunModels {

    private AiRunModels() {
    }

    /** SSE 事件日志行（seq 在单 run 内单调递增，lastEventId 重放依据） */
    public record RunEvent(Long id, Long runId, int seq, String eventType, String payloadJson,
                           LocalDateTime createTime) {
    }

    /** 运行主记录（fe_ai_run 一行 + 运行时扩展列）；可变对象供应用服务推进状态机。 */
    public static final class AgentRun {
        private Long id;
        private String runCode;
        private Long conversationId;
        private Long messageId;
        private Long agentId;
        private Long agentVersionId;
        private Long workflowId;
        private Long automationId;
        private Long userId;
        private String triggerType = "RUN";
        private String modelName;
        private String status = "idle";
        private String errorMessage;
        private String errorCode;
        private boolean errorRetryable;
        private int promptTokens;
        private int completionTokens;
        private int totalTokens;
        private BigDecimal cost = BigDecimal.ZERO;
        private int durationMs;
        private String inputText;
        private String outputText;
        private String stateJson;
        private String runMode;
        private String agentCode;
        private String client;
        private String clientRequestId;
        private String contextJson;
        private String planJson;
        private String pendingProposalJson;
        private String metaJson;
        private String summary;
        private int nextSeq;
        private LocalDateTime createTime;
        private LocalDateTime finishedTime;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getRunCode() {
            return runCode;
        }

        public void setRunCode(String runCode) {
            this.runCode = runCode;
        }

        public Long getConversationId() {
            return conversationId;
        }

        public void setConversationId(Long conversationId) {
            this.conversationId = conversationId;
        }

        public Long getMessageId() {
            return messageId;
        }

        public void setMessageId(Long messageId) {
            this.messageId = messageId;
        }

        public Long getAgentId() {
            return agentId;
        }

        public void setAgentId(Long agentId) {
            this.agentId = agentId;
        }

        public Long getAgentVersionId() {
            return agentVersionId;
        }

        public void setAgentVersionId(Long agentVersionId) {
            this.agentVersionId = agentVersionId;
        }

        public Long getWorkflowId() {
            return workflowId;
        }

        public void setWorkflowId(Long workflowId) {
            this.workflowId = workflowId;
        }

        public Long getAutomationId() {
            return automationId;
        }

        public void setAutomationId(Long automationId) {
            this.automationId = automationId;
        }

        public Long getUserId() {
            return userId;
        }

        public void setUserId(Long userId) {
            this.userId = userId;
        }

        public String getTriggerType() {
            return triggerType;
        }

        public void setTriggerType(String triggerType) {
            this.triggerType = triggerType;
        }

        public String getModelName() {
            return modelName;
        }

        public void setModelName(String modelName) {
            this.modelName = modelName;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public String getErrorMessage() {
            return errorMessage;
        }

        public void setErrorMessage(String errorMessage) {
            this.errorMessage = errorMessage;
        }

        public String getErrorCode() {
            return errorCode;
        }

        public void setErrorCode(String errorCode) {
            this.errorCode = errorCode;
        }

        public boolean isErrorRetryable() {
            return errorRetryable;
        }

        public void setErrorRetryable(boolean errorRetryable) {
            this.errorRetryable = errorRetryable;
        }

        public int getPromptTokens() {
            return promptTokens;
        }

        public void setPromptTokens(int promptTokens) {
            this.promptTokens = promptTokens;
        }

        public int getCompletionTokens() {
            return completionTokens;
        }

        public void setCompletionTokens(int completionTokens) {
            this.completionTokens = completionTokens;
        }

        public int getTotalTokens() {
            return totalTokens;
        }

        public void setTotalTokens(int totalTokens) {
            this.totalTokens = totalTokens;
        }

        public BigDecimal getCost() {
            return cost;
        }

        public void setCost(BigDecimal cost) {
            this.cost = cost;
        }

        public int getDurationMs() {
            return durationMs;
        }

        public void setDurationMs(int durationMs) {
            this.durationMs = durationMs;
        }

        public String getInputText() {
            return inputText;
        }

        public void setInputText(String inputText) {
            this.inputText = inputText;
        }

        public String getOutputText() {
            return outputText;
        }

        public void setOutputText(String outputText) {
            this.outputText = outputText;
        }

        public String getStateJson() {
            return stateJson;
        }

        public void setStateJson(String stateJson) {
            this.stateJson = stateJson;
        }

        public String getRunMode() {
            return runMode;
        }

        public void setRunMode(String runMode) {
            this.runMode = runMode;
        }

        public String getAgentCode() {
            return agentCode;
        }

        public void setAgentCode(String agentCode) {
            this.agentCode = agentCode;
        }

        public String getClient() {
            return client;
        }

        public void setClient(String client) {
            this.client = client;
        }

        public String getClientRequestId() {
            return clientRequestId;
        }

        public void setClientRequestId(String clientRequestId) {
            this.clientRequestId = clientRequestId;
        }

        public String getContextJson() {
            return contextJson;
        }

        public void setContextJson(String contextJson) {
            this.contextJson = contextJson;
        }

        public String getPlanJson() {
            return planJson;
        }

        public void setPlanJson(String planJson) {
            this.planJson = planJson;
        }

        public String getPendingProposalJson() {
            return pendingProposalJson;
        }

        public void setPendingProposalJson(String pendingProposalJson) {
            this.pendingProposalJson = pendingProposalJson;
        }

        public String getMetaJson() {
            return metaJson;
        }

        public void setMetaJson(String metaJson) {
            this.metaJson = metaJson;
        }

        public String getSummary() {
            return summary;
        }

        public void setSummary(String summary) {
            this.summary = summary;
        }

        public int getNextSeq() {
            return nextSeq;
        }

        public void setNextSeq(int nextSeq) {
            this.nextSeq = nextSeq;
        }

        public LocalDateTime getCreateTime() {
            return createTime;
        }

        public void setCreateTime(LocalDateTime createTime) {
            this.createTime = createTime;
        }

        public LocalDateTime getFinishedTime() {
            return finishedTime;
        }

        public void setFinishedTime(LocalDateTime finishedTime) {
            this.finishedTime = finishedTime;
        }
    }

    /** Run 确认/审批记录（fe_ai_approval 运行时列）；runCode 非空即为 Run 审批。 */
    public static final class RunApproval {
        private Long id;
        private Long runId;
        private String runCode;
        private Long conversationId;
        private Long messageId;
        private Long userId;
        private Long deptId;
        private Long agentId;
        private String toolCode;
        private String toolName;
        private String paramsJson;
        private String paramsDigest;
        private String summary;
        private String status;
        private String stepId;
        private String proposalId;
        private String idempotencyKey;
        private String risk;
        private int requiredApprovals = 1;
        private int reviewRound;
        private String approverIds;
        private Long confirmedBy;
        private LocalDateTime confirmedAt;
        private Long approverId;
        private LocalDateTime approveTime;
        private String rejectReason;
        private String resultText;
        private String errorMessage;
        private LocalDateTime expireTime;
        private String resumeJson;
        private String resultActionTraceId;
        private LocalDateTime createTime;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public Long getRunId() {
            return runId;
        }

        public void setRunId(Long runId) {
            this.runId = runId;
        }

        public String getRunCode() {
            return runCode;
        }

        public void setRunCode(String runCode) {
            this.runCode = runCode;
        }

        public Long getConversationId() {
            return conversationId;
        }

        public void setConversationId(Long conversationId) {
            this.conversationId = conversationId;
        }

        public Long getMessageId() {
            return messageId;
        }

        public void setMessageId(Long messageId) {
            this.messageId = messageId;
        }

        public Long getUserId() {
            return userId;
        }

        public void setUserId(Long userId) {
            this.userId = userId;
        }

        public Long getDeptId() {
            return deptId;
        }

        public void setDeptId(Long deptId) {
            this.deptId = deptId;
        }

        public Long getAgentId() {
            return agentId;
        }

        public void setAgentId(Long agentId) {
            this.agentId = agentId;
        }

        public String getToolCode() {
            return toolCode;
        }

        public void setToolCode(String toolCode) {
            this.toolCode = toolCode;
        }

        public String getToolName() {
            return toolName;
        }

        public void setToolName(String toolName) {
            this.toolName = toolName;
        }

        public String getParamsJson() {
            return paramsJson;
        }

        public void setParamsJson(String paramsJson) {
            this.paramsJson = paramsJson;
        }

        public String getParamsDigest() {
            return paramsDigest;
        }

        public void setParamsDigest(String paramsDigest) {
            this.paramsDigest = paramsDigest;
        }

        public String getSummary() {
            return summary;
        }

        public void setSummary(String summary) {
            this.summary = summary;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public String getStepId() {
            return stepId;
        }

        public void setStepId(String stepId) {
            this.stepId = stepId;
        }

        public String getProposalId() {
            return proposalId;
        }

        public void setProposalId(String proposalId) {
            this.proposalId = proposalId;
        }

        public String getIdempotencyKey() {
            return idempotencyKey;
        }

        public void setIdempotencyKey(String idempotencyKey) {
            this.idempotencyKey = idempotencyKey;
        }

        public String getRisk() {
            return risk;
        }

        public void setRisk(String risk) {
            this.risk = risk;
        }

        public int getRequiredApprovals() {
            return requiredApprovals;
        }

        public void setRequiredApprovals(int requiredApprovals) {
            this.requiredApprovals = requiredApprovals;
        }

        public int getReviewRound() {
            return reviewRound;
        }

        public void setReviewRound(int reviewRound) {
            this.reviewRound = reviewRound;
        }

        public String getApproverIds() {
            return approverIds;
        }

        public void setApproverIds(String approverIds) {
            this.approverIds = approverIds;
        }

        public Long getConfirmedBy() {
            return confirmedBy;
        }

        public void setConfirmedBy(Long confirmedBy) {
            this.confirmedBy = confirmedBy;
        }

        public LocalDateTime getConfirmedAt() {
            return confirmedAt;
        }

        public void setConfirmedAt(LocalDateTime confirmedAt) {
            this.confirmedAt = confirmedAt;
        }

        public Long getApproverId() {
            return approverId;
        }

        public void setApproverId(Long approverId) {
            this.approverId = approverId;
        }

        public LocalDateTime getApproveTime() {
            return approveTime;
        }

        public void setApproveTime(LocalDateTime approveTime) {
            this.approveTime = approveTime;
        }

        public String getRejectReason() {
            return rejectReason;
        }

        public void setRejectReason(String rejectReason) {
            this.rejectReason = rejectReason;
        }

        public String getResultText() {
            return resultText;
        }

        public void setResultText(String resultText) {
            this.resultText = resultText;
        }

        public String getErrorMessage() {
            return errorMessage;
        }

        public void setErrorMessage(String errorMessage) {
            this.errorMessage = errorMessage;
        }

        public LocalDateTime getExpireTime() {
            return expireTime;
        }

        public void setExpireTime(LocalDateTime expireTime) {
            this.expireTime = expireTime;
        }

        public String getResumeJson() {
            return resumeJson;
        }

        public void setResumeJson(String resumeJson) {
            this.resumeJson = resumeJson;
        }

        public String getResultActionTraceId() {
            return resultActionTraceId;
        }

        public void setResultActionTraceId(String resultActionTraceId) {
            this.resultActionTraceId = resultActionTraceId;
        }

        public LocalDateTime getCreateTime() {
            return createTime;
        }

        public void setCreateTime(LocalDateTime createTime) {
            this.createTime = createTime;
        }
    }
}
