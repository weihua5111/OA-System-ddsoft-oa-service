package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import org.flowengine.studio.domain.ai.AiGeneratedNode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 模型原始输出解析：
 * <ul>
 *   <li>既有单页格式 {@code {"nodes":[...]}}（兼容 AI-08 及更早）；</li>
 *   <li>20261227-chenweihua STUDIO-AI-09 批量模块格式
 *       {@code {"pages":[{"key","name","role","nodes":[...]}],"events":[{"from","nodeId","trigger","to"}]}}。</li>
 * </ul>
 * 解析失败、节点非法、引用图非法、不安全脚本片段都归一为结构化校验问题（可进入修复轮）。
 */
public final class GenerationOutputParser {

    public static final int MAX_NODES = 80;
    public static final int MAX_PAGES = 20;
    public static final int MAX_EVENTS = 100;
    private static final ObjectMapper MAPPER = new ObjectMapper();
    /** 模型输出属不可信内容：拒绝脚本片段与内联事件属性，避免经草稿/页面补丁形成存储型 XSS。 */
    private static final Pattern UNSAFE_CONTENT = Pattern.compile(
            "(?is)<\\s*script\\b|javascript\\s*:|\\son[a-z]+\\s*=");
    /** 结构化 props 中的事件处理器键（如 onclick/onerror）：不经 HTML 拼接也要拒绝。 */
    private static final Pattern EVENT_HANDLER_KEY = Pattern.compile(
            "(?i)^on(?:click|dblclick|change|input|submit|reset|focus|blur|load|error|unload"
                    + "|mouse[a-z]+|key[a-z]+|touch[a-z]+|drag[a-z]*|drop|scroll|wheel|contextmenu"
                    + "|animation[a-z]+|transition[a-z]+|pointer[a-z]+|copy|cut|paste|select|toggle|close)$");

    private GenerationOutputParser() {
    }

    /**
     * 20261227-chenweihua STUDIO-AI-09：批量模块中的单页解析结果。
     * STUDIO-AI-12：附带该页解析出的数据/事件扩展原始载荷（无扩展时为 {@link GenerationProtocolPayload#EMPTY}）。
     */
    public record ParsedPage(String key, String name, String role, List<AiGeneratedNode> nodes,
                             GenerationProtocolPayload payload) {
        public ParsedPage {
            nodes = nodes == null ? List.of() : List.copyOf(nodes);
            payload = payload == null ? GenerationProtocolPayload.EMPTY : payload;
        }

        public ParsedPage(String key, String name, String role, List<AiGeneratedNode> nodes) {
            this(key, name, role, nodes, GenerationProtocolPayload.EMPTY);
        }
    }

    /** 20261227-chenweihua STUDIO-AI-09：页面跳转事件解析结果（from/to 为页面 key）。 */
    public record ParsedEvent(String from, String nodeId, String trigger, String to) {
    }

    public record ParseResult(List<AiGeneratedNode> nodes, List<GenerationValidationIssue> issues,
                              List<ParsedPage> pages, List<ParsedEvent> events) {
        public ParseResult {
            nodes = nodes == null ? List.of() : List.copyOf(nodes);
            issues = issues == null ? List.of() : List.copyOf(issues);
            pages = pages == null ? List.of() : List.copyOf(pages);
            events = events == null ? List.of() : List.copyOf(events);
        }

        /** 兼容既有单参/双参构造（单页无事件）。 */
        public ParseResult(List<AiGeneratedNode> nodes, List<GenerationValidationIssue> issues) {
            this(nodes, issues, List.of(), List.of());
        }

        public boolean ok() {
            return issues.isEmpty() && !nodes.isEmpty();
        }

        public boolean multiPage() {
            return pages.size() > 1;
        }
    }

