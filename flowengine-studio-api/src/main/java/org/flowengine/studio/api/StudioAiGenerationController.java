package org.flowengine.studio.api;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.studio.application.ai.StudioAiStreamEvent;
import org.flowengine.studio.application.ai.generation.GenerationCancelToken;
import org.flowengine.studio.application.ai.generation.GenerationEvent;
import org.flowengine.studio.application.ai.generation.GenerationEventType;
import org.flowengine.studio.application.ai.generation.GenerationRunCommand;
import org.flowengine.studio.application.ai.generation.GenerationRunResult;
import org.flowengine.studio.application.ai.generation.GenerationV1CompatProjector;
import org.flowengine.studio.application.ai.generation.StudioAiGenerationApplicationService;
import org.flowengine.studio.application.action.StudioWriteActionPort;
import org.flowengine.studio.domain.ai.generation.GenerationIntent;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Studio AI 生成编排 SSE v2 接口（STUDIO-AI-08）。
 * <p>
 * 端点：
 * <ul>
 *   <li>{@code POST /studio/ai/generation/run}：SSE v2 生成流（按契约
 *       spec/studio/generation-protocol/v2.json 发出 run_started/plan/delta/section/validation/
 *       repair/diff/draft/error/done）；{@code protocol=v1} 时通过
 *       {@link GenerationV1CompatProjector} 投影为既有 v1 事件词汇；</li>
 *   <li>{@code GET /studio/ai/generation/runs} / {@code GET /studio/ai/generation/runs/{runId}}：
 *       run 记录查询（只读）；</li>
 *   <li>{@code POST /studio/ai/generation/runs/{runId}/cancel}：取消运行中的 run（幂等）。</li>
 * </ul>
 * 鉴权/租户/并发沿用既有 {@code StudioAiController} 口径：仅转发到应用层，规则在应用服务与领域层；
 * 不修改既有 v1 {@code /studio/ai/generate} 端点与既有 Controller。
 * 20261227-chenweihua STUDIO-AI-08 WP2
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/ai/generation")
@SaCheckLogin
public class StudioAiGenerationController {

    private static final long DEFAULT_STREAM_TIMEOUT_MS = 320_000L;
    private static final ObjectMapper JSON = new ObjectMapper();

    private static final String ACTION_LIST = "studio.ai.generation.list";
    private static final String ACTION_DETAIL = "studio.ai.generation.detail";
    private static final String ACTION_CANCEL = "studio.ai.generation.cancel";

    private final StudioAiGenerationApplicationService studioAiGenerationApplicationService;
    private final StudioAiConcurrencyGuard concurrencyGuard;
    /** 20261227-chenweihua STUDIO-AI-09 WP2：run 列表/详情/取消经 Action 网关（契约/Policy/幂等/审计/Outbox）。 */
    private final StudioWriteActionPort studioWriteActionPort;

    @Value("${flowengine.studio.ai.request-timeout-ms:320000}")
    private long streamTimeoutMs = DEFAULT_STREAM_TIMEOUT_MS;

