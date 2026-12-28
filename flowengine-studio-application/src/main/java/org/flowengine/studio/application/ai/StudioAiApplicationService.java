package org.flowengine.studio.application.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.domain.ai.AiCopyCandidate;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.flowengine.studio.domain.ai.AiGenerationRequest;
import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.AiProvider;
import org.flowengine.studio.domain.ai.AiProviderConfig;
import org.flowengine.studio.domain.ai.AiProviderConfigRepository;
import org.flowengine.studio.domain.ai.AiProviderException;
import org.flowengine.studio.domain.ai.AiProviderRegistry;
import org.flowengine.studio.domain.ai.AiProviderSummary;
import org.flowengine.studio.domain.ai.AiProviderType;
import org.flowengine.studio.domain.ai.AiTaskType;
import org.flowengine.studio.domain.ai.AiTextChunk;
import org.flowengine.studio.domain.ai.AiTextRequest;
import org.flowengine.studio.domain.ai.AiUiGenerationMode;
import org.flowengine.studio.domain.ai.AiHttpSupport;
import org.flowengine.studio.application.ai.catalog.StudioCatalogLoader;
import org.flowengine.studio.application.ai.catalog.StudioCatalogPromptTrimmer;
import org.flowengine.studio.application.ai.catalog.StudioCatalogValidator;
import org.flowengine.studio.application.ai.design.StudioDesignSystemLoader;
import org.flowengine.studio.application.ai.design.StudioDesignSystemPromptBuilder;
import org.flowengine.studio.application.ai.gateway.StudioModelGatewayClient;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.flowengine.system.service.ModelGatewayActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Studio AI 用例编排：提示词、流式调用、结构化结果校验。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
@Slf4j
@Service
public class StudioAiApplicationService {

    private static final int MAX_NODES = 80;
    private static final int MAX_COPY = 8;
    private static final int MAX_CONTEXT_CHARS = 12000;
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final java.util.regex.Pattern UNSAFE_MODEL_CONTENT = java.util.regex.Pattern.compile(
            "(?is)<\\s*script\\b|javascript\\s*:|\\son[a-z]+\\s*=");

    private static final int PLATFORM_MAX_CONCURRENT = 2;
    private static final int PLATFORM_MAX_OUTPUT_TOKENS = 32768;

    private final AiProviderConfigRepository configRepository;
    private final AiProviderRegistry providerRegistry;
    private final StudioAiDraftApplicationService studioAiDraftApplicationService;
    /** 20261227-chenweihua（STUDIO-AI-07）：平台 ModelGateway 统一接入入口；旧三参构造仅兼容既有单测。 */
    private final ModelGatewayActionPort modelGateway;
    private final StudioModelGatewayClient gatewayClient;
    /**
     * 20261227-chenweihua（STUDIO-AI-07）：仅旧三参构造（既有单测）置 true；
     * 生产 @Autowired 装配路径永远为 false——未接入平台网关时直接失败，不回落直连上游。
     */
    private final boolean legacyProviderFallback;
    private final ConcurrentHashMap<String, AtomicInteger> concurrentByUser = new ConcurrentHashMap<>();

    @Autowired
    public StudioAiApplicationService(AiProviderConfigRepository configRepository,
                                      AiProviderRegistry providerRegistry,
                                      StudioAiDraftApplicationService studioAiDraftApplicationService,
                                      ObjectProvider<ModelGatewayActionPort> modelGatewayProvider) {
        this(configRepository, providerRegistry, studioAiDraftApplicationService,
                modelGatewayProvider == null ? null : modelGatewayProvider.getIfAvailable(), false);
    }

    /** 兼容既有单测的旧构造：仅该构造开启 legacy provider 兼容分支，生产不装配。 */
    public StudioAiApplicationService(AiProviderConfigRepository configRepository,
                                      AiProviderRegistry providerRegistry,
                                      StudioAiDraftApplicationService studioAiDraftApplicationService) {
        this(configRepository, providerRegistry, studioAiDraftApplicationService, (ModelGatewayActionPort) null, true);
    }

    /** 20261227-chenweihua（STUDIO-AI-07）：生产装配注入平台 ModelGateway。 */
    public StudioAiApplicationService(AiProviderConfigRepository configRepository,
                                      AiProviderRegistry providerRegistry,
                                      StudioAiDraftApplicationService studioAiDraftApplicationService,
                                      ModelGatewayActionPort modelGateway) {
        this(configRepository, providerRegistry, studioAiDraftApplicationService, modelGateway, false);
    }

