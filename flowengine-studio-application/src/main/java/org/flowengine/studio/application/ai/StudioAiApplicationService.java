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
import org.flowengine.studio.domain.ai.AiNodeType;
import org.flowengine.studio.domain.ai.AiProvider;
import org.flowengine.studio.domain.ai.AiProviderConfig;
import org.flowengine.studio.domain.ai.AiProviderConfigRepository;
import org.flowengine.studio.domain.ai.AiProviderException;
import org.flowengine.studio.domain.ai.AiProviderRegistry;
import org.flowengine.studio.domain.ai.AiProviderSummary;
import org.flowengine.studio.domain.ai.AiTaskType;
import org.flowengine.studio.domain.ai.AiTextChunk;
import org.flowengine.studio.domain.ai.AiTextRequest;
import org.flowengine.studio.domain.ai.AiUiGenerationMode;
import org.flowengine.studio.domain.ai.AiHttpSupport;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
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

    private final AiProviderConfigRepository configRepository;
    private final AiProviderRegistry providerRegistry;
    private final StudioAiDraftApplicationService studioAiDraftApplicationService;
    private final ConcurrentHashMap<String, AtomicInteger> concurrentByUser = new ConcurrentHashMap<>();

    @Autowired
    public StudioAiApplicationService(AiProviderConfigRepository configRepository,
                                      AiProviderRegistry providerRegistry,
                                      StudioAiDraftApplicationService studioAiDraftApplicationService) {
        this.configRepository = configRepository;
        this.providerRegistry = providerRegistry;
        this.studioAiDraftApplicationService = studioAiDraftApplicationService;
    }

    public List<AiProviderSummary> listAvailable(String tenantId) {
        return configRepository.findEnabled(tenantId).stream()
                .map(c -> new AiProviderSummary(c.id(), c.name(), c.type(), c.model(), true))
                .toList();
    }

    public List<AiProviderConfig> listManageable(String tenantId) {
        return configRepository.findAll(tenantId);
    }

    public AiProviderConfig saveConfig(String tenantId, AiProviderConfig config, boolean replaceApiKey, String operator) {
        return configRepository.save(tenantId, config, replaceApiKey, operator);
    }

    public void deleteConfig(String tenantId, String id) {
        configRepository.delete(tenantId, id);
    }

    public AiProviderConfig setEnabled(String tenantId, String id, boolean enabled, String operator) {
        return configRepository.setEnabled(tenantId, id, enabled, operator);
    }

    public String testConnection(String tenantId, String providerId) {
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

    private AiTextRequest buildTextRequest(AiGenerationRequest request, int configMaxTokens) {
        int maxTokens = Math.min(request.maxOutputTokens(), configMaxTokens);
        String pageContext = clip(request.pageContext(), MAX_CONTEXT_CHARS);
        String selectionContext = clip(request.selectionContext(), MAX_CONTEXT_CHARS / 2);
        if (request.taskType() == AiTaskType.UI_GENERATION) {
            AiUiGenerationMode mode = request.uiMode() == null ? AiUiGenerationMode.PAGE : request.uiMode();
            String system = """
                    你是 Studio 页面结构生成器。只输出 JSON，不要 markdown。
                    输出格式：{"taskType":"UI_GENERATION","uiMode":"%s","nodes":[...]}
                    每个 node 字段：id,type,parentId,name,left,top,width,height,rotate,style,props。
                    type 仅允许：RECT,ELLIPSE,TEXT,BUTTON,INPUT,TEXTAREA,SELECT,IMAGE,ICON,DIVIDER,AVATAR,BADGE,TAG,CARD,TABS,NAV,TABLE,FRAME,GROUP。
                    使用扁平 parentId 表达父子；根节点 parentId 为 null；节点数不超过 %d；坐标与尺寸必须为正有限数。
                    """.formatted(mode.name(), MAX_NODES);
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
                return new AiGenerationResult(taskType, uiMode, nodes, List.of());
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
            AiNodeType type = AiNodeType.valueOf(item.path("type").asText().trim().toUpperCase(Locale.ROOT));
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
        Map<String, Object> map = new HashMap<>();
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