    /**
     * SSE v2 生成入口。
     */
    @PostMapping(value = "/run", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter run(@RequestBody RunRequest body,
                          @RequestParam(name = "protocol", required = false) String protocolParam) {
        if (body == null) {
            throw new IllegalArgumentException("请求体不能为空");
        }
        String protocol = resolveProtocol(protocolParam, body.getProtocol());
        String tenantId = currentTenant();
        String userId = LoginHelper.getUserIdStr();
        boolean admin = isAdminQuietly();
        GenerationRunCommand command = new GenerationRunCommand(
                tenantId,
                currentUserId(),
                admin,
                GenerationIntent.parse(body.getIntent()),
                parseOptionalLong(body.getProjectId(), "projectId"),
                parseOptionalLong(body.getPageId(), "pageId"),
                body.getSessionId(),
                body.getWorkaiRunId(),
                firstNonBlank(body.getModelKey(), body.getProviderId()),
                body.getPrompt(),
                body.getPageContext(),
                body.getSelectionContext(),
                body.getMaxOutputTokens() == null ? 0 : body.getMaxOutputTokens(),
                body.getReferenceType(),
                body.getReferenceRef(),
                body.getTimeoutMs() == null ? 0L : body.getTimeoutMs(),
                body.getTargetType(),
                body.getProjectName(),
                body.getProjectType(),
                body.getTemplateId(),
                body.getBlockId(),
                body.getBaseRevision());
        SseEmitter emitter = new SseEmitter(streamTimeoutMs);
        StudioAiConcurrencyGuard.Admission admission = concurrencyGuard.tryAcquire(tenantId, userId);
        if (admission == null) {
            completeBusy(emitter, protocol);
            return emitter;
        }
        GenerationCancelToken cancelToken = new GenerationCancelToken();
        AtomicBoolean taskFinished = new AtomicBoolean();
        Future<?>[] taskRef = new Future<?>[1];
        Runnable cancelTask = () -> {
            cancelToken.cancel();
            Future<?> task = taskRef[0];
            if (task != null && !taskFinished.get()) {
                task.cancel(true);
            }
            admission.close();
        };
        emitter.onCompletion(cancelTask);
        emitter.onTimeout(() -> {
            cancelTask.run();
            emitter.complete();
        });
        emitter.onError(error -> cancelTask.run());

        boolean v1Protocol = "v1".equals(protocol);
        try {
            taskRef[0] = concurrencyGuard.submit(() -> {
                try {
                    if (v1Protocol) {
                        GenerationV1CompatProjector projector = new GenerationV1CompatProjector();
                        GenerationRunResult result = studioAiGenerationApplicationService.run(
                                command, cancelToken,
                                event -> projector.onEvent(event).forEach(v1 -> sendV1(emitter, v1)));
                        for (StudioAiStreamEvent v1 : projector.complete(result)) {
                            sendV1(emitter, v1);
                        }
                    } else {
                        studioAiGenerationApplicationService.run(command, cancelToken,
                                event -> sendV2(emitter, event));
                    }
                    taskFinished.set(true);
                    emitter.complete();
                } catch (Exception error) {
                    taskFinished.set(true);
                    log.warn("[StudioAiGen] 生成流失败: {}", safeMessage(error));
                    try {
                        if (v1Protocol) {
                            sendV1(emitter, StudioAiStreamEvent.error(safeMessage(error)));
                        } else {
                            sendV2(emitter, GenerationEvent.of(GenerationEventType.ERROR,
                                    "code", "GENERATION_FAILED",
                                    "message", safeMessage(error),
                                    "retryable", true));
                        }
                    } catch (Exception ignored) {
                        // emitter 可能已断开；onCompletion 仍会负责释放额度
                    }
                    emitter.complete();
                } finally {
                    admission.close();
                }
            });
        } catch (RejectedExecutionException error) {
            admission.close();
            log.warn("[StudioAiGen] 全局并发队列已满，拒绝请求");
            completeBusy(emitter, protocol);
        }
        return emitter;
    }

    @GetMapping("/runs")
    public R<List<Map<String, Object>>> runs(@RequestParam(required = false) String projectId,
                                             @RequestParam(required = false) String pageId,
                                             @RequestParam(required = false) String status,
                                             @RequestParam(required = false, defaultValue = "20") int limit) {
        Long parsedProjectId = parseOptionalLong(projectId, "projectId");
        Long parsedPageId = parseOptionalLong(pageId, "pageId");
        Map<String, Object> args = new LinkedHashMap<>();
        StudioRestActionSupport.putIfNotNull(args, "projectId", StudioRestActionSupport.text(parsedProjectId));
        StudioRestActionSupport.putIfNotNull(args, "pageId", StudioRestActionSupport.text(parsedPageId));
        if (status != null && !status.isBlank()) {
            args.put("status", status.trim().toUpperCase(Locale.ROOT));
        }
        args.put("limit", Math.max(1, Math.min(limit <= 0 ? 20 : limit, 50)));
        Map<String, Object> outcome = studioWriteActionPort.invoke(ACTION_LIST, args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok(StudioRestActionSupport.mapList(StudioRestActionSupport.result(outcome).get("items")));
    }

    @GetMapping("/runs/{runId}")
    public R<Map<String, Object>> runDetail(@PathVariable String runId) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("runId", runId);
        Map<String, Object> outcome = studioWriteActionPort.invoke(ACTION_DETAIL, args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok(StudioRestActionSupport.result(outcome));
    }

    @PostMapping("/runs/{runId}/cancel")
    public R<Map<String, Object>> cancel(@PathVariable String runId) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("runId", runId);
        Map<String, Object> outcome = studioWriteActionPort.invoke(ACTION_CANCEL, args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        Map<String, Object> result = StudioRestActionSupport.result(outcome);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("runId", result.getOrDefault("runId", runId));
        data.put("cancelled", result.get("cancelled"));
        return R.ok(data);
    }

    private void completeBusy(SseEmitter emitter, String protocol) {
        try {
            if ("v1".equals(protocol)) {
                sendV1(emitter, StudioAiStreamEvent.error("AI 服务繁忙，请稍后重试"));
            } else {
                sendV2(emitter, GenerationEvent.of(GenerationEventType.ERROR,
                        "code", "AI_BUSY",
                        "message", "AI 服务繁忙，请稍后重试",
                        "retryable", true));
            }
        } catch (Exception error) {
            log.warn("[StudioAiGen] 忙碌提示发送失败: {}", error.getMessage());
        }
        emitter.complete();
    }

    private void sendV2(SseEmitter emitter, GenerationEvent event) {
        try {
            // 20261228-chenweihua：v2 契约（spec/studio/generation-protocol/v2.json）要求 sectionIndex/draftId/baseRevision/
            // usage/diff.summary 等字段为 JSON number；全局 Jackson Number→String（防雪花 ID 丢精度）会把数值写成字符串，
            // 前端严格契约解码判 invalid_payload 并永远收不到 done。此处用不挂全局模块的 Jackson 2 序列化器预序列化，
            // 以原始 JSON 字节写出（仅影响 SSE v2 事件帧，不改全局 HTTP 序列化与 v1 投影路径）；
            // 但 draft.preview 是自由对象，其中 pageId/projectId 等雪花 ID 若以 JSON number 下发会在 JS 端丢精度
            // （2136374348373553154 → 2136374348373553200），故 preview 内所有 *Id 数值字段按项目约定转字符串。
            Map<String, Object> payload = event.data();
            if (event.type() == GenerationEventType.DRAFT && payload.get("preview") != null) {
                payload = new LinkedHashMap<>(payload);
                payload.put("preview", stringifyPreviewSnowflakeIds(payload.get("preview")));
            }
            byte[] json = JSON.writeValueAsString(payload).getBytes(StandardCharsets.UTF_8);
            emitter.send(SseEmitter.event().name(event.name()).data(json, MediaType.APPLICATION_JSON));
        } catch (Exception e) {
            throw new org.flowengine.studio.domain.ai.AiProviderException("SSE 推送失败: " + e.getMessage(), e);
        }
    }

    /** 20261228-chenweihua：draft.preview 内 *Id 数值转字符串（雪花 ID 防 JS 精度丢失），其余值原样保留。 */
    private static Object stringifyPreviewSnowflakeIds(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = String.valueOf(entry.getKey());
                Object item = entry.getValue();
                if (key.endsWith("Id") && item instanceof Number number) {
                    out.put(key, number.toString());
                } else {
                    out.put(key, stringifyPreviewSnowflakeIds(item));
                }
            }
            return out;
        }
        if (value instanceof List<?> list) {
            java.util.List<Object> out = new java.util.ArrayList<>(list.size());
            for (Object item : list) {
                out.add(stringifyPreviewSnowflakeIds(item));
            }
            return out;
        }
        return value;
    }