    private StudioAiApplicationService(AiProviderConfigRepository configRepository,
                                       AiProviderRegistry providerRegistry,
                                       StudioAiDraftApplicationService studioAiDraftApplicationService,
                                       ModelGatewayActionPort modelGateway,
                                       boolean legacyProviderFallback) {
        this.configRepository = configRepository;
        this.providerRegistry = providerRegistry;
        this.studioAiDraftApplicationService = studioAiDraftApplicationService;
        this.modelGateway = modelGateway;
        this.gatewayClient = modelGateway == null ? null : new StudioModelGatewayClient(modelGateway);
        this.legacyProviderFallback = legacyProviderFallback;
    }

    public List<AiProviderSummary> listAvailable(String tenantId) {
        if (gatewayClient != null) {
            return modelGateway.availableModels().stream()
                    .map(m -> new AiProviderSummary(
                            text(m.get("id"), text(m.get("code"), "platform-model")),
                            text(m.get("name"), text(m.get("model"), "平台模型")),
                            AiProviderType.OPENAI_COMPATIBLE,
                            text(m.get("model"), "unknown"),
                            true))
                    .toList();
        }
        requireLegacyOrThrow();
        return configRepository.findEnabled(tenantId).stream()
                .map(c -> new AiProviderSummary(c.id(), c.name(), c.type(), c.model(), true))
                .toList();
    }

    public List<AiProviderConfig> listManageable(String tenantId) {
        if (gatewayClient != null) {
            return modelGateway.availableModels().stream()
                    .map(m -> new AiProviderConfig(
                            text(m.get("id"), text(m.get("code"), "platform-model")),
                            text(m.get("name"), text(m.get("model"), "平台模型")),
                            AiProviderType.OPENAI_COMPATIBLE,
                            text(m.get("baseUrl"), ""),
                            text(m.get("model"), "unknown"),
                            "",
                            true,
                            clamp(intOf(m.get("timeoutSeconds"), 120), 5, 300, 120),
                            clamp(intOf(m.get("maxOutputTokens"), 4096), 128, 32768, 4096),
                            clamp(intOf(m.get("maxConcurrent"), PLATFORM_MAX_CONCURRENT), 1, 32, PLATFORM_MAX_CONCURRENT)))
                    .toList();
        }
        requireLegacyOrThrow();
        return configRepository.findAll(tenantId);
    }

    /** 20261227-chenweihua（STUDIO-AI-07）：私有 provider 配置只读收敛，写操作统一拒绝。 */
    public AiProviderConfig saveConfig(String tenantId, AiProviderConfig config, boolean replaceApiKey, String operator) {
        throw new AiProviderException("[STUDIO_AI_PROVIDER_READONLY] Studio 私有 provider 配置已收敛为只读，请在平台模型网关统一配置");
    }

    public void deleteConfig(String tenantId, String id) {
        throw new AiProviderException("[STUDIO_AI_PROVIDER_READONLY] Studio 私有 provider 配置已收敛为只读，请在平台模型网关统一配置");
    }

    public AiProviderConfig setEnabled(String tenantId, String id, boolean enabled, String operator) {
        throw new AiProviderException("[STUDIO_AI_PROVIDER_READONLY] Studio 私有 provider 配置已收敛为只读，请在平台模型网关统一配置");
    }