    public static ParseResult parse(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return fail(GenerationValidationIssue.of("$", "EMPTY_OUTPUT", "模型未返回内容"));
        }
        String json = extractJson(rawText);
        JsonNode root;
        try {
            root = MAPPER.readTree(json);
        } catch (Exception e) {
            return fail(GenerationValidationIssue.of("$", "INVALID_JSON",
                    "模型输出不是合法 JSON", "只输出 JSON 对象，不要 markdown 围栏或解释文本"));
        }
        if (root == null || !root.isObject()) {
            return fail(GenerationValidationIssue.of("$", "INVALID_JSON", "模型输出必须是 JSON 对象"));
        }
        JsonNode pagesNode = root.path("pages");
        if (pagesNode instanceof ArrayNode pagesArray && !pagesArray.isEmpty()) {
            return parsePages(root, pagesArray);
        }
        JsonNode nodesNode = root.path("nodes");
        if (!(nodesNode instanceof ArrayNode array) || array.isEmpty()) {
            return fail(GenerationValidationIssue.of("$.nodes", "EMPTY_NODES",
                    "nodes 必须是非空数组", "输出 {\"nodes\":[...]} 且至少包含 1 个节点"));
        }
        if (array.size() > MAX_NODES) {
            return fail(GenerationValidationIssue.of("$.nodes", "TOO_MANY_NODES",
                    "节点数超过上限 " + MAX_NODES, "最多输出 " + MAX_NODES + " 个节点"));
        }
        NodeListResult parsed = parseNodeArray(array, "nodes");
        if (parsed.issue() != null) {
            return fail(parsed.issue());
        }
        List<AiGeneratedNode> nodes = parsed.nodes();
        List<GenerationValidationIssue> graphIssues = validateGraph(nodes);
        if (!graphIssues.isEmpty()) {
            return new ParseResult(nodes, graphIssues);
        }
        for (int i = 0; i < nodes.size(); i++) {
            AiGeneratedNode node = nodes.get(i);
            if (isUnsafe(node.name()) || isUnsafe(node.style()) || isUnsafe(node.props())) {
                return fail(GenerationValidationIssue.of("nodes[" + i + "]", "UNSAFE_CONTENT",
                        "生成内容包含不安全的脚本片段", "禁止输出 HTML、脚本、事件属性或 javascript: 内容"));
            }
        }
        GenerationValidationIssue protocolUnsafe = unsafeProtocolIssue(root, "$", true);
        if (protocolUnsafe != null) {
            return fail(protocolUnsafe);
        }
        GenerationProtocolPayload payload = extractPayload(root, parsed.extras());
        List<ParsedPage> pages = List.of(new ParsedPage("main", "页面 1", "page", nodes, payload));
        return new ParseResult(nodes, List.of(), pages, List.of());
    }

    private static ParseResult parsePages(JsonNode root, ArrayNode pagesArray) {
        if (pagesArray.size() > MAX_PAGES) {
            return fail(GenerationValidationIssue.of("$.pages", "TOO_MANY_PAGES",
                    "页面数超过上限 " + MAX_PAGES, "最多输出 " + MAX_PAGES + " 个页面"));
        }
        GenerationValidationIssue rootProtocolUnsafe = unsafeProtocolIssue(root, "$", false);
        if (rootProtocolUnsafe != null) {
            return fail(rootProtocolUnsafe);
        }
        JsonNode rootDataSources = presentOrNull(root.get("dataSources"));
        JsonNode rootVariables = presentOrNull(root.get("variables"));
        Set<String> pageKeys = new LinkedHashSet<>();
        List<ParsedPage> pages = new ArrayList<>(pagesArray.size());
        List<AiGeneratedNode> allNodes = new ArrayList<>();
        for (int p = 0; p < pagesArray.size(); p++) {
            JsonNode pageNode = pagesArray.get(p);
            String prefix = "pages[" + p + "]";
            if (pageNode == null || !pageNode.isObject()) {
                return fail(GenerationValidationIssue.of(prefix, "INVALID_PAGE", "页面必须是 JSON 对象"));
            }
            String key = pageNode.path("key").asText("").trim();
            if (key.isEmpty()) {
                key = "page_" + (p + 1);
            }
            if (key.length() > 64 || isUnsafe(key)) {
                return fail(GenerationValidationIssue.of(prefix + ".key", "INVALID_PAGE",
                        "页面 key 非法或包含不安全内容"));
            }
            if (!pageKeys.add(key)) {
                return fail(GenerationValidationIssue.of(prefix + ".key", "DUPLICATE_PAGE_KEY",
                        "页面 key 重复: " + key, "每个页面 key 必须唯一"));
            }
            JsonNode nodesNode = pageNode.path("nodes");
            if (!(nodesNode instanceof ArrayNode array) || array.isEmpty()) {
                return fail(GenerationValidationIssue.of(prefix + ".nodes", "EMPTY_NODES",
                        "每个页面都必须包含非空 nodes 数组", "输出 {\"pages\":[{\"key\":...,\"nodes\":[...]}]}"));
            }
            if (array.size() > MAX_NODES) {
                return fail(GenerationValidationIssue.of(prefix + ".nodes", "TOO_MANY_NODES",
                        "页面节点数超过上限 " + MAX_NODES, "每个页面最多输出 " + MAX_NODES + " 个节点"));
            }
            NodeListResult parsed = parseNodeArray(array, prefix + ".nodes");
            if (parsed.issue() != null) {
                return fail(parsed.issue());
            }
            List<AiGeneratedNode> nodes = parsed.nodes();
            List<GenerationValidationIssue> graphIssues = validateGraph(nodes, prefix + ".nodes");
            if (!graphIssues.isEmpty()) {
                return new ParseResult(allNodes, graphIssues, pages, List.of());
            }
            for (int i = 0; i < nodes.size(); i++) {
                AiGeneratedNode node = nodes.get(i);
                if (isUnsafe(node.name()) || isUnsafe(node.style()) || isUnsafe(node.props())) {
                    return fail(GenerationValidationIssue.of(prefix + ".nodes[" + i + "]", "UNSAFE_CONTENT",
                            "生成内容包含不安全的脚本片段", "禁止输出 HTML、脚本、事件属性或 javascript: 内容"));
                }
            }
            GenerationValidationIssue pageProtocolUnsafe = unsafeProtocolIssue(pageNode, prefix, true);
            if (pageProtocolUnsafe != null) {
                return fail(pageProtocolUnsafe);
            }
            String name = pageNode.path("name").asText("").trim();
            if (name.isEmpty()) {
                name = key;
            }
            String role = pageNode.path("role").asText("").trim();
            if (role.isEmpty()) {
                role = "page";
            }
            JsonNode pageDataSources = presentOrNull(pageNode.get("dataSources"));
            JsonNode pageVariables = presentOrNull(pageNode.get("variables"));
            GenerationProtocolPayload pagePayload = new GenerationProtocolPayload(
                    pageDataSources != null ? pageDataSources : rootDataSources,
                    pageVariables != null ? pageVariables : rootVariables,
                    presentOrNull(pageNode.get("events")),
                    parsed.extras());
            pages.add(new ParsedPage(key, name, role, nodes, pagePayload));
            allNodes.addAll(nodes);
        }
        List<ParsedEvent> events = new ArrayList<>();
        JsonNode eventsNode = root.path("events");
        if (eventsNode instanceof ArrayNode eventsArray) {
            if (eventsArray.size() > MAX_EVENTS) {
                return fail(GenerationValidationIssue.of("$.events", "TOO_MANY_EVENTS",
                        "页面跳转事件超过上限 " + MAX_EVENTS));
            }
            for (int e = 0; e < eventsArray.size(); e++) {
                JsonNode item = eventsArray.get(e);
                String prefix = "events[" + e + "]";
                if (item == null || !item.isObject()) {
                    return fail(GenerationValidationIssue.of(prefix, "INVALID_EVENT", "事件必须是 JSON 对象"));
                }
                String from = item.path("from").asText("").trim();
                String to = item.path("to").asText("").trim();
                if (from.isEmpty() || !pageKeys.contains(from)) {
                    return fail(GenerationValidationIssue.of(prefix + ".from", "EVENT_TARGET_INVALID",
                            "事件来源页面不存在: " + from, "from 必须是 pages 中已声明的页面 key"));
                }
                if (to.isEmpty() || !pageKeys.contains(to)) {
                    return fail(GenerationValidationIssue.of(prefix + ".to", "EVENT_TARGET_INVALID",
                            "事件目标页面不存在: " + to, "to 必须是 pages 中已声明的页面 key"));
                }
                String nodeId = item.path("nodeId").asText("").trim();
                String trigger = item.path("trigger").asText("").trim();
                if (trigger.isEmpty()) {
                    trigger = "click";
                }
                if (nodeId.length() > 64 || trigger.length() > 32
                        || isUnsafe(nodeId) || isUnsafe(trigger)) {
                    return fail(GenerationValidationIssue.of(prefix, "INVALID_EVENT", "事件字段非法或包含不安全内容"));
                }
                events.add(new ParsedEvent(from, nodeId, trigger, to));
            }
        }
        return new ParseResult(allNodes, List.of(), pages, events);
    }

    private static NodeListResult parseNodeArray(ArrayNode array, String pathPrefix) {
        List<AiGeneratedNode> nodes = new ArrayList<>(array.size());
        Map<String, GenerationProtocolPayload.NodeExtras> extras = new LinkedHashMap<>();
        for (int i = 0; i < array.size(); i++) {
            JsonNode item = array.get(i);
            if (item == null || !item.isObject()) {
                return new NodeListResult(nodes, extras, GenerationValidationIssue.of(pathPrefix + "[" + i + "]",
                        "INVALID_NODE", "节点必须是 JSON 对象"));
            }
            try {
                AiGeneratedNode node = toNode(item);
                GenerationProtocolPayload.NodeExtras nodeExtras = extractNodeExtras(item);
                if (nodeExtras.hasAny()) {
                    // 20261227-chenweihua STUDIO-AI-12：节点扩展字段先做原始安全扫描（不静默丢弃恶意值）
                    for (String field : List.of("fieldValidation", "condition", "repeat", "events")) {
                        JsonNode value = item.get(field);
                        if (isUnsafeJson(value)) {
                            return new NodeListResult(nodes, extras,
                                    GenerationValidationIssue.of(pathPrefix + "[" + i + "]." + field,
                                            "UNSAFE_CONTENT", "生成内容包含不安全的脚本片段",
                                            "禁止输出 HTML、脚本、事件属性或 javascript: 内容"));
                        }
                    }
                    extras.put(node.id(), nodeExtras);
                }
                nodes.add(node);
            } catch (RuntimeException e) {
                return new NodeListResult(nodes, extras, GenerationValidationIssue.of(pathPrefix + "[" + i + "]",
                        "INVALID_NODE", GenerationSanitizer.sanitizeMessage(e.getMessage()),
                        "节点需包含 id/type/name 与正数 width/height，style/props 必须是对象"));
            }
        }
        return new NodeListResult(nodes, extras, null);
    }

    /** 20261227-chenweihua STUDIO-AI-12：节点级数据/事件扩展（原始 JSON，待协议校验）。 */
    private static GenerationProtocolPayload.NodeExtras extractNodeExtras(JsonNode item) {
        return new GenerationProtocolPayload.NodeExtras(
                presentOrNull(item.get("fieldValidation")),
                presentOrNull(item.get("condition")),
                presentOrNull(item.get("repeat")),
                presentOrNull(item.get("events")));
    }

    private static GenerationProtocolPayload extractPayload(JsonNode container,
                                                            Map<String, GenerationProtocolPayload.NodeExtras> extras) {
        return new GenerationProtocolPayload(
                presentOrNull(container.get("dataSources")),
                presentOrNull(container.get("variables")),
                presentOrNull(container.get("events")),
                extras == null ? Map.of() : extras);
    }

    private static JsonNode presentOrNull(JsonNode node) {
        return node == null || node.isNull() || node.isMissingNode() ? null : node;
    }

    /** 数据/事件协议字段安全扫描：命中脚本/事件属性/动态函数即拒绝 UNSAFE_CONTENT（不静默剥离）。 */
    private static GenerationValidationIssue unsafeProtocolIssue(JsonNode container, String prefix,
                                                                boolean includeEvents) {
        List<String> fields = includeEvents
                ? List.of("dataSources", "variables", "events")
                : List.of("dataSources", "variables");
        for (String field : fields) {
            JsonNode value = container.get(field);
            if (isUnsafeJson(value)) {
                return GenerationValidationIssue.of(prefix + "." + field, "UNSAFE_CONTENT",
                        "生成内容包含不安全的脚本片段",
                        "禁止输出 HTML、脚本、事件属性或 javascript: 内容");
            }
        }
        return null;
    }

    private static boolean isUnsafeJson(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return false;
        }
        if (node.isTextual()) {
            return isUnsafe(node.textValue());
        }
        if (node.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                String key = entry.getKey();
                if (key != null && EVENT_HANDLER_KEY.matcher(key.trim()).matches()) {
                    return true;
                }
                if (isUnsafe(key) || isUnsafeJson(entry.getValue())) {
                    return true;
                }
            }
            return false;
        }
        if (node.isArray()) {
            for (JsonNode item : node) {
                if (isUnsafeJson(item)) {
                    return true;
                }
            }
        }
        return false;
    }

    static String extractJson(String rawText) {
        String trimmed = rawText.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("(?is)^```(?:json)?\\s*", "")
                    .replaceFirst("(?is)\\s*```$", "");
        }
        int first = trimmed.indexOf('{');
        int last = trimmed.lastIndexOf('}');
        if (first >= 0 && last > first) {
            return trimmed.substring(first, last + 1);
        }
        return trimmed;
    }

    private static AiGeneratedNode toNode(JsonNode item) {
        String id = item.path("id").asText("").trim();
        String type = item.path("type").asText("").trim();
        String parentId = item.has("parentId") && !item.get("parentId").isNull()
                ? item.path("parentId").asText(null) : null;
        String name = item.path("name").asText("").trim();
        return new AiGeneratedNode(
                id,
                type,
                parentId,
                name,
                number(item, "left", 0d),
                number(item, "top", 0d),
                number(item, "width", 0d),
                number(item, "height", 0d),
                number(item, "rotate", 0d),
                toMap(item.path("style")),
                toMap(item.path("props"))
        );
    }

    private static double number(JsonNode item, String field, double fallback) {
        JsonNode value = item.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return fallback;
        }
        if (!value.isNumber()) {
            throw new IllegalArgumentException("字段 " + field + " 必须为数字");
        }
        return value.asDouble();
    }

    private static Map<String, Object> toMap(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return Map.of();
        }
        if (!node.isObject()) {
            throw new IllegalArgumentException("style/props 必须是 JSON 对象");
        }
        Map<String, Object> map = new LinkedHashMap<>();
        Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            map.put(entry.getKey(), MAPPER.convertValue(entry.getValue(), Object.class));
        }
        return map;
    }

    private static List<GenerationValidationIssue> validateGraph(List<AiGeneratedNode> nodes) {
        return validateGraph(nodes, "nodes");
    }

    private static List<GenerationValidationIssue> validateGraph(List<AiGeneratedNode> nodes, String pathPrefix) {
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < nodes.size(); i++) {
            AiGeneratedNode node = nodes.get(i);
            if (!ids.add(node.id())) {
                return List.of(GenerationValidationIssue.of(pathPrefix + "[" + i + "].id", "NODE_GRAPH_INVALID",
                        "存在重复节点 id: " + node.id(), "每个节点 id 必须唯一"));
            }
        }
        for (int i = 0; i < nodes.size(); i++) {
            AiGeneratedNode node = nodes.get(i);
            if (node.parentId() != null && !node.parentId().isBlank() && !ids.contains(node.parentId())) {
                return List.of(GenerationValidationIssue.of(pathPrefix + "[" + i + "].parentId", "NODE_GRAPH_INVALID",
                        "节点 parentId 不存在: " + node.parentId(), "parentId 必须指向同一批输出中的其他节点"));
            }
            if (Objects.equals(node.id(), node.parentId())) {
                return List.of(GenerationValidationIssue.of(pathPrefix + "[" + i + "].parentId", "NODE_GRAPH_INVALID",
                        "节点不能以自身为父节点"));
            }
        }
        for (int i = 0; i < nodes.size(); i++) {
            Set<String> seen = new HashSet<>();
            String cursor = nodes.get(i).parentId();
            while (cursor != null && !cursor.isBlank()) {
                if (!seen.add(cursor)) {
                    return List.of(GenerationValidationIssue.of(pathPrefix + "[" + i + "].parentId", "NODE_GRAPH_INVALID",
                            "节点层级存在环"));
                }
                String current = cursor;
                AiGeneratedNode parent = nodes.stream().filter(n -> n.id().equals(current)).findFirst().orElse(null);
                cursor = parent == null ? null : parent.parentId();
            }
        }
        return List.of();
    }

    private static boolean isUnsafe(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof String text) {
            return UNSAFE_CONTENT.matcher(text).find();
        }
        if (value instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() instanceof String key && EVENT_HANDLER_KEY.matcher(key.trim()).matches()) {
                    return true;
                }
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

    private static ParseResult fail(GenerationValidationIssue issue) {
        return new ParseResult(List.of(), List.of(issue));
    }

    private record NodeListResult(List<AiGeneratedNode> nodes,
                                  Map<String, GenerationProtocolPayload.NodeExtras> extras,
                                  GenerationValidationIssue issue) {
    }
}