    private void sendV1(SseEmitter emitter, StudioAiStreamEvent event) {
        try {
            emitter.send(SseEmitter.event().name(event.type()).data(event));
        } catch (Exception e) {
            throw new org.flowengine.studio.domain.ai.AiProviderException("SSE 推送失败: " + e.getMessage(), e);
        }
    }

    public static Map<String, Object> toRunView(StudioAiGeneration run) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", run.getId() == null ? null : String.valueOf(run.getId()));
        view.put("runId", run.getRunId());
        view.put("projectId", run.getProjectId() == null ? null : String.valueOf(run.getProjectId()));
        view.put("pageId", run.getPageId() == null ? null : String.valueOf(run.getPageId()));
        view.put("draftId", run.getDraftId() == null ? null : String.valueOf(run.getDraftId()));
        view.put("sessionId", run.getSessionId());
        view.put("workaiRunId", run.getWorkaiRunId());
        view.put("userId", run.getUserId());
        view.put("intent", run.getIntent());
        view.put("status", run.getStatus());
        view.put("modelKey", run.getModelKey());
        view.put("referenceType", run.getReferenceType());
        view.put("referenceRef", run.getReferenceRef());
        view.put("fidelity", parseJson(run.getFidelityJson()));
        view.put("promptTokens", run.getPromptTokens());
        view.put("completionTokens", run.getCompletionTokens());
        view.put("latencyMs", run.getLatencyMs());
        view.put("repairCount", run.getRepairCount());
        view.put("errorCode", run.getErrorCode());
        view.put("requestSummary", parseJson(run.getRequestSummaryJson()));
        view.put("resultSummary", parseJson(run.getResultSummaryJson()));
        view.put("createdBy", run.getCreatedBy());
        view.put("createTime", run.getCreateTime());
        view.put("updateTime", run.getUpdateTime());
        return view;
    }

    private static Object parseJson(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return JSON.readValue(json, Object.class);
        } catch (Exception e) {
            return json;
        }
    }

    private static String resolveProtocol(String param, String bodyValue) {
        String raw = param != null && !param.isBlank() ? param : bodyValue;
        String normalized = raw == null || raw.isBlank() ? "v2" : raw.trim().toLowerCase(Locale.ROOT);
        if (!"v1".equals(normalized) && !"v2".equals(normalized)) {
            throw new IllegalArgumentException("protocol 仅支持 v1/v2");
        }
        return normalized;
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) {
            return a.trim();
        }
        if (b != null && !b.isBlank()) {
            return b.trim();
        }
        return null;
    }

    private static Long parseOptionalLong(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException(field + " 格式不正确");
        }
    }

    private static Long currentUserId() {
        try {
            return Long.valueOf(LoginHelper.getUserIdStr());
        } catch (Exception e) {
            throw new IllegalArgumentException("当前用户身份无效");
        }
    }

    private static String currentTenant() {
        String tenantId = TenantHelper.getTenantId();
        return tenantId == null || tenantId.isBlank() ? "000000" : tenantId;
    }

    private static boolean isAdminQuietly() {
        try {
            return LoginHelper.isAdmin();
        } catch (Exception e) {
            return false;
        }
    }

    private static String safeMessage(Exception error) {
        String message = error.getMessage();
        if (message == null || message.isBlank()) {
            return "AI 生成失败";
        }
        return message.length() > 240 ? message.substring(0, 240) : message;
    }

    /**
     * 生成请求体（字段与 v1 StudioAiGenerateRequest 兼容：providerId 作为 modelKey 别名）。
     */
    public static class RunRequest {
        public Integer getBaseRevision() {
            return baseRevision;
        }

        public void setBaseRevision(Integer baseRevision) {
            this.baseRevision = baseRevision;
        }

        private String prompt;
        private String intent;
        private String pageId;
        private String projectId;
        private String modelKey;
        private String providerId;
        private String sessionId;
        private String workaiRunId;
        private String pageContext;
        private String selectionContext;
        private Integer maxOutputTokens;
        private String referenceType;
        private String referenceRef;
        private Long timeoutMs;
        private String protocol;
        /** 20261227-chenweihua STUDIO-AI-09：目标类型（PAGE_PATCH/NEW_PAGE/NEW_PROJECT）与新建项目/起点参数。 */
        private String targetType;
        private String projectName;
        private String projectType;
        private String templateId;
        private String blockId;
        /** 20261227-chenweihua STUDIO-AI-10：多轮按元素 id Patch 模式的页面 baseRevision（与当前 revision 不一致时安全拒绝）。 */
        private Integer baseRevision;

        public String getPrompt() {
            return prompt;
        }

        public void setPrompt(String prompt) {
            this.prompt = prompt;
        }

        public String getIntent() {
            return intent;
        }

        public void setIntent(String intent) {
            this.intent = intent;
        }

        public String getPageId() {
            return pageId;
        }

        public void setPageId(String pageId) {
            this.pageId = pageId;
        }

        public String getProjectId() {
            return projectId;
        }

        public void setProjectId(String projectId) {
            this.projectId = projectId;
        }

        public String getModelKey() {
            return modelKey;
        }

        public void setModelKey(String modelKey) {
            this.modelKey = modelKey;
        }

        public String getProviderId() {
            return providerId;
        }

        public void setProviderId(String providerId) {
            this.providerId = providerId;
        }

        public String getSessionId() {
            return sessionId;
        }

        public void setSessionId(String sessionId) {
            this.sessionId = sessionId;
        }

        public String getWorkaiRunId() {
            return workaiRunId;
        }

        public void setWorkaiRunId(String workaiRunId) {
            this.workaiRunId = workaiRunId;
        }

        public String getPageContext() {
            return pageContext;
        }

        public void setPageContext(String pageContext) {
            this.pageContext = pageContext;
        }

        public String getSelectionContext() {
            return selectionContext;
        }

        public void setSelectionContext(String selectionContext) {
            this.selectionContext = selectionContext;
        }

        public Integer getMaxOutputTokens() {
            return maxOutputTokens;
        }

        public void setMaxOutputTokens(Integer maxOutputTokens) {
            this.maxOutputTokens = maxOutputTokens;
        }

        public String getReferenceType() {
            return referenceType;
        }

        public void setReferenceType(String referenceType) {
            this.referenceType = referenceType;
        }

        public String getReferenceRef() {
            return referenceRef;
        }

        public void setReferenceRef(String referenceRef) {
            this.referenceRef = referenceRef;
        }

        public Long getTimeoutMs() {
            return timeoutMs;
        }

        public void setTimeoutMs(Long timeoutMs) {
            this.timeoutMs = timeoutMs;
        }

        public String getProtocol() {
            return protocol;
        }

        public void setProtocol(String protocol) {
            this.protocol = protocol;
        }

        public String getTargetType() {
            return targetType;
        }

        public void setTargetType(String targetType) {
            this.targetType = targetType;
        }

        public String getProjectName() {
            return projectName;
        }

        public void setProjectName(String projectName) {
            this.projectName = projectName;
        }

        public String getProjectType() {
            return projectType;
        }

        public void setProjectType(String projectType) {
            this.projectType = projectType;
        }

        public String getTemplateId() {
            return templateId;
        }

        public void setTemplateId(String templateId) {
            this.templateId = templateId;
        }

        public String getBlockId() {
            return blockId;
        }

        public void setBlockId(String blockId) {
            this.blockId = blockId;
        }
    }
}