    public String testConnection(String tenantId, String providerId) {
        if (gatewayClient != null) {
            StudioModelGatewayClient.Call call = StudioModelGatewayClient.Call.of(
                    "chat", "You are a connectivity probe. Reply with exactly OK.",
                    "Reply with exactly OK.", Math.min(256, PLATFORM_MAX_OUTPUT_TOKENS), "text");
            StudioModelGatewayClient.Result result;
            try {
                result = gatewayClient.complete(call, null, () -> Thread.currentThread().isInterrupted());
            } catch (AiProviderException e) {
                throw e;
            } catch (RuntimeException e) {
                throw new AiProviderException(safeMessage(e), e);
            }
            String body = result.content() == null ? "" : result.content().trim();
            if (body.isEmpty()) {
                throw new AiProviderException("连接测试未返回内容");
            }
            return "连接正常";
        }
        requireLegacyOrThrow();
        AiProviderConfig config = requireConfig(tenantId, providerId);
        AiProvider provider = providerRegistry.require(config.type());
        AiTextRequest probe = new AiTextRequest(
                AiTaskType.COPYWRITING,
                "You are a connectivity probe. Reply with exactly OK.",
                "Reply with exactly OK.",
                Math.min(256, config.maxOutputTokens())
        );
        StringBuilder text = new StringBuilder();
        provider.stream(config, probe, chunk -> {
            if (!chunk.text().isEmpty()) {
                text.append(chunk.text());
            }
        });
        String body = text.toString().trim();
        if (body.isEmpty()) {
            throw new AiProviderException("连接测试未返回内容");
        }
        // 安全加固：连通性测试只回传是否连通，不把上游返回内容透出到前端，
        // 避免 baseUrl 可控时把内网响应带回给调用方（SSRF 回显）
        return "连接正常";
    }

    /**
     * 流式生成：阶段回调 → 增量文本 → 最终结构化结果。
     */
    public AiGenerationResult generateStreaming(
            String tenantId,
            String userId,
            String providerId,
            AiGenerationRequest request,
            Consumer<StudioAiStreamEvent> events
    ) {
        return generateStreaming(tenantId, userId, false, providerId, null, request, events);
    }

    /**
     * 流式生成（治理链版）：阶段回调 → 增量文本 → 结构校验 → 差异预览/草稿 → 最终结构化结果。
     * <p>
     * pageId 非空且为 UI 生成时，生成结果只落到 AI 草稿表并推送 draft 事件（含 draftId 与差异预览），
     * 绝不直接写页面；后续应用必须经人工确认与受治理 Action 完成。
     */
    public AiGenerationResult generateStreaming(
            String tenantId,
            String userId,
            boolean admin,
            String providerId,
            Long pageId,
            AiGenerationRequest request,
            Consumer<StudioAiStreamEvent> events
    ) {
        // 20261227-chenweihua（STUDIO-AI-07）：生产路径统一经平台 ModelGateway（含路由/配额/熔断/
        // 超时/取消/成本/审计）；旧 provider 路径仅保留给未装配平台网关的既有单测构造。
        if (gatewayClient != null) {
            return generateStreamingViaGateway(tenantId, userId, admin, pageId, request, events);
        }
        requireLegacyOrThrow();
        AiProviderConfig config = resolveConfig(tenantId, providerId);
        acquireSlot(userId, config.maxConcurrent());
        try {
            events.accept(StudioAiStreamEvent.stage("preparing", "正在准备提示词"));
            AiTextRequest textRequest = buildTextRequest(request, config.maxOutputTokens());
            AiProvider provider = providerRegistry.require(config.type());
            events.accept(StudioAiStreamEvent.stage("generating", "正在调用模型"));

            StringBuilder raw = new StringBuilder(Math.min(request.maxOutputTokens() * 4, 65536));
            provider.stream(config, textRequest, chunk -> {
                if (Thread.currentThread().isInterrupted()) {
                    throw new AiProviderException("AI 生成已取消");
                }
                if (!chunk.text().isEmpty()) {
                    raw.append(chunk.text());
                    events.accept(StudioAiStreamEvent.delta(chunk.text()));
                }
                if (chunk.completed()) {
                    events.accept(StudioAiStreamEvent.stage("validating", "正在校验结构化结果"));
                }
            });
            if (Thread.currentThread().isInterrupted()) {
                throw new AiProviderException("AI 生成已取消");
            }

            AiGenerationResult result = parseAndValidate(request, raw.toString());
            StudioAiDraft draft = null;
            if (request.taskType() == AiTaskType.UI_GENERATION && pageId != null) {
                events.accept(StudioAiStreamEvent.stage("previewing", "正在生成差异预览并保存草稿"));
                draft = studioAiDraftApplicationService.createDraft(tenantId, userIdLong(userId), admin, pageId,
                        config.id(), request, result);
            }
            events.accept(StudioAiStreamEvent.result(result));
            if (draft != null) {
                events.accept(StudioAiStreamEvent.draft(String.valueOf(draft.getId()), draft.getPreviewJson()));
            }
            return result;
        } finally {
            releaseSlot(userId);
        }
    }

