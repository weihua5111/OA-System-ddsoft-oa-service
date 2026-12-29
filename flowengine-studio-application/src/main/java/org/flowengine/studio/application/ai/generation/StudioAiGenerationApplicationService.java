package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.application.ai.StudioAiDraftApplicationService;
import org.flowengine.studio.application.ai.context.ContextAssemblyRequest;
import org.flowengine.studio.application.ai.context.ContextAssemblyResult;
import org.flowengine.studio.application.ai.context.CostBudgetGuard;
import org.flowengine.studio.application.ai.context.GenerationCache;
import org.flowengine.studio.application.ai.context.GenerationCostTracker;
import org.flowengine.studio.application.ai.context.JsonOutputConstraintAssembler;
import org.flowengine.studio.application.ai.context.PromptVersionRegistry;
import org.flowengine.studio.application.ai.context.StudioContextAssembler;
import org.flowengine.studio.application.ai.observability.GenerationTracePort;
import org.flowengine.studio.application.ai.observability.GenerationTraceStep;
import org.flowengine.studio.application.ai.patch.PatchDraftPayload;
import org.flowengine.studio.application.ai.patch.RevisionConflictException;
import org.flowengine.studio.application.ai.patch.StudioPatchEngine;
import org.flowengine.studio.application.ai.patch.StudioPatchParser;
import org.flowengine.studio.application.ai.session.SessionContextAssembler;
import org.flowengine.studio.application.ai.session.StudioAiSessionApplicationService;
import org.flowengine.studio.domain.ai.AiGenerationRequest;
import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.AiTaskType;
import org.flowengine.studio.domain.ai.AiUiGenerationMode;
import org.flowengine.studio.domain.ai.generation.DraftNavigationEvent;
import org.flowengine.studio.domain.ai.generation.DraftPagePlan;
import org.flowengine.studio.domain.ai.generation.DraftTargetType;
import org.flowengine.studio.domain.ai.generation.GenerationIntent;
import org.flowengine.studio.domain.ai.generation.GenerationStatus;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.ai.generation.StudioAiGenerationRepository;
import org.flowengine.studio.domain.ai.session.StudioAiSession;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * STUDIO-AI-08 生成编排服务：
 * Plan → Generate → Compile → Validate → (Repair ≤2 轮) → Diff → Draft 流水线 + SSE v2 事件流。
 * <p>
 * 不变量：
 * <ul>
 *   <li>run 开始即落 {@code studio_ai_generation}（RUNNING），结束更新为
 *       SUCCEEDED / FAILED / CANCELLED，并记录模型 / token / 耗时 / 修复次数 / 错误码；</li>
 *   <li>取消 / 超时 / 上游异常 / 校验修复耗尽均不落库草稿（只标 run 终态 + errorCode）；</li>
 *   <li>模型调用只经窄端口 {@link StudioGenerationModelPort}，校验只经
 *       {@link GenerationValidatorPort}，草稿只经既有 {@code StudioAiDraftApplicationService#createDraft}；</li>
 *   <li>绝不直接写页面：生成只产出 run 记录与草稿，草稿应用/回退仍走既有 Action Mesh；</li>
 *   <li>日志、摘要与事件不含密钥与 prompt 原文（摘要只存 prompt 摘要与长度）。</li>
 * </ul>
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StudioAiGenerationApplicationService {

    public static final int MAX_REPAIR_ROUNDS = 2;
    public static final int TERMINAL_STATUS_LIMIT = 50;
    /** 与协议契约 spec/studio/generation-protocol/v2.json 的 enums.errorCode 逐项一致。 */
    public static final List<String> ERROR_CODES = List.of(
            "CANCELLED",
            "MODEL_TIMEOUT",
            "MODEL_TRUNCATED",
            "MODEL_EMPTY_OUTPUT",
            "MODEL_RATE_LIMITED",
            "MODEL_UPSTREAM_ERROR",
            "MODEL_GATEWAY_UNAVAILABLE",
            "MODEL_SECRET_RESOLVE_FAILED",
            "MODEL_BASE_URL_MISSING",
            "MODEL_CONFIG_ERROR",
            "MODEL_REQUEST_INVALID",
            "VALIDATION_FAILED",
            "UNSAFE_OUTPUT",
            "DRAFT_CREATE_FAILED",
            "PAGE_UNAVAILABLE",
            "GENERATION_FAILED",
            "AI_BUSY",
            "REVISION_CONFLICT",
            "PATCH_REWRITE_REJECTED",
            "PATCH_OUT_OF_SELECTION",
            "PATCH_TARGET_NOT_FOUND",
            "PATCH_OP_UNSUPPORTED",
            "PATCH_ID_CONFLICT",
            "PATCH_INVALID",
            "SESSION_INVALID",
            "COST_BUDGET_EXCEEDED"
    );

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MAX_SUMMARY_ERRORS = 20;
    private static final int MAX_DELTA_CHARS = 500;
    private static final double TEMPERATURE = 0.2d;
    // 20261227-chenweihua STUDIO-AI-13 集成：提示词模板 id 常量（与 spec/prompts/studio-generation/v1 一致）
    private static final String SYSTEM_PROMPT_ID = "studio.generation.system";
    private static final String USER_PROMPT_ID = "studio.generation.user";
    private static final String REPAIR_PROMPT_ID = "studio.generation.repair";

    private final StudioAiGenerationRepository repository;
    private final StudioGenerationModelPort modelPort;
    private final GenerationValidatorPort validatorPort;
    private final StudioGenerationPagePort pagePort;
    private final StudioAiDraftApplicationService draftService;
    private final GenerationAuditPort auditPort;
    private final GenerationRunRegistry runRegistry;

    /**
     * 20261227-chenweihua STUDIO-AI-10：多轮编辑会话应用服务（可选字段注入保持既有构造签名；
     * 未装配时多轮编辑仍可运行但不持久化会话上下文）。
     */
    @Autowired(required = false)
    private StudioAiSessionApplicationService sessionService;

    /** 仅供同包单测装配会话服务（生产环境由 Spring 字段注入）。 */
    void bindSessionService(StudioAiSessionApplicationService sessionService) {
        this.sessionService = sessionService;
    }

    // 20261227-chenweihua STUDIO-AI-13 集成：以下依赖全部为可选字段注入（保持 @RequiredArgsConstructor 构造签名不变）；
    // 未装配时回退既有 GenerationPromptBuilder 静态提示词与零成本守卫行为，保证可灰度与既有单测不破。
    @Autowired(required = false)
    private StudioContextAssembler contextAssembler;
    @Autowired(required = false)
    private PromptVersionRegistry promptVersionRegistry;
    @Autowired(required = false)
    private JsonOutputConstraintAssembler jsonOutputConstraintAssembler;
    @Autowired(required = false)
    private GenerationCostTracker costTracker;
    @Autowired(required = false)
    private CostBudgetGuard costBudgetGuard;
    @Autowired(required = false)
    private GenerationCache generationCache;

    /**
     * 20261228-chenweihua STUDIO-AI-17：生成链路逐步 trace 端口（可选字段注入；未装配时不记录 trace，
     * 不改变既有阶段摘要与事件行为）。
     */
    @Autowired(required = false)
    private GenerationTracePort tracePort;

    /** 仅供同包单测装配链路 trace 端口（生产环境由 Spring 字段注入）。 */
    void bindTracePort(GenerationTracePort tracePort) {
        this.tracePort = tracePort;
    }

    /** 仅供同包单测装配上下文装配器（生产环境由 Spring 字段注入）。 */
    void bindContextAssembler(StudioContextAssembler contextAssembler) {
        this.contextAssembler = contextAssembler;
    }

    /** 仅供同包单测装配提示词版本注册表。 */
    void bindPromptVersionRegistry(PromptVersionRegistry promptVersionRegistry) {
        this.promptVersionRegistry = promptVersionRegistry;
    }

    /** 仅供同包单测装配 JSON 输出约束组装器。 */
    void bindJsonOutputConstraintAssembler(JsonOutputConstraintAssembler jsonOutputConstraintAssembler) {
        this.jsonOutputConstraintAssembler = jsonOutputConstraintAssembler;
    }

    /** 仅供同包单测装配成本统计与预算守卫。 */
    void bindCostTracking(GenerationCostTracker costTracker, CostBudgetGuard costBudgetGuard) {
        this.costTracker = costTracker;
        this.costBudgetGuard = costBudgetGuard;
    }

    /** 仅供同包单测装配生成结果缓存。 */
    void bindGenerationCache(GenerationCache generationCache) {
        this.generationCache = generationCache;
    }

    /**
     * 执行一次生成 run。所有业务失败都在本方法内收敛为 run 终态 + error/done 事件，
     * 不向调用方抛业务异常（仅参数非法在 {@link GenerationRunCommand} 构造期抛出）。
     */
    public GenerationRunResult run(GenerationRunCommand command,
                                   GenerationCancelToken cancelToken,
                                   Consumer<GenerationEvent> sink) {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(sink, "sink");
        GenerationCancelToken token = cancelToken == null ? new GenerationCancelToken() : cancelToken;
        long startedNanos = System.nanoTime();
        String runId = UUID.randomUUID().toString();
        RunState state = new RunState();
        state.startedNanos = startedNanos;
        StudioAiGeneration run = newRunRecord(command, runId, state);
        repository.insert(run);
        runRegistry.register(runId, token);
        traceStep(runId, state, "run", GenerationStatus.RUNNING.name(), 0L, 0L, 0, 0, null);
        auditSafely(new GenerationAuditPort.AuditRecord("generation.started", runId, command.tenantId(),
                String.valueOf(command.userId()), command.intent().name(), GenerationStatus.RUNNING.name(),
                null, 0, null, 0, 0, 0));
        try {
            token.throwIfCancelled();
            emit(sink, GenerationEvent.of(GenerationEventType.RUN_STARTED,
                    "runId", runId, "sessionId", run.getSessionId(), "intent", command.intent().name()));

            // 20261227-chenweihua STUDIO-AI-09：先解析并校验草稿目标类型（显式 targetType 优先，
            // 其次 pageId → PAGE_PATCH、CREATE_PROJECT → NEW_PROJECT、projectId → NEW_PAGE，否则不落草稿）
            state.targetType = resolveTargetType(command);
            validateTargetCommand(command, state.targetType);
            state.baseRevision = command.baseRevision();
            // 20261227-chenweihua STUDIO-AI-10：多轮按元素 id Patch 模式（pageId + baseRevision + PAGE_PATCH）
            state.patchMode = state.targetType == DraftTargetType.PAGE_PATCH
                    && command.baseRevision() != null && command.pageId() != null;
            // 20261227-chenweihua STUDIO-AI-13 集成：日累计成本预算预检（降级则不加载页面/不调用模型，直接失败并可审计）
            precheckDailyBudget(command, runId, state);
            // 页面存在性/归属在调用模型前校验（失败不浪费模型调用、不落草稿）
            if (command.pageId() != null) {
                loadPageSnapshot(command, state);
                if (state.patchMode) {
                    loadOrCreateSession(command, state);
                    run.setSessionId(state.sessionId);
                    // baseRevision 冲突在调用模型前安全拒绝（不创建/不修改草稿，会话记录错误码并保留历史）
                    verifyBaseRevision(command, state);
                }
            } else if (state.targetType == DraftTargetType.NEW_PAGE) {
                state.projectId = command.projectId();
            }

            if (state.patchMode) {
                runPatchPipeline(command, runId, token, startedNanos, state, sink);
            } else {
                runFullPagePipeline(command, runId, token, startedNanos, state, sink);
            }

            // 6) 成功收尾
            // 20261227-chenweihua STUDIO-AI-13 集成：模型调用完成后评估日累计+单 run 成本预算（WARN/DEGRADED 写入 summary，不改写已成功状态）
            evaluateRunBudget(command, state, runId);
            long latencyMs = elapsedMs(startedNanos);
            applyCounters(run, state, latencyMs);
            run.setStatus(GenerationStatus.SUCCEEDED.name())
                    .setErrorCode(null)
                    .setSessionId(state.sessionId != null ? state.sessionId : run.getSessionId())
                    .setDraftId(state.draftId)
                    .setPageId(command.pageId())
                    .setProjectId(state.projectId != null ? state.projectId : command.projectId())
                    .setResultSummaryJson(writeJson(resultSummary(state, true, null)))
                    .setUpdateTime(LocalDateTime.now());
            repository.updateRun(run);
            // 20261227-chenweihua STUDIO-AI-13 集成：run 结束成本事件（尽力而为，异常不影响主流程）
            recordCostSafely(command, state, runId, GenerationStatus.SUCCEEDED.name(), latencyMs);
            emitQuietly(sink, GenerationEvent.of(GenerationEventType.DONE,
                    "runId", runId, "status", GenerationStatus.SUCCEEDED.name(), "usage", usagePayload(state, latencyMs)));
            auditSafely(new GenerationAuditPort.AuditRecord("generation.finished", runId, command.tenantId(),
                    String.valueOf(command.userId()), command.intent().name(), GenerationStatus.SUCCEEDED.name(),
                    state.draftId, state.repairCount, null, state.promptTokens, state.completionTokens, latencyMs));
            traceStep(runId, state, GenerationTraceStep.TERMINAL_STEP, GenerationStatus.SUCCEEDED.name(),
                    latencyMs, latencyMs, state.promptTokens, state.completionTokens, null);
            return new GenerationRunResult(runId, GenerationStatus.SUCCEEDED, null, state.draftId,
                    command.pageId(), run.getProjectId(), state.previewJson, state.aiResult, state.diff, run);
        } catch (GenerationException ex) {
            boolean cancelled = ex instanceof GenerationException.Cancelled;
            GenerationStatus status = cancelled ? GenerationStatus.CANCELLED : GenerationStatus.FAILED;
            String errorCode = cancelled ? "CANCELLED" : ex.code();
            return finishFailure(command, run, state, status, errorCode, ex.getMessage(), ex.retryable(),
                    startedNanos, sink);
        } catch (RuntimeException ex) {
            log.warn("[StudioAiGen] 生成异常 runId={} error={}", runId, GenerationSanitizer.sanitizeMessage(ex.getMessage()));
            return finishFailure(command, run, state, GenerationStatus.FAILED, "GENERATION_FAILED",
                    ex.getMessage(), true, startedNanos, sink);
        } finally {
            runRegistry.unregister(runId, token);
        }
    }

    /**
     * 整页生成流水线（AI-08/09/12 既有行为）：Plan → Generate → Compile/Validate/Repair → Diff → Draft。
     * 多轮补丁（AI-10）走 {@link #runPatchPipeline}，两条流水线共用成功收尾与失败收敛。
     */
    private void runFullPagePipeline(GenerationRunCommand command, String runId, GenerationCancelToken token,
                                     long startedNanos, RunState state, Consumer<GenerationEvent> sink) {
        // 1) Plan（确定性蓝图）
        token.throwIfCancelled();
        long stageStart = System.nanoTime();
        emit(sink, GenerationEvent.of(GenerationEventType.PLAN,
                GenerationPlanBuilder.build(command.prompt(), command.intent(), command.pageId() != null)));
        addStage(runId, state, "plan", stageStart);

        // 2) 上下文装配 + system 提示词解析（20261227-chenweihua STUDIO-AI-13 集成；未装配依赖时回退既有静态提示词）
        token.throwIfCancelled();
        long contextStart = System.nanoTime();
        String systemPrompt = resolveFullPageSystemPrompt(command, state, runId);
        addStage(runId, state, "context", contextStart);

        // 2.1) Generate（可选生成缓存：默认关闭；命中则跳过模型调用但仍走解析+严格校验）
        token.throwIfCancelled();
        checkTimeout(command, startedNanos);
        emit(sink, GenerationEvent.of(GenerationEventType.DELTA, "sectionIndex", 0, "text", "正在生成页面结构"));
        String rawOutput = lookupCachedOutput(command, state);
        if (rawOutput == null) {
            rawOutput = callModel(command, runId, token, startedNanos,
                    GenerationPromptBuilder.generationUserPrompt(command), state, sink, "generate", systemPrompt)
                    .content();
        }
        state.rawOutput = rawOutput;

        // 3) Compile → Validate → Repair 循环（≤ MAX_REPAIR_ROUNDS）
        GenerationValidationOutcome outcome = compileAndValidate(runId, rawOutput, state,
                state.targetType == DraftTargetType.NEW_PAGE || state.targetType == DraftTargetType.NEW_PROJECT);
        while (true) {
            token.throwIfCancelled();
            checkTimeout(command, startedNanos);
            List<Map<String, Object>> errorsPayload = errorPayloads(outcome.issues());
            state.lastErrors = errorsPayload;
            if (outcome.ok()) {
                state.normalizedNodes = outcome.normalizedNodes();
                state.compiledDocument = outcome.compiledDocument();
                emit(sink, GenerationEvent.of(GenerationEventType.SECTION,
                        "sectionIndex", 0, "nodes", outcome.compiledNodePayloads()));
                emit(sink, GenerationEvent.of(GenerationEventType.VALIDATION,
                        "ok", true, "errors", List.of()));
                break;
            }
            emit(sink, GenerationEvent.of(GenerationEventType.VALIDATION,
                    "ok", false, "errors", errorsPayload));
            if (state.repairCount >= MAX_REPAIR_ROUNDS) {
                boolean unsafe = outcome.issues().stream().anyMatch(i -> "UNSAFE_CONTENT".equals(i.code()));
                throw new GenerationException.ValidationFailed(
                        unsafe ? "UNSAFE_OUTPUT" : "VALIDATION_FAILED",
                        "生成结果校验失败（已修复 " + state.repairCount + " 轮）",
                        outcome.issues());
            }
            state.repairCount++;
            emit(sink, GenerationEvent.of(GenerationEventType.REPAIR,
                    "round", state.repairCount, "errors", errorsPayload));
            token.throwIfCancelled();
            checkTimeout(command, startedNanos);
            emit(sink, GenerationEvent.of(GenerationEventType.DELTA, "sectionIndex", 0,
                    "text", "正在修正校验错误（第 " + state.repairCount + " 轮）"));
            // 20261227-chenweihua STUDIO-AI-13 集成：修复轮保持同一 system prompt（含上下文装配与 JSON 约束）
            rawOutput = callModel(command, runId, token, startedNanos,
                    GenerationPromptBuilder.repairUserPrompt(command, rawOutput, outcome.issues()),
                    state, sink, "repair", systemPrompt).content();
            state.rawOutput = rawOutput;
            outcome = compileAndValidate(runId, rawOutput, state,
                    state.targetType == DraftTargetType.NEW_PAGE || state.targetType == DraftTargetType.NEW_PROJECT);
        }

        // 4) Diff（对比现有页面快照；无页面时为全部新增）
        token.throwIfCancelled();
        checkTimeout(command, startedNanos);
        long diffStart = System.nanoTime();
        String existingContent = state.snapshot == null ? null : state.snapshot.content();
        GenerationDiff diff = GenerationDiffCalculator.diff(state.normalizedNodes, existingContent);
        state.diff = diff;
        emit(sink, GenerationEvent.of(GenerationEventType.DIFF, diff.toPayload()));
        addStage(runId, state, "diff", diffStart);

        // 5) Draft（仅成功路径且指定 pageId 时落草稿；草稿创建在取消/超时检查之后）
        token.throwIfCancelled();
        checkTimeout(command, startedNanos);
        AiGenerationResult aiResult = new AiGenerationResult(
                AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE, state.normalizedNodes, List.of());
        state.aiResult = aiResult;
        StudioAiDraft draft = null;
        if (state.targetType == DraftTargetType.PAGE_PATCH) {
            long draftStart = System.nanoTime();
            draft = createDraft(command, state, aiResult);
            state.draftId = draft.getId();
            state.previewJson = draft.getPreviewJson();
            Map<String, Object> draftPayload = new LinkedHashMap<>();
            draftPayload.put("draftId", draft.getId());
            draftPayload.put("targetType", DraftTargetType.PAGE_PATCH.name());
            draftPayload.put("baseRevision", draft.getBaseRevision());
            draftPayload.put("preview", parseMap(draft.getPreviewJson()));
            // 草稿已提交：之后的推送失败不得回滚 run 为 FAILED/CANCELLED
            state.draftCommitted = true;
            emitQuietly(sink, GenerationEvent.of(GenerationEventType.DRAFT, draftPayload));
            addStage(runId, state, "draft", draftStart);
        } else if (state.targetType == DraftTargetType.NEW_PAGE
                || state.targetType == DraftTargetType.NEW_PROJECT) {
            long draftStart = System.nanoTime();
            draft = createTargetDraft(command, state);
            state.draftId = draft.getId();
            state.previewJson = draft.getPreviewJson();
            Map<String, Object> draftPayload = new LinkedHashMap<>();
            draftPayload.put("draftId", draft.getId());
            draftPayload.put("targetType", state.targetType.name());
            draftPayload.put("baseRevision", draft.getBaseRevision());
            draftPayload.put("preview", parseMap(draft.getPreviewJson()));
            // 草稿已提交：之后的推送失败不得回滚 run 为 FAILED/CANCELLED
            state.draftCommitted = true;
            emitQuietly(sink, GenerationEvent.of(GenerationEventType.DRAFT, draftPayload));
            addStage(runId, state, "draft", draftStart);
        }
        // 20261227-chenweihua STUDIO-AI-13 集成：成功且校验通过后写缓存（异常不影响主流程）
        putGenerationCache(command, state);
    }

    /**
     * 20261227-chenweihua STUDIO-AI-10：多轮元素级编辑流水线（按元素 id 的 Patch）。
     * <ul>
     *   <li>Plan → 会话上下文装配（页面摘要 + 历史轮次，按上下文预算裁剪最旧历史）→ Generate；
     *   <li>模型只产出 {@code {"ops":[...]}}（整页重写显式拒绝），经 {@link StudioPatchParser} 解析与
     *       {@link StudioPatchEngine} 按 id 应用 + Catalog/图结构校验，失败进入修复轮（≤2 轮）；</li>
     *   <li>Diff（mode=patch）→ 创建前再次核验页面 revision 未变 → 落 patch 草稿（preview.mode=patch）；
     *   <li>成功记录会话轮次（历史/选区/最近补丁/最近草稿）；任一失败由 finishFailure 记录会话错误码并保留草稿。</li>
     * </ul>
     */
    private void runPatchPipeline(GenerationRunCommand command, String runId, GenerationCancelToken token,
                                  long startedNanos, RunState state, Consumer<GenerationEvent> sink) {
        // 1) Plan（确定性蓝图 + 补丁模式假设）
        token.throwIfCancelled();
        long stageStart = System.nanoTime();
        Map<String, Object> plan = new LinkedHashMap<>(
                GenerationPlanBuilder.build(command.prompt(), command.intent(), true));
        List<String> assumptions = new ArrayList<>();
        Object rawAssumptions = plan.get("assumptions");
        if (rawAssumptions instanceof List<?> list) {
            for (Object item : list) {
                String text = String.valueOf(item);
                if (!text.contains("按整页替换语义")) {
                    assumptions.add(text);
                }
            }
        }
        assumptions.add("多轮编辑按元素 id 输出最小补丁 ops（add/update/remove/move/props/style/layout），禁止整页重写");
        assumptions.add("仅允许修改选区作用域内节点；baseRevision=" + command.baseRevision());
        plan.put("assumptions", assumptions);
        emit(sink, GenerationEvent.of(GenerationEventType.PLAN, plan));
        addStage(runId, state, "plan", stageStart);

        // 2) 会话上下文装配（页面摘要复用 PageSummaryBuilder，预算复用 ContextBudget）
        // 20261227-chenweihua STUDIO-AI-13 集成：同时装配 Catalog/设计系统/页面摘要/Block 上下文补充（不注入 nodes 顶层约束）
        token.throwIfCancelled();
        long contextStart = System.nanoTime();
        String historyJson = state.session == null ? "[]" : state.session.getHistoryJson();
        state.sessionContext = SessionContextAssembler.assemble(state.snapshot.content(),
                state.selectedNodeIds, state.selectionJson, historyJson);
        String patchSystemPrompt = resolvePatchSystemPrompt(command, state, runId);
        addStage(runId, state, "context", contextStart);

        // 3) Generate（patch 专用系统/用户提示词；用户提示词仍走 SessionContextAssembler 既有路径）
        token.throwIfCancelled();
        checkTimeout(command, startedNanos);
        emit(sink, GenerationEvent.of(GenerationEventType.DELTA, "sectionIndex", 0, "text", "正在生成元素级补丁"));
        String rawOutput = callModel(command, runId, token, startedNanos,
                GenerationPromptBuilder.patchUserPrompt(command, state.sessionContext, command.baseRevision()),
                state, sink, "generate", patchSystemPrompt).content();
        state.rawOutput = rawOutput;

        // 4) 解析 + 按 id 应用 + 校验 + 修复循环（≤ MAX_REPAIR_ROUNDS）
        PatchCompilation compilation = compilePatch(runId, rawOutput, command, state);
        while (true) {
            token.throwIfCancelled();
            checkTimeout(command, startedNanos);
            List<Map<String, Object>> errorsPayload = errorPayloads(compilation.issues());
            state.lastErrors = errorsPayload;
            if (compilation.ok()) {
                state.patchResult = compilation.result();
                state.normalizedNodes = compilation.result().changedNodes();
                emit(sink, GenerationEvent.of(GenerationEventType.SECTION,
                        "sectionIndex", 0, "nodes", new ArrayList<>(state.patchResult.upserts())));
                emit(sink, GenerationEvent.of(GenerationEventType.VALIDATION,
                        "ok", true, "errors", List.of()));
                break;
            }
            emit(sink, GenerationEvent.of(GenerationEventType.VALIDATION,
                    "ok", false, "errors", errorsPayload));
            if (state.repairCount >= MAX_REPAIR_ROUNDS) {
                throw new GenerationException.ValidationFailed(patchFailureCode(compilation.issues()),
                        "补丁校验失败（已修复 " + state.repairCount + " 轮）", compilation.issues());
            }
            state.repairCount++;
            emit(sink, GenerationEvent.of(GenerationEventType.REPAIR,
                    "round", state.repairCount, "errors", errorsPayload));
            token.throwIfCancelled();
            checkTimeout(command, startedNanos);
            emit(sink, GenerationEvent.of(GenerationEventType.DELTA, "sectionIndex", 0,
                    "text", "正在修正补丁校验错误（第 " + state.repairCount + " 轮）"));
            rawOutput = callModel(command, runId, token, startedNanos,
                    GenerationPromptBuilder.patchRepairUserPrompt(command, rawOutput, compilation.issues()),
                    state, sink, "repair", patchSystemPrompt).content();
            state.rawOutput = rawOutput;
            compilation = compilePatch(runId, rawOutput, command, state);
        }

        // 5) Diff（mode=patch：added/updated/removed 为本次按 id 变更的节点 id）
        token.throwIfCancelled();
        checkTimeout(command, startedNanos);
        long diffStart = System.nanoTime();
        StudioPatchEngine.PatchResult patchResult = state.patchResult;
        Map<String, Object> diffSummary = new LinkedHashMap<>();
        diffSummary.put("added", patchResult.added().size());
        diffSummary.put("updated", patchResult.updated().size());
        diffSummary.put("removed", patchResult.removed().size());
        diffSummary.put("nodeCount", patchResult.nodeCount());
        diffSummary.put("existingNodeCount", patchResult.existingNodeCount());
        diffSummary.put("mode", "patch");
        state.diff = new GenerationDiff(patchResult.added(), patchResult.updated(), patchResult.removed(),
                diffSummary);
        emit(sink, GenerationEvent.of(GenerationEventType.DIFF, state.diff.toPayload()));
        addStage(runId, state, "diff", diffStart);

        // 6) Draft：创建前再次核验页面 revision 未变（冲突安全拒绝，不创建草稿）
        token.throwIfCancelled();
        checkTimeout(command, startedNanos);
        long draftStart = System.nanoTime();
        verifyRevisionUnchangedBeforeDraft(command, state);
        String modelKey = state.modelKey != null ? state.modelKey : blankToNull(command.modelKey());
        // 纯 remove 补丁的 changedNodes 为空：不伪造节点，aiResult 置空（风格 A：不因空变更集构造非法结果）
        state.aiResult = state.normalizedNodes == null || state.normalizedNodes.isEmpty() ? null
                : new AiGenerationResult(AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE, state.normalizedNodes,
                        List.of());
        PatchDraftPayload payload = new PatchDraftPayload(
                patchResult.upserts(), patchResult.deletes(), patchResult.changes(), patchResult.appliedOps(),
                patchResult.added().size(), patchResult.updated().size(), patchResult.removed().size(),
                patchResult.nodeCount());
        StudioAiDraft draft;
        try {
            draft = draftService.createPatchDraft(command.tenantId(), command.userId(), command.admin(),
                    command.pageId(), command.baseRevision(), modelKey, command.prompt(), payload);
        } catch (RevisionConflictException e) {
            throw new GenerationException.Failure("REVISION_CONFLICT",
                    GenerationSanitizer.sanitizeMessage(e.getMessage()), false);
        } catch (GenerationException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new GenerationException.Failure("DRAFT_CREATE_FAILED",
                    GenerationSanitizer.sanitizeMessage(e.getMessage()), false);
        }
        if (draft == null || draft.getId() == null) {
            throw new GenerationException.Failure("DRAFT_CREATE_FAILED", "草稿创建失败", false);
        }
        state.draftId = draft.getId();
        state.previewJson = draft.getPreviewJson();
        Map<String, Object> draftPayload = new LinkedHashMap<>();
        draftPayload.put("draftId", draft.getId());
        draftPayload.put("targetType", DraftTargetType.PAGE_PATCH.name());
        draftPayload.put("baseRevision", draft.getBaseRevision());
        draftPayload.put("preview", parseMap(draft.getPreviewJson()));
        // 草稿已提交：之后的推送失败不得回滚 run 为 FAILED/CANCELLED
        state.draftCommitted = true;
        emitQuietly(sink, GenerationEvent.of(GenerationEventType.DRAFT, draftPayload));
        addStage(runId, state, "draft", draftStart);

        // 7) 会话轮次回写（尽力而为：草稿已落库，会话更新失败只记录告警不回滚草稿）
        recordSessionTurn(command, state, draft);
    }

    private PatchCompilation compilePatch(String runId, String rawOutput, GenerationRunCommand command, RunState state) {
        long validateStart = System.nanoTime();
        StudioPatchParser.ParseResult parsed = StudioPatchParser.parse(rawOutput, command.baseRevision());
        PatchCompilation compilation;
        if (!parsed.ok()) {
            compilation = PatchCompilation.failed(parsed.issues());
        } else {
            StudioPatchEngine.PatchResult result = StudioPatchEngine.apply(state.snapshot.content(), parsed.ops(),
                    state.selectionJson, state.selectedNodeIds);
            compilation = result.ok() ? PatchCompilation.success(result) : PatchCompilation.failed(result.issues());
        }
        addStage(runId, state, "validate", validateStart);
        return compilation;
    }

    private static String patchFailureCode(List<GenerationValidationIssue> issues) {
        List<String> priority = List.of(
                "PATCH_REWRITE_REJECTED",
                "PATCH_OUT_OF_SELECTION",
                "PATCH_TARGET_NOT_FOUND",
                "PATCH_OP_UNSUPPORTED",
                "PATCH_ID_CONFLICT",
                "REVISION_CONFLICT");
        if (issues != null) {
            for (String code : priority) {
                if (issues.stream().anyMatch(issue -> code.equals(issue.code()))) {
                    return code;
                }
            }
            if (issues.stream().anyMatch(issue -> "UNSAFE_CONTENT".equals(issue.code()))) {
                return "UNSAFE_OUTPUT";
            }
        }
        return "PATCH_INVALID";
    }

    /** 获取/创建多轮会话并解析本轮选区上下文（请求选区优先，其次会话已记录选区）。 */
    private void loadOrCreateSession(GenerationRunCommand command, RunState state) {
        String requested = blankToNull(command.sessionId());
        if (requested == null) {
            requested = StudioAiSessionApplicationService.newSessionId();
        } else if (!StudioAiSessionApplicationService.isValidSessionId(requested)) {
            throw new GenerationException.Failure("SESSION_INVALID", "会话ID格式非法", false);
        }
        state.sessionId = requested;
        String requestSelection = normalizeSelectionJson(command.selectionContext());
        List<String> selectedIds = extractSelectedNodeIds(requestSelection);
        if (sessionService == null) {
            state.selectionJson = requestSelection;
            state.selectedNodeIds = selectedIds;
            return;
        }
        StudioAiSession session;
        try {
            session = sessionService.getOrCreateForTurn(command.tenantId(), command.userId(), command.admin(),
                    requested, command.pageId(), state.projectId, command.prompt(), requestSelection, selectedIds);
        } catch (RuntimeException e) {
            throw new GenerationException.Failure("SESSION_INVALID",
                    GenerationSanitizer.sanitizeMessage(e.getMessage()), false);
        }
        state.session = session;
        boolean requestHasSelection = !"{}".equals(requestSelection);
        if (requestHasSelection) {
            state.selectionJson = requestSelection;
            state.selectedNodeIds = selectedIds;
        } else {
            String storedSelection = normalizeSelectionJson(session.getSelectionJson());
            state.selectionJson = storedSelection;
            state.selectedNodeIds = new ArrayList<>(
                    StudioAiSessionApplicationService.parseStringList(session.getSelectedNodeIdsJson()));
            if (state.selectedNodeIds.isEmpty()) {
                state.selectedNodeIds = extractSelectedNodeIds(storedSelection);
            }
        }
    }

    private void verifyBaseRevision(GenerationRunCommand command, RunState state) {
        Integer latest = state.snapshot.revision();
        state.latestRevision = latest;
        int current = latest == null ? 0 : latest;
        if (command.baseRevision() == null || command.baseRevision() != current) {
            String message = "页面已被其他会话修改（baseRevision=" + command.baseRevision()
                    + "，latestRevision=" + current + "），请刷新页面获取最新 revision 后重试";
            state.conflictHint = message;
            throw new GenerationException.Failure("REVISION_CONFLICT", message, false);
        }
    }

    /** 创建草稿前再次读取页面，确认 revision 未在生成期间被其他会话修改。 */
    private void verifyRevisionUnchangedBeforeDraft(GenerationRunCommand command, RunState state) {
        StudioGenerationPagePort.PageSnapshot latest;
        try {
            latest = pagePort.loadPage(command.tenantId(), command.userId(), command.admin(), command.pageId())
                    .orElse(null);
        } catch (RuntimeException e) {
            throw new GenerationException.Failure("PAGE_UNAVAILABLE",
                    GenerationSanitizer.sanitizeMessage(e.getMessage()), false);
        }
        if (latest == null) {
            throw new GenerationException.Failure("PAGE_UNAVAILABLE", "目标页面不存在或无权访问", false);
        }
        state.latestRevision = latest.revision();
        int current = latest.revision() == null ? 0 : latest.revision();
        if (command.baseRevision() == null || command.baseRevision() != current) {
            String message = "页面已被其他会话修改（baseRevision=" + command.baseRevision()
                    + "，latestRevision=" + current + "），未创建草稿，请刷新后重试";
            state.conflictHint = message;
            throw new GenerationException.Failure("REVISION_CONFLICT", message, false);
        }
    }

    private void recordSessionTurn(GenerationRunCommand command, RunState state, StudioAiDraft draft) {
        if (sessionService == null || state.session == null || state.patchResult == null) {
            return;
        }
        try {
            Set<String> opTypes = new LinkedHashSet<>();
            for (String applied : state.patchResult.appliedOps()) {
                int idx = applied.indexOf(':');
                opTypes.add(idx > 0 ? applied.substring(0, idx) : applied);
            }
            Map<String, Object> lastPatch = new LinkedHashMap<>();
            lastPatch.put("ops", state.patchResult.appliedOps());
            lastPatch.put("added", state.patchResult.added());
            lastPatch.put("updated", state.patchResult.updated());
            lastPatch.put("removed", state.patchResult.removed());
            lastPatch.put("nodeCount", state.patchResult.nodeCount());
            lastPatch.put("baseRevision", draft.getBaseRevision());
            sessionService.recordTurn(command.tenantId(), command.userId(), command.admin(), state.session,
                    command.prompt(), opTypes, state.patchResult.added(), state.patchResult.updated(),
                    state.patchResult.removed(), draft.getId(), draft.getBaseRevision(),
                    state.selectionJson, state.selectedNodeIds, writeJson(lastPatch));
        } catch (RuntimeException e) {
            log.warn("[StudioAiGen] 记录会话轮次失败 runId={} sessionId={} error={}",
                    state.sessionId, state.sessionId, GenerationSanitizer.sanitizeMessage(e.getMessage()));
        }
    }

    private void recordSessionFailure(GenerationRunCommand command, RunState state, String errorCode) {
        if (sessionService == null || state.session == null || errorCode == null) {
            return;
        }
        try {
            sessionService.recordFailure(command.tenantId(), command.userId(), command.admin(),
                    state.session, errorCode);
        } catch (RuntimeException e) {
            log.warn("[StudioAiGen] 记录会话失败状态失败 sessionId={} error={}",
                    state.sessionId, GenerationSanitizer.sanitizeMessage(e.getMessage()));
        }
    }

    private static String normalizeSelectionJson(String selectionJson) {
        if (selectionJson == null || selectionJson.isBlank() || "{}".equals(selectionJson.trim())) {
            return "{}";
        }
        try {
            JsonNode node = MAPPER.readTree(selectionJson.trim());
            if (node != null && node.isObject()) {
                return selectionJson.trim();
            }
            if (node != null && node.isArray()) {
                List<String> ids = new ArrayList<>();
                for (JsonNode item : node) {
                    if (item != null && item.isTextual() && !item.asText().isBlank()) {
                        ids.add(item.asText().trim());
                    }
                }
                Map<String, Object> wrapped = new LinkedHashMap<>();
                wrapped.put("nodeIds", ids);
                return writeJson(wrapped);
            }
        } catch (Exception ignored) {
            // 非法选区 JSON 归一为空对象
        }
        return "{}";
    }

    private static List<String> extractSelectedNodeIds(String selectionJson) {
        Set<String> ids = new LinkedHashSet<>();
        if (selectionJson == null || selectionJson.isBlank() || "{}".equals(selectionJson.trim())) {
            return List.of();
        }
        try {
            JsonNode root = MAPPER.readTree(selectionJson.trim());
            if (root != null && root.isArray()) {
                collectTextIds(root, ids);
            } else if (root != null && root.isObject()) {
                collectTextIds(root.get("nodeIds"), ids);
                collectTextIds(root.get("selectedNodeIds"), ids);
            }
        } catch (Exception ignored) {
            // 非法选区 JSON 安全忽略
        }
        return new ArrayList<>(ids);
    }

    private static void collectTextIds(JsonNode array, Set<String> ids) {
        if (array == null || !array.isArray()) {
            return;
        }
        for (JsonNode item : array) {
            if (item != null && item.isTextual() && !item.asText().isBlank()) {
                ids.add(item.asText().trim());
            }
        }
    }

    private record PatchCompilation(boolean ok, List<GenerationValidationIssue> issues,
                                    StudioPatchEngine.PatchResult result) {
        static PatchCompilation success(StudioPatchEngine.PatchResult result) {
            return new PatchCompilation(true, List.of(), result);
        }

        static PatchCompilation failed(List<GenerationValidationIssue> issues) {
            return new PatchCompilation(false, issues == null ? List.of() : List.copyOf(issues), null);
        }
    }

    /** 取消运行中的 run（显式 cancel 端点调用）。 */
    public boolean cancel(String runId) {
        return runRegistry.cancel(runId);
    }

    /**
     * 20261227-chenweihua STUDIO-AI-09 WP2：带显式身份的 run 查询/取消（供 Action 网关执行器使用）。
     * 非管理员仅可访问本人发起的 run，越权返回明确业务失败。
     */
    public StudioAiGeneration getRunOwned(String tenantId, Long userId, boolean admin, String runId) {
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        StudioAiGeneration run = getRun(runId);
        if (!admin && !isRunOwner(run, userId)) {
            throw new ServiceException("无权访问该生成记录");
        }
        return run;
    }

    /** 带显式身份的 run 列表查询：非管理员仅返回本人发起的记录。 */
    public List<StudioAiGeneration> listRunsOwned(String tenantId, Long userId, boolean admin,
                                                  Long projectId, Long pageId, String status, int limit) {
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        List<StudioAiGeneration> rows = listRuns(projectId, pageId, status, limit);
        if (admin) {
            return rows;
        }
        List<StudioAiGeneration> owned = new ArrayList<>();
        for (StudioAiGeneration run : rows) {
            if (isRunOwner(run, userId)) {
                owned.add(run);
            }
        }
        return owned;
    }

    /** 带显式身份的取消：先校验 run 存在且归属当前用户，再取消运行中的任务。 */
    public boolean cancelOwned(String tenantId, Long userId, boolean admin, String runId) {
        getRunOwned(tenantId, userId, admin, runId);
        return cancel(runId);
    }

    private static boolean isRunOwner(StudioAiGeneration run, Long userId) {
        String uid = String.valueOf(userId);
        return uid.equals(run.getCreatedBy()) || uid.equals(run.getUserId());
    }

    /**
     * 解析本次生成的目标类型：
     * 显式 targetType 优先；否则有 pageId → PAGE_PATCH；intent=CREATE_PROJECT → NEW_PROJECT；
     * 有 projectId 且非视觉复刻 → NEW_PAGE；其余（如无项目无页面的空生成）不落草稿。
     */
    private DraftTargetType resolveTargetType(GenerationRunCommand command) {
        if (command.targetType() != null) {
            try {
                return DraftTargetType.parse(command.targetType());
            } catch (IllegalArgumentException e) {
                throw new GenerationException.Failure("GENERATION_FAILED",
                        "不支持的生成目标类型: " + command.targetType(), false);
            }
        }
        if (command.pageId() != null) {
            return DraftTargetType.PAGE_PATCH;
        }
        if (command.intent() == GenerationIntent.CREATE_PROJECT) {
            return DraftTargetType.NEW_PROJECT;
        }
        if (command.intent() == GenerationIntent.CLONE_IMAGE || command.intent() == GenerationIntent.CLONE_URL) {
            return null;
        }
        if (command.projectId() != null) {
            return DraftTargetType.NEW_PAGE;
        }
        return null;
    }

    private static void validateTargetCommand(GenerationRunCommand command, DraftTargetType targetType) {
        if (targetType == null) {
            return;
        }
        switch (targetType) {
            case PAGE_PATCH -> {
                if (command.pageId() == null) {
                    throw new GenerationException.Failure("GENERATION_FAILED",
                            "页面补丁生成必须指定 pageId", false);
                }
            }
            case NEW_PAGE -> {
                if (command.pageId() != null) {
                    throw new GenerationException.Failure("GENERATION_FAILED",
                            "新建页面生成不应指定 pageId", false);
                }
                if (command.projectId() == null) {
                    throw new GenerationException.Failure("GENERATION_FAILED",
                            "新建页面生成必须指定 projectId", false);
                }
            }
            case NEW_PROJECT -> {
                if (command.pageId() != null) {
                    throw new GenerationException.Failure("GENERATION_FAILED",
                            "新建项目生成不应指定 pageId", false);
                }
            }
        }
    }

    /** 按 runId 查询 run 记录（租户隔离由持久化层统一处理）。 */
    public StudioAiGeneration getRun(String runId) {
        if (runId == null || runId.isBlank()) {
            throw new ServiceException("runId 不能为空");
        }
        StudioAiGeneration run = repository.selectByRunId(runId.trim());
        if (run == null) {
            throw new ServiceException("生成记录不存在");
        }
        return run;
    }

    /** 按条件查询 run 列表（projectId / pageId / status 可空）。 */
    public List<StudioAiGeneration> listRuns(Long projectId, Long pageId, String status, int limit) {
        String normalizedStatus = status == null || status.isBlank() ? null : status.trim().toUpperCase(Locale.ROOT);
        int safeLimit = Math.max(1, Math.min(limit <= 0 ? 20 : limit, TERMINAL_STATUS_LIMIT));
        return repository.selectListByCondition(projectId, pageId, normalizedStatus, safeLimit);
    }

    private GenerationRunResult finishFailure(GenerationRunCommand command, StudioAiGeneration run, RunState state,
                                              GenerationStatus status, String errorCode, String rawMessage,
                                              boolean retryable, long startedNanos,
                                              Consumer<GenerationEvent> sink) {
        // 草稿已提交（成功路径只差收尾事件）时不因推送失败把 run 标为失败
        if (state.draftCommitted) {
            evaluateRunBudget(command, state, run.getRunId());
            long latencyMs = elapsedMs(startedNanos);
            applyCounters(run, state, latencyMs);
            run.setStatus(GenerationStatus.SUCCEEDED.name()).setErrorCode(null).setDraftId(state.draftId)
                    .setProjectId(state.projectId != null ? state.projectId : command.projectId())
                    .setResultSummaryJson(writeJson(resultSummary(state, true, null)))
                    .setUpdateTime(LocalDateTime.now());
            updateRunSafely(run, command);
            recordCostSafely(command, state, run.getRunId(), GenerationStatus.SUCCEEDED.name(), latencyMs);
            traceStep(run.getRunId(), state, GenerationTraceStep.TERMINAL_STEP, GenerationStatus.SUCCEEDED.name(),
                    latencyMs, latencyMs, state.promptTokens, state.completionTokens, null);
            return new GenerationRunResult(run.getRunId(), GenerationStatus.SUCCEEDED, null, state.draftId,
                    command.pageId(), run.getProjectId(), state.previewJson, state.aiResult, state.diff, run);
        }
        evaluateRunBudget(command, state, run.getRunId());
        long latencyMs = elapsedMs(startedNanos);
        String message = GenerationSanitizer.sanitizeMessage(rawMessage);
        applyCounters(run, state, latencyMs);
        run.setStatus(status.name()).setErrorCode(errorCode)
                .setProjectId(state.projectId != null ? state.projectId : run.getProjectId())
                .setResultSummaryJson(writeJson(resultSummary(state, false, errorCode)))
                .setUpdateTime(LocalDateTime.now());
        updateRunSafely(run, command);
        recordCostSafely(command, state, run.getRunId(), status.name(), latencyMs);
        // 20261227-chenweihua STUDIO-AI-10：失败/取消/冲突只更新会话错误码，保留历史与 lastDraftId
        recordSessionFailure(command, state, errorCode);
        emitQuietly(sink, GenerationEvent.of(GenerationEventType.ERROR,
                "code", errorCode, "message", message, "retryable", retryable));
        emitQuietly(sink, GenerationEvent.of(GenerationEventType.DONE,
                "runId", run.getRunId(), "status", status.name(), "usage", usagePayload(state, latencyMs)));
        auditSafely(new GenerationAuditPort.AuditRecord("generation.finished", run.getRunId(), command.tenantId(),
                String.valueOf(command.userId()), command.intent().name(), status.name(), state.draftId,
                state.repairCount, errorCode, state.promptTokens, state.completionTokens, latencyMs));
        traceStep(run.getRunId(), state, GenerationTraceStep.TERMINAL_STEP, status.name(),
                latencyMs, latencyMs, state.promptTokens, state.completionTokens, errorCode);
        return new GenerationRunResult(run.getRunId(), status, errorCode, null, command.pageId(),
                run.getProjectId(), null, null, state.diff, run);
    }

    private StudioAiGeneration newRunRecord(GenerationRunCommand command, String runId, RunState state) {
        Map<String, Object> requestSummary = new LinkedHashMap<>();
        requestSummary.put("intent", command.intent().name());
        requestSummary.put("projectId", command.projectId());
        requestSummary.put("pageId", command.pageId());
        requestSummary.put("modelKey", command.modelKey());
        requestSummary.put("promptDigest", GenerationSanitizer.sha256Hex(command.prompt()));
        requestSummary.put("promptLength", command.prompt().length());
        requestSummary.put("hasPageContext", command.pageContext() != null && !"{}".equals(command.pageContext().trim()));
        requestSummary.put("hasSelectionContext", command.selectionContext() != null && !"{}".equals(command.selectionContext().trim()));
        requestSummary.put("maxOutputTokens", command.maxOutputTokens());
        requestSummary.put("timeoutMs", command.timeoutMs());
        if (command.baseRevision() != null) {
            requestSummary.put("baseRevision", command.baseRevision());
        }
        if (command.targetType() != null) {
            requestSummary.put("targetType", command.targetType());
        }
        if (command.projectName() != null) {
            requestSummary.put("projectName", command.projectName());
        }
        if (command.templateId() != null) {
            requestSummary.put("templateId", command.templateId());
        }
        if (command.blockId() != null) {
            requestSummary.put("blockId", command.blockId());
        }
        LocalDateTime now = LocalDateTime.now();
        return new StudioAiGeneration()
                .setRunId(runId)
                .setProjectId(command.projectId())
                .setPageId(command.pageId())
                .setSessionId(blankToNull(command.sessionId()))
                .setWorkaiRunId(blankToNull(command.workaiRunId()))
                .setUserId(String.valueOf(command.userId()))
                .setIntent(command.intent().name())
                .setStatus(GenerationStatus.RUNNING.name())
                .setModelKey(blankToNull(command.modelKey()))
                .setReferenceType(blankToNull(command.referenceType()))
                .setReferenceRef(GenerationSanitizer.digestReference(command.referenceRef()))
                .setPromptTokens(0)
                .setCompletionTokens(0)
                .setLatencyMs(0)
                .setRepairCount(0)
                .setRequestSummaryJson(writeJson(requestSummary))
                .setCreatedBy(String.valueOf(command.userId()))
                .setCreateTime(now)
                .setUpdateTime(now)
                .setDelFlag(0);
    }

    private void loadPageSnapshot(GenerationRunCommand command, RunState state) {
        StudioGenerationPagePort.PageSnapshot snapshot;
        try {
            snapshot = pagePort.loadPage(command.tenantId(), command.userId(), command.admin(), command.pageId())
                    .orElse(null);
        } catch (RuntimeException e) {
            throw new GenerationException.Failure("PAGE_UNAVAILABLE",
                    GenerationSanitizer.sanitizeMessage(e.getMessage()), false);
        }
        if (snapshot == null) {
            throw new GenerationException.Failure("PAGE_UNAVAILABLE", "目标页面不存在或无权访问", false);
        }
        state.snapshot = snapshot;
        state.projectId = snapshot.projectId();
    }

    private GenerationValidationOutcome compileAndValidate(String runId, String rawOutput, RunState state, boolean newTarget) {
        long validateStart = System.nanoTime();
        GenerationOutputParser.ParseResult parsed = GenerationOutputParser.parse(rawOutput);
        state.validatedPages = List.of();
        state.parsedEvents = parsed.events();
        GenerationValidationOutcome outcome;
        if (!parsed.ok()) {
            outcome = GenerationValidationOutcome.failed(parsed.issues(), parsed.nodes(), null);
        } else if ((!newTarget && !parsed.multiPage() && parsed.events().isEmpty())
                || (newTarget && parsed.pages().size() == 1 && parsed.events().isEmpty()
                && parsed.pages().get(0).key().equals("main") && rawOutput != null
                && !rawOutput.contains("\"pages\""))) {
            // 既有单页格式（兼容 AI-08）：走原单次校验路径；20261227-chenweihua STUDIO-AI-12 附带数据/事件协议扩展
            GenerationProtocolPayload singlePayload = parsed.pages().size() == 1
                    ? parsed.pages().get(0).payload() : GenerationProtocolPayload.EMPTY;
            GenerationValidationOutcome single = validatorPort.compileAndValidate(parsed.nodes(), singlePayload);
            if (single == null) {
                single = GenerationValidationOutcome.failed(
                        List.of(GenerationValidationIssue.of("$", "VALIDATOR_UNAVAILABLE", "校验器无返回")),
                        parsed.nodes(), null);
            }
            outcome = single;
            if (single.ok()) {
                GenerationOutputParser.ParsedPage page = parsed.pages().size() == 1
                        ? parsed.pages().get(0) : new GenerationOutputParser.ParsedPage("main", "页面 1", "page",
                        parsed.nodes());
                state.validatedPages = List.of(new ValidatedPage(page.key(), page.name(), page.role(),
                        single.normalizedNodes(), pageDataOf(single.compiledDocument())));
            }
        } else {
            // 20261227-chenweihua STUDIO-AI-09：批量模块逐页校验，任一页失败汇总问题进入修复轮
            List<GenerationValidationIssue> issues = new ArrayList<>();
            List<ValidatedPage> validatedPages = new ArrayList<>();
            List<org.flowengine.studio.domain.ai.AiGeneratedNode> allNormalized = new ArrayList<>();
            JsonNode firstDocument = null;
            List<GenerationOutputParser.ParsedPage> pages = parsed.pages();
            for (int p = 0; p < pages.size(); p++) {
                GenerationOutputParser.ParsedPage page = pages.get(p);
                GenerationValidationOutcome pageOutcome =
                        validatorPort.compileAndValidate(page.nodes(), page.payload());
                if (pageOutcome == null) {
                    pageOutcome = GenerationValidationOutcome.failed(
                            List.of(GenerationValidationIssue.of("$", "VALIDATOR_UNAVAILABLE", "校验器无返回")),
                            page.nodes(), null);
                }
                if (!pageOutcome.ok()) {
                    String prefix = "pages[" + p + "]";
                    List<GenerationValidationIssue> pageIssues = pageOutcome.issues().isEmpty()
                            ? List.of(GenerationValidationIssue.of(prefix, "VALIDATION_FAILED", "页面校验失败"))
                            : pageOutcome.issues();
                    for (GenerationValidationIssue issue : pageIssues) {
                        issues.add(prefixIssue(prefix, issue));
                    }
                } else {
                    if (firstDocument == null) {
                        firstDocument = pageOutcome.compiledDocument();
                    }
                    validatedPages.add(new ValidatedPage(page.key(), page.name(), page.role(),
                            pageOutcome.normalizedNodes(), pageDataOf(pageOutcome.compiledDocument())));
                    allNormalized.addAll(pageOutcome.normalizedNodes());
                }
            }
            if (!issues.isEmpty()) {
                outcome = GenerationValidationOutcome.failed(issues, allNormalized, null);
            } else {
                outcome = GenerationValidationOutcome.success(allNormalized, firstDocument);
                state.validatedPages = validatedPages;
            }
        }
        addStage(runId, state, "validate", validateStart);
        return outcome;
    }

    private static GenerationValidationIssue prefixIssue(String prefix, GenerationValidationIssue issue) {
        String path = issue.path() == null || issue.path().isBlank() || "$".equals(issue.path())
                ? prefix : prefix + "." + issue.path();
        return new GenerationValidationIssue(path, issue.code(), issue.message(), issue.hint());
    }

    private ModelReply callModel(GenerationRunCommand command, String runId, GenerationCancelToken token,
                                 long startedNanos, String userPrompt, RunState state,
                                 Consumer<GenerationEvent> sink, String stageName) {
        return callModel(command, runId, token, startedNanos, userPrompt, state, sink, stageName,
                GenerationPromptBuilder.systemPrompt());
    }

    private ModelReply callModel(GenerationRunCommand command, String runId, GenerationCancelToken token,
                                 long startedNanos, String userPrompt, RunState state,
                                 Consumer<GenerationEvent> sink, String stageName, String systemPrompt) {
        token.throwIfCancelled();
        checkTimeout(command, startedNanos);
        long modelStart = System.nanoTime();
        StudioGenerationModelPort.GenerateResult result;
        // 20261228-AI16：流式增量先合并再下发（见 GenerationDeltaCoalescer，收敛 SSE 帧数并形成有界背压）；
        // 模型调用异常时不补发缓冲（失败帧由终态 error 收敛），成功收尾时统一 flush。
        GenerationDeltaCoalescer coalescer = new GenerationDeltaCoalescer(fragment -> {
            if (fragment != null && !fragment.isBlank()) {
                emit(sink, GenerationEvent.of(GenerationEventType.DELTA, "sectionIndex", 0,
                        "text", GenerationSanitizer.clip(fragment, MAX_DELTA_CHARS)));
            }
        });
        try {
            result = modelPort.generate(new StudioGenerationModelPort.GenerateRequest(
                    runId,
                    command.tenantId(),
                    command.intent().name(),
                    blankToNull(command.modelKey()),
                    systemPrompt,
                    userPrompt,
                    command.maxOutputTokens(),
                    TEMPERATURE,
                    coalescer::accept,
                    token));
        } catch (GenerationException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new GenerationException.Upstream("MODEL_UPSTREAM_ERROR",
                    GenerationSanitizer.sanitizeMessage(e.getMessage()), true);
        }
        token.throwIfCancelled();
        checkTimeout(command, startedNanos);
        if (result == null) {
            throw new GenerationException.Upstream("MODEL_EMPTY_OUTPUT", "模型未返回结果", true);
        }
        // 成功收到模型结果：补发流式尾部缓冲（保留原有 delta 文本完整性与顺序）
        coalescer.flush();
        int promptDelta = Math.max(0, result.promptTokens());
        int completionDelta = Math.max(0, result.completionTokens());
        state.promptTokens += promptDelta;
        state.completionTokens += completionDelta;
        if (result.modelKey() != null && !result.modelKey().isBlank()) {
            state.modelKey = result.modelKey();
        }
        if (state.workaiRunId == null && result.upstreamRunId() != null && !result.upstreamRunId().isBlank()) {
            state.workaiRunId = result.upstreamRunId();
        }
        addStage(runId, state, stageName, modelStart, promptDelta, completionDelta, null);
        return new ModelReply(result.content(), result.finishReason());
    }

    private StudioAiDraft createDraft(GenerationRunCommand command, RunState state, AiGenerationResult aiResult) {
        AiGenerationRequest request = new AiGenerationRequest(
                AiTaskType.UI_GENERATION,
                AiUiGenerationMode.PAGE,
                command.prompt(),
                command.pageContext(),
                command.selectionContext(),
                command.maxOutputTokens());
        String modelKey = state.modelKey != null ? state.modelKey : blankToNull(command.modelKey());
        GeneratedPageData pageData = state.validatedPages.isEmpty()
                ? GeneratedPageData.EMPTY : state.validatedPages.get(0).data();
        StudioAiDraft draft;
        try {
            if (pageData != null && !pageData.isEmpty()) {
                // 20261227-chenweihua STUDIO-AI-12：携带 dataSources/variables/events/节点扩展落草稿
                draft = draftService.createDraftWithProtocol(command.tenantId(), command.userId(), command.admin(),
                        command.pageId(), modelKey, request, aiResult, pageData);
            } else {
                draft = draftService.createDraft(command.tenantId(), command.userId(), command.admin(),
                        command.pageId(), modelKey, request, aiResult);
            }
        } catch (RuntimeException e) {
            throw new GenerationException.Failure("DRAFT_CREATE_FAILED",
                    GenerationSanitizer.sanitizeMessage(e.getMessage()), false);
        }
        if (draft == null || draft.getId() == null) {
            throw new GenerationException.Failure("DRAFT_CREATE_FAILED", "草稿创建失败", false);
        }
        return draft;
    }

    /** 20261227-chenweihua STUDIO-AI-09：把批量模块校验结果（多页 + 跳转事件）落为新建目标草稿。 */
    private StudioAiDraft createTargetDraft(GenerationRunCommand command, RunState state) {
        List<DraftPagePlan> pages = new ArrayList<>();
        for (ValidatedPage page : state.validatedPages) {
            pages.add(new DraftPagePlan(page.key(), page.name(), page.role(), page.nodes()));
        }
        List<DraftNavigationEvent> events = new ArrayList<>();
        for (GenerationOutputParser.ParsedEvent event : state.parsedEvents) {
            events.add(new DraftNavigationEvent(event.from(), event.nodeId(), event.trigger(), event.to()));
        }
        String modelKey = state.modelKey != null ? state.modelKey : blankToNull(command.modelKey());
        Map<String, GeneratedPageData> pageDataByKey = new LinkedHashMap<>();
        for (ValidatedPage page : state.validatedPages) {
            if (page.data() != null && !page.data().isEmpty()) {
                pageDataByKey.put(page.key(), page.data());
            }
        }
        StudioAiDraft draft;
        try {
            if (!pageDataByKey.isEmpty()) {
                // 20261227-chenweihua STUDIO-AI-12：携带每页数据/事件扩展落新建目标草稿
                draft = draftService.createTargetDraftWithProtocol(command.tenantId(), command.userId(),
                        command.admin(), state.targetType.name(), command.projectId(), command.projectName(),
                        command.projectType(), null, modelKey, command.prompt(), pages, events,
                        command.templateId(), command.blockId(), pageDataByKey);
            } else {
                draft = draftService.createTargetDraft(command.tenantId(), command.userId(), command.admin(),
                        state.targetType.name(), command.projectId(), command.projectName(), command.projectType(),
                        null, modelKey, command.prompt(), pages, events, command.templateId(), command.blockId());
            }
        } catch (RuntimeException e) {
            throw new GenerationException.Failure("DRAFT_CREATE_FAILED",
                    GenerationSanitizer.sanitizeMessage(e.getMessage()), false);
        }
        if (draft == null || draft.getId() == null) {
            throw new GenerationException.Failure("DRAFT_CREATE_FAILED", "草稿创建失败", false);
        }
        return draft;
    }

    private void applyCounters(StudioAiGeneration run, RunState state, long latencyMs) {
        run.setModelKey(state.modelKey != null ? state.modelKey : run.getModelKey())
                .setPromptTokens(state.promptTokens)
                .setCompletionTokens(state.completionTokens)
                .setLatencyMs((int) Math.min(Integer.MAX_VALUE, Math.max(0L, latencyMs)))
                .setRepairCount(state.repairCount)
                .setWorkaiRunId(state.workaiRunId != null ? state.workaiRunId : run.getWorkaiRunId());
    }

    private Map<String, Object> resultSummary(RunState state, boolean success, String errorCode) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("stages", new ArrayList<>(state.stages));
        Map<String, Object> validation = new LinkedHashMap<>();
        validation.put("ok", success);
        validation.put("repairs", state.repairCount);
        validation.put("errorCount", state.lastErrors == null ? 0 : state.lastErrors.size());
        validation.put("errors", success ? List.of() : (state.lastErrors == null ? List.of() : state.lastErrors));
        summary.put("validation", validation);
        if (state.diff != null) {
            summary.put("diff", state.diff.summary());
        }
        if (state.draftId != null) {
            summary.put("draftId", state.draftId);
        }
        if (state.targetType != null) {
            summary.put("targetType", state.targetType.name());
        }
        if (!state.validatedPages.isEmpty()) {
            summary.put("pageCount", state.validatedPages.size());
        }
        if (!success && errorCode != null) {
            summary.put("errorCode", errorCode);
        }
        // 20261227-chenweihua STUDIO-AI-10：多轮编辑摘要（会话/上下文预算/补丁统计/冲突提示）
        if (state.patchMode) {
            summary.put("mode", "patch");
            if (state.sessionId != null) {
                summary.put("sessionId", state.sessionId);
            }
            if (state.baseRevision != null) {
                summary.put("baseRevision", state.baseRevision);
            }
            if (state.latestRevision != null) {
                summary.put("latestRevision", state.latestRevision);
            }
            if (state.patchResult != null) {
                Map<String, Object> patch = new LinkedHashMap<>();
                patch.put("added", state.patchResult.added().size());
                patch.put("updated", state.patchResult.updated().size());
                patch.put("removed", state.patchResult.removed().size());
                patch.put("nodeCount", state.patchResult.nodeCount());
                patch.put("existingNodeCount", state.patchResult.existingNodeCount());
                patch.put("appliedOps", state.patchResult.appliedOps().size());
                summary.put("patch", patch);
            }
            if (state.sessionContext != null) {
                Map<String, Object> context = new LinkedHashMap<>();
                context.put("chars", state.sessionContext.chars());
                context.put("estimatedTokens", state.sessionContext.estimatedTokens());
                context.put("includedTurns", state.sessionContext.includedTurns());
                context.put("droppedTurns", state.sessionContext.droppedTurns());
                context.put("trims", state.sessionContext.trims());
                summary.put("context", context);
            }
        }
        if ("REVISION_CONFLICT".equals(errorCode)) {
            summary.put("baseRevision", state.baseRevision);
            summary.put("latestRevision", state.latestRevision);
            summary.put("hint", state.conflictHint != null ? state.conflictHint
                    : "页面已被其他会话修改，请刷新页面获取最新 revision 后重试");
        }
        // 20261227-chenweihua STUDIO-AI-13 集成：成本预算/缓存/提示词版本与上下文观测元数据
        // （只记录长度/版本/哈希前缀/裁剪原因，不落完整 prompt 或密钥）
        if (state.budgetDecision != null) {
            summary.put("budget", budgetPayload(state.budgetDecision));
        }
        if (state.cacheConsidered) {
            summary.put("cacheHit", state.cacheHit);
        }
        summary.put("prompt", promptSummaryPayload(state));
        return summary;
    }

    // 20261227-chenweihua STUDIO-AI-13 集成：以下为上下文装配/提示词版本/成本预算/生成缓存接线辅助方法。

    /** 20261227-chenweihua STUDIO-AI-13 集成：日累计预算预检，degrade=true 时不调用模型并失败；异常安全降级为不阻断。 */
    private void precheckDailyBudget(GenerationRunCommand command, String runId, RunState state) {
        if (costTracker == null || costBudgetGuard == null) {
            return;
        }
        try {
            GenerationCostTracker.CostReport daily = summarizeDailyEvents(command.tenantId());
            state.dailyReport = daily;
            CostBudgetGuard.BudgetDecision decision = costBudgetGuard.evaluateDaily(daily);
            if (decision != null && decision.degrade()) {
                state.budgetDecision = decision;
                String reason = decision.reasons().isEmpty() ? "日累计预算超限" : String.join("; ", decision.reasons());
                log.warn("[StudioAiGen] 成本预算预检拦截 runId={} level={} reasons={}",
                        runId, decision.level(), decision.reasons());
                throw new GenerationException.Failure("COST_BUDGET_EXCEEDED",
                        "日累计成本预算超限，已阻止本次模型调用（" + reason + "）", false);
            }
        } catch (GenerationException e) {
            throw e;
        } catch (RuntimeException e) {
            log.warn("[StudioAiGen] 成本预算预检异常已安全降级（不阻断） runId={} error={}", runId,
                    GenerationSanitizer.sanitizeMessage(e.getMessage()));
        }
    }

    /** 20261227-chenweihua STUDIO-AI-13 集成：进程内成本事件日累计（租户隔离、按系统时区当日窗口；避免热路径整租户查询）。 */
    private GenerationCostTracker.CostReport summarizeDailyEvents(String tenantId) {
        Instant now = Instant.now();
        Instant dayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant();
        return costTracker.summarizeEvents(tenantId, dayStart, now);
    }

    /** 20261227-chenweihua STUDIO-AI-13 集成：模型调用完成后评估日累计 + 单 run 预算；WARN/DEGRADED 写入 summary 并打 warn（不翻转状态）。 */
    private void evaluateRunBudget(GenerationRunCommand command, RunState state, String runId) {
        if (state.budgetDecision != null && state.budgetDecision.degrade()) {
            return;
        }
        if (costTracker == null || costBudgetGuard == null) {
            return;
        }
        try {
            GenerationCostTracker.CostReport daily = state.dailyReport != null
                    ? state.dailyReport : summarizeDailyEvents(command.tenantId());
            String modelKey = resolveModelKey(command, state);
            double runCostUsd = costTracker.estimateCostUsd(modelKey, state.promptTokens, state.completionTokens);
            CostBudgetGuard.BudgetDecision decision = costBudgetGuard.evaluateCombined(
                    daily, state.promptTokens, state.completionTokens, runCostUsd);
            if (decision != null && (decision.degrade() || decision.alert())) {
                state.budgetDecision = decision;
                log.warn("[StudioAiGen] 成本预算告警 runId={} level={} degrade={} totalTokens={} estimatedCostUsd={} reasons={}",
                        runId, decision.level(), decision.degrade(), decision.totalTokens(),
                        decision.estimatedCostUsd(), decision.reasons());
            }
        } catch (RuntimeException e) {
            log.warn("[StudioAiGen] 成本预算评估异常已忽略 runId={} error={}", runId,
                    GenerationSanitizer.sanitizeMessage(e.getMessage()));
        }
    }

    /** 20261227-chenweihua STUDIO-AI-13 集成：run 结束成本事件上报（成功/失败均尽力而为；modelKey 缺失跳过并日志）。 */
    private void recordCostSafely(GenerationRunCommand command, RunState state, String runId,
                                  String status, long latencyMs) {
        if (costTracker == null) {
            return;
        }
        String modelKey = resolveModelKey(command, state);
        if (modelKey == null) {
            log.info("[StudioAiGen] 缺少模型 key，跳过成本事件记录 runId={} status={}", runId, status);
            return;
        }
        try {
            Long projectId = state.projectId != null ? state.projectId : command.projectId();
            int latency = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, latencyMs));
            costTracker.record(command.tenantId(), projectId, runId, modelKey, status,
                    state.promptTokens, state.completionTokens, latency);
        } catch (RuntimeException e) {
            log.warn("[StudioAiGen] 成本事件记录失败已忽略 runId={} error={}", runId,
                    GenerationSanitizer.sanitizeMessage(e.getMessage()));
        }
    }

    private static String resolveModelKey(GenerationRunCommand command, RunState state) {
        if (state.modelKey != null && !state.modelKey.isBlank()) {
            return state.modelKey.trim();
        }
        return blankToNull(command.modelKey());
    }

    /**
     * 20261227-chenweihua STUDIO-AI-13 集成：整页生成 system 提示词解析。
     * 上下文装配（Catalog 索引/命中详情/设计系统/页面摘要/Block）→ 版本化 system 模板渲染
     * （registry 缺失/渲染失败回退静态 {@link GenerationPromptBuilder#systemPrompt()}）→ 叠加 JSON 输出约束（仅整页）。
     */
    private String resolveFullPageSystemPrompt(GenerationRunCommand command, RunState state, String runId) {
        String systemPrompt = null;
        boolean versionedUsed = false;
        try {
            if (contextAssembler != null) {
                state.contextResult = contextAssembler.assemble(buildContextRequest(command, state));
            }
        } catch (RuntimeException e) {
            state.contextResult = null;
            log.warn("[StudioAiGen] 上下文装配失败，回退静态提示词 runId={} error={}", runId,
                    GenerationSanitizer.sanitizeMessage(e.getMessage()));
        }
        if (state.contextResult != null && promptVersionRegistry != null) {
            try {
                boolean injectorAvailable = jsonOutputConstraintAssembler != null;
                Map<String, String> vars = new LinkedHashMap<>();
                vars.put("catalogIndex", state.contextResult.catalogIndex());
                vars.put("catalogDetail", state.contextResult.catalogDetail());
                vars.put("designSystem", state.contextResult.designSystem());
                vars.put("pageSummary", state.contextResult.pageSummary());
                vars.put("blockSummary", state.contextResult.blockSummary());
                vars.put("maxNodes", String.valueOf(GenerationOutputParser.MAX_NODES));
                // 约束模板由下方 JsonOutputConstraintAssembler.inject 统一追加，避免重复拼接；未装配注入器时直接渲染占位符
                vars.put("jsonConstraint", injectorAvailable ? "" : renderJsonConstraintText());
                String rendered = promptVersionRegistry.render(SYSTEM_PROMPT_ID, vars);
                if (isNewTarget(state)) {
                    rendered = rendered + "\n" + GenerationPromptBuilder.newTargetFormatNote();
                }
                systemPrompt = rendered;
                versionedUsed = true;
            } catch (RuntimeException e) {
                log.warn("[StudioAiGen] 版本化 system 提示词渲染失败，回退静态提示词 runId={} error={}", runId,
                        GenerationSanitizer.sanitizeMessage(e.getMessage()));
            }
        }
        if (systemPrompt == null) {
            systemPrompt = GenerationPromptBuilder.systemPrompt();
            state.promptFallbackStatic = true;
            state.systemPromptSource = state.contextResult != null ? "static-fallback" : "static";
        } else {
            state.promptFallbackStatic = false;
            state.systemPromptSource = "versioned+context";
        }
        state.versionedSystemTemplateUsed = versionedUsed;
        if (jsonOutputConstraintAssembler != null) {
            try {
                JsonOutputConstraintAssembler.ConstraintInjection injection =
                        jsonOutputConstraintAssembler.inject(systemPrompt, GenerationOutputParser.MAX_NODES);
                systemPrompt = injection.prompt();
                state.jsonConstraintInjected = true;
                state.constraintTemplateId = injection.templateId();
                state.constraintVersion = injection.version();
                state.constraintShaPrefix = injection.shaPrefix();
            } catch (RuntimeException e) {
                log.warn("[StudioAiGen] JSON 输出约束注入失败，保留基础 system 提示词 runId={} error={}", runId,
                        GenerationSanitizer.sanitizeMessage(e.getMessage()));
            }
        }
        state.systemPromptChars = systemPrompt.length();
        return systemPrompt;
    }

    /**
     * 20261227-chenweihua STUDIO-AI-13 集成：Patch 模式 system 提示词解析。
     * 补丁规则头/规则尾完整保留（ops 白名单/禁止整页重写/选区规则），装配段作为上下文补充
     * （Catalog/设计系统/页面摘要/Block，总长 ≤ totalBudgetChars），不注入「顶层唯一字段 nodes」JSON 约束模板；
     * 未装配依赖时回退既有 patchSystemPrompt()。
     */
    private String resolvePatchSystemPrompt(GenerationRunCommand command, RunState state, String runId) {
        String systemPrompt = null;
        try {
            if (contextAssembler != null) {
                ContextAssemblyResult result = contextAssembler.assemble(buildContextRequest(command, state));
                state.contextResult = result;
                String fragment = result.promptFragment();
                int budget = result.totalBudgetChars();
                if (fragment != null && fragment.length() > budget) {
                    fragment = fragment.substring(0, Math.max(0, budget));
                }
                systemPrompt = GenerationPromptBuilder.patchSystemRulesHeader()
                        + "\n上下文装配（Catalog 索引/命中详情/设计系统/页面摘要/Block，已按预算裁剪）：\n"
                        + (fragment == null ? "" : fragment) + "\n\n"
                        + GenerationPromptBuilder.patchSystemRulesFooter();
            }
        } catch (RuntimeException e) {
            state.contextResult = null;
            log.warn("[StudioAiGen] 补丁上下文装配失败，回退既有补丁提示词 runId={} error={}", runId,
                    GenerationSanitizer.sanitizeMessage(e.getMessage()));
        }
        if (systemPrompt == null) {
            systemPrompt = GenerationPromptBuilder.patchSystemPrompt();
            state.promptFallbackStatic = true;
            state.systemPromptSource = "patch-static";
        } else {
            state.promptFallbackStatic = false;
            state.systemPromptSource = "patch-rules+context";
        }
        // Patch 模式绝不注入整页 nodes 顶层 JSON 约束模板
        state.versionedSystemTemplateUsed = false;
        state.jsonConstraintInjected = false;
        state.systemPromptChars = systemPrompt.length();
        return systemPrompt;
    }

    private static ContextAssemblyRequest buildContextRequest(GenerationRunCommand command, RunState state) {
        String selectionJson = state.patchMode ? state.selectionJson : command.selectionContext();
        List<String> selectedIds = resolveSelectedNodeIdsForContext(command, state);
        String query = command.prompt() == null ? "" : command.prompt();
        if (!selectedIds.isEmpty()) {
            query = query + " " + String.join(" ", selectedIds);
        }
        return new ContextAssemblyRequest(
                query,
                List.of(),
                "",
                resolvePageContentForContext(command, state),
                selectedIds,
                selectionJson);
    }

    private static List<String> resolveSelectedNodeIdsForContext(GenerationRunCommand command, RunState state) {
        if (state.selectedNodeIds != null && !state.selectedNodeIds.isEmpty()) {
            return new ArrayList<>(state.selectedNodeIds);
        }
        if (command.selectionContext() == null || command.selectionContext().isBlank()) {
            return List.of();
        }
        return extractSelectedNodeIds(normalizeSelectionJson(command.selectionContext()));
    }

    /** 20261227-chenweihua STUDIO-AI-13 集成：上下文页面内容取可用者（当前快照 content 优先，其次 pageContext）。 */
    private static String resolvePageContentForContext(GenerationRunCommand command, RunState state) {
        if (state.snapshot != null && state.snapshot.content() != null && !state.snapshot.content().isBlank()) {
            return state.snapshot.content();
        }
        String pageContext = command.pageContext();
        if (pageContext != null && !pageContext.isBlank() && !"{}".equals(pageContext.trim())) {
            return pageContext;
        }
        return "";
    }

    private String renderJsonConstraintText() {
        if (promptVersionRegistry == null) {
            return "";
        }
        try {
            String templateId = JsonOutputConstraintAssembler.JSON_CONSTRAINT_PROMPT_ID;
            if (promptVersionRegistry.find(templateId).isEmpty()) {
                return "";
            }
            return promptVersionRegistry.render(templateId,
                    Map.of("maxNodes", String.valueOf(GenerationOutputParser.MAX_NODES)));
        } catch (RuntimeException e) {
            return "";
        }
    }

    private static boolean isNewTarget(RunState state) {
        return state.targetType == DraftTargetType.NEW_PAGE || state.targetType == DraftTargetType.NEW_PROJECT;
    }

    /** 20261227-chenweihua STUDIO-AI-13 集成：生成缓存查询（仅整页且缓存显式开启；命中返回原始输出，异常忽略）。 */
    private String lookupCachedOutput(GenerationRunCommand command, RunState state) {
        CacheLookup lookup = prepareCacheLookup(command, state);
        if (lookup == null) {
            return null;
        }
        state.cacheConsidered = true;
        state.cacheLookup = lookup;
        try {
            Optional<GenerationCache.CachedGeneration> cached = generationCache.get(
                    command.tenantId(), lookup.projectId(), lookup.pageSummary(), command.prompt(),
                    lookup.promptVersionTag());
            if (cached.isPresent() && cached.get().payload() != null) {
                state.cacheHit = true;
                return cached.get().payload();
            }
        } catch (RuntimeException e) {
            log.warn("[StudioAiGen] 生成缓存读取失败已忽略 error={}",
                    GenerationSanitizer.sanitizeMessage(e.getMessage()));
        }
        return null;
    }

    private CacheLookup prepareCacheLookup(GenerationRunCommand command, RunState state) {
        if (state.patchMode || generationCache == null) {
            return null;
        }
        try {
            if (!generationCache.enabled()) {
                return null;
            }
            String pageContent = resolvePageContentForContext(command, state);
            String pageSummary = state.contextResult != null ? state.contextResult.pageSummary() : "";
            String selectionJson = normalizeSelectionJson(state.patchMode ? state.selectionJson
                    : command.selectionContext());
            String digest = GenerationSanitizer.sha256Hex("page:" + pageContent + "|selection:" + selectionJson);
            String cachePageSummary = pageSummary + "|digest:" + digest;
            String promptVersionTag = promptVersionRegistry != null ? promptVersionRegistry.revisionTag() : "static";
            Long projectId = state.projectId != null ? state.projectId : command.projectId();
            return new CacheLookup(projectId, cachePageSummary, promptVersionTag);
        } catch (RuntimeException e) {
            log.warn("[StudioAiGen] 生成缓存键计算失败已跳过缓存 error={}",
                    GenerationSanitizer.sanitizeMessage(e.getMessage()));
            return null;
        }
    }

    private void putGenerationCache(GenerationRunCommand command, RunState state) {
        if (!state.cacheConsidered || state.cacheLookup == null || generationCache == null
                || state.rawOutput == null || state.rawOutput.isBlank()) {
            return;
        }
        try {
            generationCache.put(command.tenantId(), state.cacheLookup.projectId(), state.cacheLookup.pageSummary(),
                    command.prompt(), state.cacheLookup.promptVersionTag(), state.rawOutput);
        } catch (RuntimeException e) {
            log.warn("[StudioAiGen] 生成缓存写入失败已忽略 error={}",
                    GenerationSanitizer.sanitizeMessage(e.getMessage()));
        }
    }

    private static Map<String, Object> budgetPayload(CostBudgetGuard.BudgetDecision decision) {
        Map<String, Object> budget = new LinkedHashMap<>();
        budget.put("level", decision.level());
        budget.put("alert", decision.alert());
        budget.put("degrade", decision.degrade());
        budget.put("reasons", new ArrayList<>(decision.reasons()));
        budget.put("totalTokens", decision.totalTokens());
        budget.put("estimatedCostUsd", decision.estimatedCostUsd());
        budget.put("tokenBudget", decision.tokenBudget());
        budget.put("costBudgetUsd", decision.costBudgetUsd());
        return budget;
    }

    private Map<String, Object> promptSummaryPayload(RunState state) {
        Map<String, Object> prompt = new LinkedHashMap<>();
        if (promptVersionRegistry != null) {
            try {
                prompt.put("revisionTag", promptVersionRegistry.revisionTag());
                Map<String, Object> templates = new LinkedHashMap<>();
                putTemplateDescriptor(templates, "system", SYSTEM_PROMPT_ID);
                putTemplateDescriptor(templates, "user", USER_PROMPT_ID);
                putTemplateDescriptor(templates, "repair", REPAIR_PROMPT_ID);
                putTemplateDescriptor(templates, "jsonConstraint",
                        JsonOutputConstraintAssembler.JSON_CONSTRAINT_PROMPT_ID);
                if (!templates.isEmpty()) {
                    prompt.put("templates", templates);
                }
            } catch (RuntimeException e) {
                log.debug("[StudioAiGen] 读取提示词版本元数据失败已忽略 error={}",
                        GenerationSanitizer.sanitizeMessage(e.getMessage()));
            }
        }
        prompt.put("fallbackStatic", state.promptFallbackStatic);
        if (state.systemPromptSource != null) {
            prompt.put("systemPromptSource", state.systemPromptSource);
        }
        prompt.put("systemPromptChars", state.systemPromptChars);
        prompt.put("jsonConstraintInjected", state.jsonConstraintInjected);
        if (state.versionedSystemTemplateUsed) {
            prompt.put("systemTemplateUsed", true);
        }
        if (state.constraintTemplateId != null) {
            Map<String, Object> applied = new LinkedHashMap<>();
            applied.put("id", state.constraintTemplateId);
            applied.put("version", state.constraintVersion);
            applied.put("shortSha", state.constraintShaPrefix);
            prompt.put("appliedJsonConstraint", applied);
        }
        if (state.contextResult != null) {
            prompt.put("context", contextSummaryPayload(state.contextResult));
        }
        return prompt;
    }

    private void putTemplateDescriptor(Map<String, Object> templates, String key, String templateId) {
        promptVersionRegistry.find(templateId).ifPresent(pv -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", pv.id());
            item.put("version", pv.version());
            item.put("shortSha", pv.shortSha());
            templates.put(key, item);
        });
    }

    private static Map<String, Object> contextSummaryPayload(ContextAssemblyResult result) {
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("totalChars", result.totalChars());
        context.put("estimatedTokens", result.estimatedTokens());
        context.put("totalBudgetChars", result.totalBudgetChars());
        context.put("withinBudget", result.withinBudget());
        List<Map<String, Object>> trims = new ArrayList<>();
        for (ContextAssemblyResult.TrimRecord trim : result.trims()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("section", trim.section().name());
            item.put("rawChars", trim.rawChars());
            item.put("includedChars", trim.includedChars());
            item.put("reason", trim.reason());
            trims.add(item);
        }
        context.put("trims", trims);
        context.put("trimCount", trims.size());
        return context;
    }

    private Map<String, Object> usagePayload(RunState state, long latencyMs) {
        Map<String, Object> usage = new LinkedHashMap<>();
        usage.put("promptTokens", state.promptTokens);
        usage.put("completionTokens", state.completionTokens);
        usage.put("latencyMs", (int) Math.min(Integer.MAX_VALUE, Math.max(0L, latencyMs)));
        return usage;
    }

    private void checkTimeout(GenerationRunCommand command, long startedNanos) {
        if (elapsedMs(startedNanos) > command.timeoutMs()) {
            throw new GenerationException.Timeout("生成超时（超过 " + command.timeoutMs() + " ms）");
        }
    }

    private static long elapsedMs(long startedNanos) {
        return (System.nanoTime() - startedNanos) / 1_000_000L;
    }

    private void addStage(String runId, RunState state, String stage, long startNanos) {
        addStage(runId, state, stage, startNanos, 0, 0, null);
    }

    /**
     * 记录阶段耗时（既有 resultSummary.stages 结构不变）并追加一条逐步 trace：
     * step=阶段名、status=OK、offsetMs=距 run 开始偏移、durationMs=阶段耗时、本阶段 token 增量、errorCode。
     * 20261228-chenweihua STUDIO-AI-17
     */
    private void addStage(String runId, RunState state, String stage, long startNanos,
                          int promptTokens, int completionTokens, String errorCode) {
        long durationMs = Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("stage", stage);
        item.put("durationMs", durationMs);
        state.stages.add(item);
        traceStep(runId, state, stage, "OK", elapsedMs(state.startedNanos), durationMs,
                promptTokens, completionTokens, errorCode);
    }

    /**
     * 追加一条脱敏逐步 trace（只含结构、耗时、token 与错误码；无 prompt/模型输出/密钥）。
     * traceId 优先取链路 MDC，缺失时回退 runId；未装配 tracePort 时为空操作。
     * 20261228-chenweihua STUDIO-AI-17
     */
    private void traceStep(String runId, RunState state, String step, String status, long offsetMs,
                           long durationMs, int promptTokens, int completionTokens, String errorCode) {
        if (tracePort == null) {
            return;
        }
        try {
            tracePort.record(new GenerationTraceStep(GenerationTracePort.resolveTraceId(runId), runId,
                    state.nextTraceSeq(), step, status, offsetMs, durationMs, promptTokens, completionTokens,
                    errorCode));
        } catch (RuntimeException e) {
            log.warn("[StudioAiGen] trace 记录失败 runId={} step={} error={}", runId, step,
                    GenerationSanitizer.sanitizeMessage(e.getMessage()));
        }
    }

    private static List<Map<String, Object>> errorPayloads(List<GenerationValidationIssue> issues) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (issues == null) {
            return out;
        }
        for (GenerationValidationIssue issue : issues) {
            if (out.size() >= MAX_SUMMARY_ERRORS) {
                break;
            }
            out.add(issue.toPayload());
        }
        return out;
    }

    private static void emit(Consumer<GenerationEvent> sink, GenerationEvent event) {
        try {
            sink.accept(event);
        } catch (GenerationException.Cancelled cancelled) {
            throw cancelled;
        } catch (RuntimeException e) {
            // 客户端断开（SSE 推送失败）按取消处理，run 标 CANCELLED 且不落草稿
            throw new GenerationException.Cancelled("客户端连接已断开");
        }
    }

    private static void emitQuietly(Consumer<GenerationEvent> sink, GenerationEvent event) {
        try {
            sink.accept(event);
        } catch (RuntimeException ignored) {
            // 终态事件推送失败不覆盖已定稿的 run 状态
        }
    }

    private void updateRunSafely(StudioAiGeneration run, GenerationRunCommand command) {
        try {
            repository.updateRun(run);
        } catch (RuntimeException e) {
            log.error("[StudioAiGen] 更新 run 记录失败 runId={} status={} error={}",
                    run.getRunId(), run.getStatus(), GenerationSanitizer.sanitizeMessage(e.getMessage()));
        }
    }

    private void auditSafely(GenerationAuditPort.AuditRecord record) {
        try {
            if (auditPort != null) {
                auditPort.record(record);
            }
        } catch (RuntimeException e) {
            log.warn("[StudioAiGen] 审计记录失败 runId={} error={}",
                    record.runId(), GenerationSanitizer.sanitizeMessage(e.getMessage()));
        }
    }

    private static Map<String, Object> parseMap(String json) {
        if (json == null || json.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            JsonNode node = MAPPER.readTree(json);
            if (node != null && node.isObject()) {
                return MAPPER.convertValue(node, LinkedHashMap.class);
            }
        } catch (Exception ignored) {
            // 预览 JSON 不可解析时返回空对象，不阻断事件输出
        }
        return new LinkedHashMap<>();
    }

    private static String writeJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private record ModelReply(String content, String finishReason) {
    }

    /** 20261227-chenweihua STUDIO-AI-13 集成：生成缓存查询维度（租户/指令/提示词版本由调用处传入缓存）。 */
    private record CacheLookup(Long projectId, String pageSummary, String promptVersionTag) {
    }

    private static GeneratedPageData pageDataOf(JsonNode compiledDocument) {
        return compiledDocument == null ? GeneratedPageData.EMPTY
                : GeneratedPageData.fromCompiledDocument(compiledDocument);
    }

    private record ValidatedPage(String key, String name, String role,
                                 List<org.flowengine.studio.domain.ai.AiGeneratedNode> nodes,
                                 GeneratedPageData data) {
        private ValidatedPage {
            nodes = nodes == null ? List.of() : List.copyOf(nodes);
            data = data == null ? GeneratedPageData.EMPTY : data;
        }
    }

    private static final class RunState {
        long startedNanos;
        int traceSeq;
        DraftTargetType targetType;
        List<ValidatedPage> validatedPages = List.of();
        List<GenerationOutputParser.ParsedEvent> parsedEvents = List.of();
        int promptTokens;
        int completionTokens;
        int repairCount;
        String modelKey;
        String workaiRunId;
        final List<Map<String, Object>> stages = new ArrayList<>();
        StudioGenerationPagePort.PageSnapshot snapshot;
        String rawOutput;
        List<Map<String, Object>> lastErrors = List.of();
        List<org.flowengine.studio.domain.ai.AiGeneratedNode> normalizedNodes = List.of();
        JsonNode compiledDocument;
        GenerationDiff diff;
        Long draftId;
        String previewJson;
        Long projectId;
        AiGenerationResult aiResult;
        boolean draftCommitted;
        // 20261227-chenweihua STUDIO-AI-10：多轮元素级编辑状态
        boolean patchMode;
        Integer baseRevision;
        Integer latestRevision;
        String conflictHint;
        String sessionId;
        StudioAiSession session;
        String selectionJson = "{}";
        List<String> selectedNodeIds = List.of();
        SessionContextAssembler.SessionContext sessionContext;
        StudioPatchEngine.PatchResult patchResult;
        // 20261227-chenweihua STUDIO-AI-13 集成：上下文/提示词版本/成本预算/生成缓存观测状态
        ContextAssemblyResult contextResult;
        boolean promptFallbackStatic = true;
        boolean versionedSystemTemplateUsed;
        String systemPromptSource;
        int systemPromptChars;
        boolean jsonConstraintInjected;
        String constraintTemplateId;
        String constraintVersion;
        String constraintShaPrefix;
        boolean cacheConsidered;
        boolean cacheHit;
        CacheLookup cacheLookup;
        CostBudgetGuard.BudgetDecision budgetDecision;
        GenerationCostTracker.CostReport dailyReport;

        int nextTraceSeq() {
            return traceSeq++;
        }
    }
}
