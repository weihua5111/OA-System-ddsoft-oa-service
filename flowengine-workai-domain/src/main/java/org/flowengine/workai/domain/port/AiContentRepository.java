package org.flowengine.workai.domain.port;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.Automation;
import org.flowengine.workai.domain.model.ai.AiModels.AutomationClaim;
import org.flowengine.workai.domain.model.ai.AiModels.EvalCase;
import org.flowengine.workai.domain.model.ai.AiModels.EvalRun;
import org.flowengine.workai.domain.model.ai.AiModels.Knowledge;
import org.flowengine.workai.domain.model.ai.AiModels.KnowledgeChunk;
import org.flowengine.workai.domain.model.ai.AiModels.KnowledgeDoc;
import org.flowengine.workai.domain.model.ai.AiModels.Memory;
import org.flowengine.workai.domain.model.ai.AiModels.Prompt;
import org.flowengine.workai.domain.model.ai.AiModels.PromptVersion;
import org.flowengine.workai.domain.model.ai.AiModels.Skill;
import org.flowengine.workai.domain.model.ai.AiModels.Workflow;
import org.flowengine.workai.domain.model.ai.AiModels.WorkflowVersion;

/** 知识库、提示词、工作流、自动化、技能、记忆、评测的持久化端口。 */
public interface AiContentRepository {

    // ---- 知识库 ----
    List<Knowledge> listKnowledge(String tenantId);

    Knowledge findKnowledge(String tenantId, Long id);

    Knowledge insertKnowledge(String tenantId, Long userId, Knowledge k);

    int updateKnowledge(String tenantId, Long userId, Knowledge k);

    int deleteKnowledge(String tenantId, Long id, Long userId);

    KnowledgeDoc insertDoc(String tenantId, Long userId, KnowledgeDoc d);

    int finishDocIngest(String tenantId, Long docId, int charCount, int chunkCount, String status,
                        String errorMessage);

    int deleteDoc(String tenantId, Long docId, Long userId);

    List<KnowledgeDoc> listDocs(String tenantId, Long kbId);

    KnowledgeDoc findDoc(String tenantId, Long id);

    void insertChunks(String tenantId, List<KnowledgeChunk> chunks);

    int deleteChunksByDoc(String tenantId, Long docId);

    void updateChunkEmbeddings(String tenantId, List<KnowledgeChunk> chunks);

    List<KnowledgeChunk> listChunks(String tenantId, Long kbId, int limit);

    // ---- 提示词 ----
    List<Prompt> listPrompts(String tenantId);

    Prompt findPrompt(String tenantId, Long id);

    Prompt insertPrompt(String tenantId, Long userId, Prompt p);

    int updatePrompt(String tenantId, Long userId, Prompt p);

    int deletePrompt(String tenantId, Long id, Long userId);

    List<PromptVersion> listPromptVersions(String tenantId, Long promptId);

    PromptVersion findPromptVersion(String tenantId, Long promptId, int versionNo);

    int nextPromptVersionNo(String tenantId, Long promptId);

    void insertPromptVersion(String tenantId, Long userId, PromptVersion v);

    int updatePromptCurrentVersion(String tenantId, Long userId, Long promptId, int versionNo);

    // ---- 工作流 ----
    List<Workflow> listWorkflows(String tenantId);

    Workflow findWorkflow(String tenantId, Long id);

    Workflow insertWorkflow(String tenantId, Long userId, Workflow w);

    int updateWorkflow(String tenantId, Long userId, Workflow w);

    int updateWorkflowPublished(String tenantId, Long userId, Long id, int versionNo, Long versionId);

    int deleteWorkflow(String tenantId, Long id, Long userId);

    WorkflowVersion insertWorkflowVersion(String tenantId, Long userId, Long workflowId, int versionNo,
                                          String graphJson, Long modelId, String publishNote);

    List<WorkflowVersion> listWorkflowVersions(String tenantId, Long workflowId);

    WorkflowVersion findWorkflowVersion(String tenantId, Long id);

    // ---- 自动化 ----
    List<Automation> listAutomations(String tenantId);

    List<Automation> listArchivedAutomations(String tenantId);

    Automation findAutomation(String tenantId, Long id);

    Automation findAutomationByWebhookKey(String webhookKey);

    /** 原子抢占到期的计划任务：同一行只会被一个实例持有租约，直到执行完成或租约过期。 */
    List<AutomationClaim> claimDueAutomations(LocalDateTime now, LocalDateTime leaseUntil, String leaseOwner, int limit);

    Automation insertAutomation(String tenantId, Long userId, Automation a);

    int updateAutomation(String tenantId, Long userId, Automation a);

    int deleteAutomation(String tenantId, Long id, Long userId);

    /**
     * 回写自动化执行结果。leaseOwner 非空时按租约持有者做 CAS 并释放租约；
     * clearRunKey=true 时清空本次计划执行的幂等键，下一次计划会生成新的 key。
     */
    int updateAutomationRun(String tenantId, Long id, String leaseOwner, boolean clearRunKey,
                            LocalDateTime lastRunTime, String lastStatus, String lastError,
                            LocalDateTime nextRunTime, int retryCount, LocalDateTime nextRetryTime);

    int setAutomationArchived(String tenantId, Long id, Long userId, boolean archived, LocalDateTime nextRunTime);

    // ---- 技能 / 记忆 ----
    List<Skill> listSkills(String tenantId);

    Skill findSkill(String tenantId, Long id);

    Skill insertSkill(String tenantId, Long userId, Skill s);

    int updateSkill(String tenantId, Long userId, Skill s);

    int deleteSkill(String tenantId, Long id, Long userId);

    List<Memory> listMemories(String tenantId, Long userId, boolean onlyEnabled);

    Memory insertMemory(String tenantId, Long userId, Memory m);

    int updateMemoryEnabled(String tenantId, Long id, Long userId, boolean enabled);

    int deleteMemory(String tenantId, Long id, Long userId);

    // ---- 评测 ----
    List<EvalCase> listEvalCases(String tenantId, Long agentId);

    EvalCase findEvalCase(String tenantId, Long id);

    EvalCase insertEvalCase(String tenantId, Long userId, EvalCase c);

    int updateEvalCase(String tenantId, Long userId, EvalCase c);

    int deleteEvalCase(String tenantId, Long id, Long userId);

    EvalRun insertEvalRun(String tenantId, EvalRun r);

    List<EvalRun> listEvalRuns(String tenantId, Long caseId, int limit);

    List<EvalRun> listEvalRunsByAgent(String tenantId, Long agentId, int limit);

    /** 存在启用评测用例的租户+智能体组合（供定时回归任务遍历） */
    List<Map<String, Object>> listEvalTargets();
}