    /**
     * 20261227-chenweihua（STUDIO-AI-07）：经平台 ModelGateway 的流式生成（chat 能力位）。
     * 结构化输出走 responseFormat=json_object；finishReason=length 由客户端分片续写；
     * 平台无可用端点/降级时显式失败；取消按线程中断传递到上游流读取循环。
     */
    private AiGenerationResult generateStreamingViaGateway(
            String tenantId,
            String userId,
            boolean admin,
            Long pageId,
            AiGenerationRequest request,
            Consumer<StudioAiStreamEvent> events
    ) {
        acquireSlot(userId, PLATFORM_MAX_CONCURRENT);
        try {
            events.accept(StudioAiStreamEvent.stage("preparing", "正在准备提示词"));
            AiTextRequest textRequest = buildTextRequest(request, PLATFORM_MAX_OUTPUT_TOKENS);
            events.accept(StudioAiStreamEvent.stage("generating", "正在调用模型"));
            StringBuilder raw = new StringBuilder(Math.min(request.maxOutputTokens() * 4, 65536));
            StudioModelGatewayClient.Call call = StudioModelGatewayClient.Call.of(
                    "chat", textRequest.systemPrompt(), textRequest.userPrompt(),
                    textRequest.maxOutputTokens(), "json_object");
            StudioModelGatewayClient.Result gatewayResult;
            try {
                gatewayResult = gatewayClient.complete(call, delta -> {
                    if (Thread.currentThread().isInterrupted()) {
                        throw new AiProviderException("AI 生成已取消");
                    }
                    if (delta != null && !delta.isEmpty()) {
                        raw.append(delta);
                        events.accept(StudioAiStreamEvent.delta(delta));
                    }
                }, () -> Thread.currentThread().isInterrupted());
            } catch (AiProviderException e) {
                throw e;
            } catch (RuntimeException e) {
                if (Thread.currentThread().isInterrupted()) {
                    throw new AiProviderException("AI 生成已取消", e);
                }
                throw new AiProviderException(safeMessage(e), e);
            }
            if (Thread.currentThread().isInterrupted()) {
                throw new AiProviderException("AI 生成已取消");
            }
            events.accept(StudioAiStreamEvent.stage("validating", "正在校验结构化结果"));
            String finalText = gatewayResult.content() != null && !gatewayResult.content().isEmpty()
                    ? gatewayResult.content() : raw.toString();
            AiGenerationResult result = parseAndValidate(request, finalText);
            StudioAiDraft draft = null;
            if (request.taskType() == AiTaskType.UI_GENERATION && pageId != null) {
                events.accept(StudioAiStreamEvent.stage("previewing", "正在生成差异预览并保存草稿"));
                String providerRef = gatewayResult.endpoint() == null ? "platform" : gatewayResult.endpoint();
                draft = studioAiDraftApplicationService.createDraft(tenantId, userIdLong(userId), admin, pageId,
                        providerRef, request, result);
            }
            events.accept(StudioAiStreamEvent.result(result));
            if (draft != null) {
                events.accept(StudioAiStreamEvent.draft(String.valueOf(draft.getId()), draft.getPreviewJson()));
            }
            return result;
        } finally {
            releaseSlot(userId);
        }
    }

    private void requireLegacyOrThrow() {
        if (!legacyProviderFallback) {
            throw new AiProviderException("[MODEL_GATEWAY_UNAVAILABLE] Studio 未接入平台模型网关，禁止直连上游模型");
        }
    }

    private static String text(Object value, String fallback) {
        if (value == null) {
            return fallback;
        }
        String s = String.valueOf(value).trim();
        return s.isEmpty() ? fallback : s;
    }

    private static int intOf(Object value, int fallback) {
        if (value instanceof Number n) {
            return n.intValue();
        }
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static int clamp(int value, int min, int max, int fallback) {
        return value < min || value > max ? fallback : value;
    }

    private static String safeMessage(RuntimeException e) {
        String message = e.getMessage();
        if (message == null || message.isBlank()) {
            return "AI 生成失败";
        }
        String cleaned = message.replaceAll("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+", "Bearer ****");
        return cleaned.length() > 240 ? cleaned.substring(0, 240) : cleaned;
    }

    private AiProviderConfig resolveConfig(String tenantId, String providerId) {
        if (providerId != null && !providerId.isBlank()) {
            return requireConfig(tenantId, providerId);
        }
        List<AiProviderConfig> enabled = configRepository.findEnabled(tenantId);
        if (enabled.isEmpty()) {
            throw new AiProviderException("未配置可用的 AI 模型");
        }
        return enabled.get(0);
    }

    private AiProviderConfig requireConfig(String tenantId, String providerId) {
        return configRepository.findById(tenantId, providerId)
                .filter(AiProviderConfig::enabled)
                .orElseThrow(() -> new AiProviderException("指定的 AI 模型不可用"));
    }

    AiTextRequest buildTextRequest(AiGenerationRequest request, int configMaxTokens) {
        int maxTokens = Math.min(request.maxOutputTokens(), configMaxTokens);
        String pageContext = clip(request.pageContext(), MAX_CONTEXT_CHARS);
        String selectionContext = clip(request.selectionContext(), MAX_CONTEXT_CHARS / 2);
        if (request.taskType() == AiTaskType.UI_GENERATION) {
            AiUiGenerationMode mode = request.uiMode() == null ? AiUiGenerationMode.PAGE : request.uiMode();
            // 可用类型与 props 指引唯一来源：spec/studio/catalog/v1/catalog.json（确定性裁剪，不硬编码类型清单）
            String catalogPrompt = StudioCatalogLoader.shared()
                    .promptSummary(StudioCatalogPromptTrimmer.DEFAULT_BUDGET_CHARS);
            // STUDIO-AI-06：设计系统（token / 文本样式 / light-dark 主题 / 生成规则 / UI Preset 可选项）确定性裁剪注入
            String designSystemPrompt = StudioDesignSystemLoader.shared()
                    .promptSummary(StudioDesignSystemPromptBuilder.DEFAULT_BUDGET_CHARS);
            String system = """
                    你是 Studio 页面结构生成器。只输出 JSON，不要 markdown。
                    输出格式：{"taskType":"UI_GENERATION","uiMode":"%s","nodes":[...]}
                    每个 node 字段：id,type,parentId,name,left,top,width,height,rotate,style,props。
                    %s
                    %s
                    使用规则：type 必须取自上面的 Catalog 类型（大小写不敏感，落库使用 Catalog 规范名）；不可生成类型禁止使用；props 只能使用对应类型的 propsSchema 字段（未登记字段会被丢弃，类型不匹配会被拒绝）；未在清单中列出的可生成类型可按 type 查询 Catalog。
                    使用扁平 parentId 表达父子；根节点 parentId 为 null；节点数不超过 %d；坐标与尺寸必须为正有限数。
                    style 必须使用结构化 Paint：填充 fill={"type":"solid","color":"#RRGGBB","opacity":1}（或 {"type":"none"}）；描边 stroke={"color":"#RRGGBB","width":1}；文字色 color="#RRGGBB"；fontSize 为数字；textAlign 取 left/center/right；圆角放 props.radius，整体透明度放 props.opacity。
                    文本与按钮文案放 props.text。
                    禁止输出 HTML、脚本、事件属性、外链脚本或 javascript: 内容。
                    """.formatted(mode.name(), catalogPrompt, designSystemPrompt, MAX_NODES);
            String user = """
                    生成范围：%s
                    用户需求：
                    %s

                    页面上下文摘要：
                    %s

                    选区上下文摘要：
                    %s
                    """.formatted(mode.name(), request.prompt(), pageContext, selectionContext);
            return new AiTextRequest(AiTaskType.UI_GENERATION, system, user, maxTokens);
        }

        String system = """
                你是 Studio 文案助手。只输出 JSON，不要 markdown。
                输出格式：{"taskType":"COPYWRITING","copyCandidates":[{"text":"...","rationale":"..."}]}
                候选数量 1 到 %d；text 必填。
                """.formatted(MAX_COPY);
        String user = """
                用户需求：
                %s

                页面上下文摘要：
                %s

                选区上下文摘要：
                %s
                """.formatted(request.prompt(), pageContext, selectionContext);
        return new AiTextRequest(AiTaskType.COPYWRITING, system, user, maxTokens);
    }

    AiGenerationResult parseAndValidate(AiGenerationRequest request, String rawText) {
        String json = extractJson(rawText);
        try {
            JsonNode root = MAPPER.readTree(json);
            AiTaskType taskType = AiTaskType.valueOf(root.path("taskType").asText(request.taskType().name()).toUpperCase(Locale.ROOT));
            if (taskType != request.taskType()) {
                throw new IllegalArgumentException("结果任务类型与请求不一致");
            }
            if (taskType == AiTaskType.UI_GENERATION) {
                AiUiGenerationMode uiMode = parseUiMode(root.path("uiMode").asText(null), request.uiMode());
                List<AiGeneratedNode> nodes = parseNodes(root.path("nodes"));
                validateNodeGraph(nodes);
                rejectUnsafeGeneratedNodes(nodes);
                // 输出校验：type 必须在 Catalog 且 generatable=true；props 对齐 propsSchema（未登记键丢弃、类型不匹配拒绝）
                List<AiGeneratedNode> validated = new StudioCatalogValidator(StudioCatalogLoader.shared())
                        .validateAndNormalize(nodes);
                return new AiGenerationResult(taskType, uiMode, validated, List.of());
            }
            List<AiCopyCandidate> candidates = parseCopy(root.path("copyCandidates"));
            if (candidates.isEmpty()) {
                throw new IllegalArgumentException("文案结果为空");
            }
            return new AiGenerationResult(taskType, null, List.of(), candidates);
        } catch (AiProviderException e) {
            throw e;
        } catch (Exception e) {
            throw new AiProviderException("结构化结果校验失败: " + AiHttpSupport.sanitizeMessage(e.getMessage()), e);
        }
    }

    private List<AiGeneratedNode> parseNodes(JsonNode nodesNode) {
        if (!(nodesNode instanceof ArrayNode array) || array.isEmpty()) {
            throw new IllegalArgumentException("nodes 必须是非空数组");
        }
        if (array.size() > MAX_NODES) {
            throw new IllegalArgumentException("生成节点数超过上限 " + MAX_NODES);
        }
        List<AiGeneratedNode> nodes = new ArrayList<>(array.size());
        for (JsonNode item : array) {
            // 不在解析期硬编码类型清单：保留模型原始 type，由 Catalog 校验器判定存在性/可生成性并归一规范名
            String type = item.path("type").asText("").trim();
            nodes.add(new AiGeneratedNode(
                    item.path("id").asText(),
                    type,
                    item.has("parentId") && !item.get("parentId").isNull()
                            ? item.path("parentId").asText(null)
                            : null,
                    item.path("name").asText(),
                    item.path("left").asDouble(),
                    item.path("top").asDouble(),
                    item.path("width").asDouble(),
                    item.path("height").asDouble(),
                    item.path("rotate").asDouble(0),
                    toMap(item.path("style")),
                    toMap(item.path("props"))
            ));
        }
        return nodes;
    }

    private List<AiCopyCandidate> parseCopy(JsonNode candidatesNode) {
        if (!(candidatesNode instanceof ArrayNode array) || array.isEmpty()) {
            throw new IllegalArgumentException("copyCandidates 必须是非空数组");
        }
        if (array.size() > MAX_COPY) {
            throw new IllegalArgumentException("文案候选超过上限 " + MAX_COPY);
        }
        List<AiCopyCandidate> list = new ArrayList<>(array.size());
        for (JsonNode item : array) {
            list.add(new AiCopyCandidate(item.path("text").asText(), item.path("rationale").asText("")));
        }
        return list;
    }

    private void validateNodeGraph(List<AiGeneratedNode> nodes) {
        Set<String> ids = new HashSet<>();
        for (AiGeneratedNode node : nodes) {
            if (!ids.add(node.id())) {
                throw new IllegalArgumentException("存在重复节点 id: " + node.id());
            }
        }
        for (AiGeneratedNode node : nodes) {
            if (node.parentId() != null && !node.parentId().isBlank() && !ids.contains(node.parentId())) {
                throw new IllegalArgumentException("节点 parentId 不存在: " + node.parentId());
            }
            if (Objects.equals(node.id(), node.parentId())) {
                throw new IllegalArgumentException("节点不能以自身为父节点");
            }
        }
        // 环检测：沿 parent 上溯
        for (AiGeneratedNode node : nodes) {
            Set<String> seen = new HashSet<>();
            String cursor = node.parentId();
            while (cursor != null && !cursor.isBlank()) {
                if (!seen.add(cursor)) {
                    throw new IllegalArgumentException("节点层级存在环");
                }
                String current = cursor;
                // 不能 .map(parentId).findFirst()：父节点是根节点时 parentId 为 null，
                // Stream.findFirst 遇 null 元素直接 NPE，任何嵌套节点都会校验失败
                AiGeneratedNode parent = nodes.stream()
                        .filter(n -> n.id().equals(current)).findFirst().orElse(null);
                cursor = parent == null ? null : parent.parentId();
            }
        }
    }

    /** 模型输出属不可信内容：拒绝脚本片段与内联事件属性，避免经页面补丁落库形成存储型 XSS。 */
    private static void rejectUnsafeGeneratedNodes(List<AiGeneratedNode> nodes) {
        for (AiGeneratedNode node : nodes) {
            if (isUnsafe(node.name()) || isUnsafe(node.style()) || isUnsafe(node.props())) {
                throw new IllegalArgumentException("生成内容包含不安全的脚本片段");
            }
        }
    }

    private static boolean isUnsafe(String value) {
        return value != null && UNSAFE_MODEL_CONTENT.matcher(value).find();
    }

    private static boolean isUnsafe(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof String text) {
            return isUnsafe(text);
        }
        if (value instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (isUnsafe(entry.getKey()) || isUnsafe(entry.getValue())) {
                    return true;
                }
            }
            return false;
        }
        if (value instanceof Iterable<?> iterable) {
            for (Object item : iterable) {
                if (isUnsafe(item)) {
                    return true;
                }
            }
            return false;
        }
        return false;
    }

    private static AiUiGenerationMode parseUiMode(String raw, AiUiGenerationMode fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback == null ? AiUiGenerationMode.PAGE : fallback;
        }
        return AiUiGenerationMode.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    }

    private static Map<String, Object> toMap(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull() || !node.isObject()) {
            return Map.of();
        }
        Map<String, Object> map = new LinkedHashMap<>();
        Iterator<Map.Entry<String, JsonNode>> fields = node.properties().iterator();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            JsonNode value = entry.getValue();
            if (value.isNumber()) {
                map.put(entry.getKey(), value.numberValue());
            } else if (value.isBoolean()) {
                map.put(entry.getKey(), value.booleanValue());
            } else if (value.isTextual()) {
                map.put(entry.getKey(), value.asText());
            } else if (value.isNull()) {
                // 跳过 null，保持 Map 可拷贝
            } else if (value.isArray() || value.isObject()) {
                // 保留嵌套结构：propsSchema 的 array/object 校验与结构化 Paint 归一都需要真实 Map/List
                map.put(entry.getKey(), MAPPER.convertValue(value, Object.class));
            } else {
                map.put(entry.getKey(), value.toString());
            }
        }
        return map;
    }

    private static String extractJson(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            throw new IllegalArgumentException("模型未返回内容");
        }
        String trimmed = rawText.trim();
        if (trimmed.startsWith("```")) {
            int firstNl = trimmed.indexOf('\n');
            int lastFence = trimmed.lastIndexOf("```");
            if (firstNl > 0 && lastFence > firstNl) {
                trimmed = trimmed.substring(firstNl + 1, lastFence).trim();
            }
        }
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalArgumentException("模型未返回 JSON 对象");
        }
        return trimmed.substring(start, end + 1);
    }

    private static Long userIdLong(String userId) {
        try {
            return Long.valueOf(userId);
        } catch (Exception e) {
            throw new AiProviderException("当前用户身份格式不正确");
        }
    }

    private static String clip(String value, int max) {
        if (value == null) {
            return "{}";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    private void acquireSlot(String userId, int maxConcurrent) {
        String key = userId == null || userId.isBlank() ? "anonymous" : userId;
        AtomicInteger counter = concurrentByUser.computeIfAbsent(key, k -> new AtomicInteger());
        int current = counter.incrementAndGet();
        if (current > maxConcurrent) {
            counter.decrementAndGet();
            throw new AiProviderException("当前用户并发 AI 任务已达上限");
        }
    }

    private void releaseSlot(String userId) {
        String key = userId == null || userId.isBlank() ? "anonymous" : userId;
        AtomicInteger counter = concurrentByUser.get(key);
        if (counter == null) {
            return;
        }
        int left = counter.decrementAndGet();
        if (left <= 0) {
            concurrentByUser.remove(key, counter);
        }
    }
}
