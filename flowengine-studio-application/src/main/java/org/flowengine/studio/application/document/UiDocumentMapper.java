package org.flowengine.studio.application.document;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.List;

/**
 * STUDIO-AI-03-WP2：UI Document v2 校验 / v1 升级 / v1 兼容保存 / compile↔decompile 往返（Java 版）。
 * <p>
 * 与前端 WP1 document.ts 同口径：
 * 1. v1 {@code {nodes:[...]}}（无 version）→ v2 自动升级（补 version/meta/comments/view/background/guides/
 *    dataSources/variables/events/theme 默认值，nodes 等既有字段深拷贝保留；已是 v2 校验通过后幂等返回）；
 * 2. 非法文档返回结构化错误（code/path/message/severity），不抛异常（Schema 文件加载失败除外）；
 * 3. decompile / toV1Compat 输出旧读取链路可消费的 v1 形态；preserveV2Fields=true 时额外保留
 *    dataSources/theme/meta 可无损 readDocument 还原；
 * 4. compile ↔ decompile 对核心字段深度等价（归一化默认值，空 events/variables 不写）。
 * 20261227-chenweihua
 */
public final class UiDocumentMapper {

    public static final String VERSION = "2.0";
    private static final ObjectMapper PAGE_MAPPER = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    private UiDocumentMapper() {
    }

    /** 校验任意文档（v2 Schema + 语义规则），用于写前校验与工具链。 */
    public static UiDocumentValidationSummary validate(JsonNode doc, UiDocumentValidateOptions options) {
        return UiDocumentValidator.validate(doc, options);
    }

    /**
     * v1 自动升级读取（同时接受已合法 v2 文档并幂等返回）：
     * - 无 version，或 version === 1（历史数字 v1 标记，20261227-chenweihua R1）→ 按 v1 升级；
     * - version === "2.0" → 校验通过后返回深拷贝（幂等，不做任何归一化）；
     * - 其它 version（如 "3.0"、null）→ UNSUPPORTED_VERSION；
     * - 校验失败返回 ok=false 的结构化错误（code/path/message/severity）。
     */
    public static UiDocumentReadResult upgradeDocumentV1(JsonNode raw, UiDocumentValidateOptions options) {
        if (raw == null || !raw.isObject()) {
            UiDocumentIssue error = UiDocumentIssue.error("INVALID_DOCUMENT", "$",
                    "文档必须是 JSON 对象（实际 " + UiDocumentJson.typeName(raw) + "）");
            return UiDocumentReadResult.failure(List.of(error), List.of(), null);
        }
        if (raw.has("version")) {
            JsonNode version = raw.get("version");
            // STUDIO-AI-03-R1：version === 1（数字）视为旧 v1 标记，走 v1 升级；v2 文档不做归一化
            if (isLegacyNumericV1Version(version)) {
                return validateAndWrap(buildV2FromV1(raw), "v1", options);
            }
            if (!(version != null && version.isTextual() && VERSION.equals(version.textValue()))) {
                UiDocumentIssue error = UiDocumentIssue.error("UNSUPPORTED_VERSION", "$.version",
                        "不支持的文档版本: " + UiDocumentJson.jsonText(version)
                                + "（仅支持 \"" + VERSION + "\"，v1 文档应不带 version 字段）");
                return UiDocumentReadResult.failure(List.of(error), List.of(), null);
            }
            return validateAndWrap(raw.deepCopy(), "v2", options);
        }
        return validateAndWrap(buildV2FromV1(raw), "v1", options);
    }

    /** 历史数字 v1 标记：JSON number 且数值等于 1（20261227-chenweihua R1）。 */
    private static boolean isLegacyNumericV1Version(JsonNode version) {
        if (version == null || !version.isNumber()) {
            return false;
        }
        try {
            return version.decimalValue().compareTo(java.math.BigDecimal.ONE) == 0;
        } catch (RuntimeException e) {
            return version.asDouble() == 1.0d;
        }
    }

    /** 读取原始页面内容：接受 JSON 字符串（studio_page.content）或已解析对象。 */
    public static UiDocumentReadResult readDocument(String raw, UiDocumentValidateOptions options) {
        if (raw == null) {
            UiDocumentIssue error = UiDocumentIssue.error("INVALID_DOCUMENT", "$",
                    "文档必须是 JSON 对象（实际 null）");
            return UiDocumentReadResult.failure(List.of(error), List.of(), null);
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            UiDocumentIssue error = UiDocumentIssue.error("INVALID_JSON", "$",
                    "页面内容为空字符串，无法解析为 JSON 文档");
            return UiDocumentReadResult.failure(List.of(error), List.of(), null);
        }
        JsonNode parsed;
        try {
            parsed = PAGE_MAPPER.readTree(text);
        } catch (JsonProcessingException e) {
            String detail = e.getOriginalMessage() == null ? e.getMessage() : e.getOriginalMessage();
            UiDocumentIssue error = UiDocumentIssue.error("INVALID_JSON", "$",
                    "页面内容不是合法 JSON：" + detail);
            return UiDocumentReadResult.failure(List.of(error), List.of(), null);
        }
        return upgradeDocumentV1(parsed, options);
    }

    public static UiDocumentReadResult readDocument(JsonNode raw, UiDocumentValidateOptions options) {
        return upgradeDocumentV1(raw, options);
    }

    /** compile：把 v1 页面内容编译为 v2 文档（与 upgradeDocumentV1 同一实现）。 */
    public static UiDocumentReadResult compile(JsonNode raw, UiDocumentValidateOptions options) {
        return upgradeDocumentV1(raw, options);
    }

    public static UiDocumentReadResult compile(String raw, UiDocumentValidateOptions options) {
        return readDocument(raw, options);
    }

    private static UiDocumentReadResult validateAndWrap(JsonNode doc, String upgradedFrom,
                                                        UiDocumentValidateOptions options) {
        UiDocumentValidationSummary summary = UiDocumentValidator.validate(doc, options);
        if (!summary.ok()) {
            return UiDocumentReadResult.failure(summary.errors(), summary.warnings(), upgradedFrom);
        }
        return UiDocumentReadResult.success(doc, upgradedFrom, summary.warnings(), summary.issues());
    }

    /**
     * v1 页面内容 → v2 文档形状（不修改入参；字段深拷贝原样保留，缺失默认值补齐，仅做 v1 历史形态归一化）。
     * STUDIO-AI-03-R1：归一化仅作用于 v1 路径（无 version 或 version === 1），v2 文档不经过本方法。
     * 20261227-chenweihua
     */
    private static ObjectNode buildV2FromV1(JsonNode raw) {
        ObjectNode doc = UiDocumentJson.MAPPER.createObjectNode();
        doc.put("version", VERSION);
        if (raw.has("meta")) {
            doc.set("meta", raw.get("meta").deepCopy());
        } else {
            ObjectNode meta = UiDocumentJson.MAPPER.createObjectNode();
            meta.put("source", "v1-upgrade");
            doc.set("meta", meta);
        }
        // nodes 缺失/非数组时保留原值（缺失放 null），由 Schema 在 $.nodes 报错（不静默补空数组）
        if (raw.has("nodes")) {
            doc.set("nodes", normalizeV1Nodes(raw.get("nodes")));
        } else {
            doc.set("nodes", NullNode.instance);
        }
        doc.set("comments", raw.has("comments")
                ? raw.get("comments").deepCopy() : UiDocumentJson.MAPPER.createArrayNode());
        doc.set("view", raw.has("view") ? raw.get("view").deepCopy() : defaultView());
        doc.set("background", raw.has("background")
                ? normalizeV1Background(raw.get("background")) : NullNode.instance);
        doc.set("guides", raw.has("guides")
                ? normalizeV1Guides(raw.get("guides")) : UiDocumentJson.MAPPER.createArrayNode());
        doc.set("dataSources", raw.has("dataSources")
                ? raw.get("dataSources").deepCopy() : UiDocumentJson.MAPPER.createArrayNode());
        doc.set("variables", raw.has("variables")
                ? raw.get("variables").deepCopy() : UiDocumentJson.MAPPER.createArrayNode());
        doc.set("events", raw.has("events")
                ? raw.get("events").deepCopy() : UiDocumentJson.MAPPER.createArrayNode());
        doc.set("theme", raw.has("theme")
                ? UiDocumentTheme.normalizeTheme(raw.get("theme")) : UiDocumentTheme.createDefaultTheme());
        if (raw.has("preview")) {
            doc.set("preview", normalizeV1Preview(raw.get("preview")));
        }
        if (raw.has("workspaceBackground")) {
            doc.set("workspaceBackground", raw.get("workspaceBackground").deepCopy());
        }
        if (raw.has("breakpoints")) {
            JsonNode breakpoints = raw.get("breakpoints");
            // R1：v1 根 breakpoints 为空数组 [] 时归一化为省略（与 decompile 空数组不写约定一致，保证往返等价）
            if (!(breakpoints.isArray() && breakpoints.size() == 0)) {
                doc.set("breakpoints", breakpoints.deepCopy());
            }
        }
        // 根 activeBreakpointId 为 null 时删除该键（不输出）；非 null 原样保留
        if (raw.has("activeBreakpointId") && !raw.get("activeBreakpointId").isNull()) {
            doc.set("activeBreakpointId", raw.get("activeBreakpointId").deepCopy());
        }
        return doc;
    }

    /** 节点 groupId 缺失（键不存在）→ 补 null；已有值不动；递归处理历史嵌套 children（20261227-chenweihua R1）。 */
    private static JsonNode normalizeV1Nodes(JsonNode nodes) {
        JsonNode cloned = nodes.deepCopy();
        fillMissingNodeGroupIds(cloned);
        return cloned;
    }

    private static void fillMissingNodeGroupIds(JsonNode node) {
        if (node == null) {
            return;
        }
        if (node.isArray()) {
            for (JsonNode item : node) {
                fillMissingNodeGroupIds(item);
            }
            return;
        }
        if (!node.isObject()) {
            return;
        }
        ObjectNode obj = (ObjectNode) node;
        if (!obj.has("groupId")) {
            obj.putNull("groupId");
        }
        JsonNode children = obj.get("children");
        if (children != null && children.isArray()) {
            fillMissingNodeGroupIds(children);
        }
    }

    /** 根 background：历史 CSS 颜色字符串 → { type:'solid', color }；null 原样；其它原样交 Schema（R1）。 */
    private static JsonNode normalizeV1Background(JsonNode raw) {
        if (raw == null || raw.isNull()) {
            return NullNode.instance;
        }
        if (raw.isTextual()) {
            ObjectNode background = UiDocumentJson.MAPPER.createObjectNode();
            background.put("type", "solid");
            background.put("color", raw.textValue());
            return background;
        }
        return raw.deepCopy();
    }

    /** 根 guides：空纯对象 {} → []；数组/非空对象/其它值原样保留交 Schema 校验（R1）。 */
    private static JsonNode normalizeV1Guides(JsonNode raw) {
        if (raw != null && raw.isObject() && raw.size() == 0) {
            return UiDocumentJson.MAPPER.createArrayNode();
        }
        return raw.deepCopy();
    }

    /** 根 preview：纯对象缺 contentMode 补 "page"、layout "center" → "centered"；其它字段原样保留（R1）。 */
    private static JsonNode normalizeV1Preview(JsonNode raw) {
        JsonNode cloned = raw.deepCopy();
        if (!cloned.isObject()) {
            return cloned;
        }
        ObjectNode obj = (ObjectNode) cloned;
        if (!obj.has("contentMode")) {
            obj.put("contentMode", "page");
        }
        JsonNode layout = obj.get("layout");
        if (layout != null && layout.isTextual() && "center".equals(layout.textValue())) {
            obj.put("layout", "centered");
        }
        return obj;
    }

    private static ObjectNode defaultView() {
        ObjectNode view = UiDocumentJson.MAPPER.createObjectNode();
        view.put("x", 0);
        view.put("y", 0);
        view.put("zoom", 1);
        return view;
    }

    /**
     * decompile / toV1Compat：v2 文档 → 旧读取链路可消费的 v1 形态。
     * - 始终输出 nodes/comments/view/background/guides（缺失补默认值），保留既有可选 PageContent 字段；
     * - events/variables 非空时写入（空数组省略）；
     * - preserveV2Fields=true 时额外写入 dataSources/theme/meta；
     * - 默认 false：dataSources/theme 按约定降级丢弃（不写入旧内容）。
     */
    public static ObjectNode decompile(JsonNode doc, boolean preserveV2Fields) {
        ObjectNode out = UiDocumentJson.MAPPER.createObjectNode();
        JsonNode nodes = doc == null ? null : doc.get("nodes");
        out.set("nodes", nodes != null && nodes.isArray()
                ? nodes.deepCopy() : UiDocumentJson.MAPPER.createArrayNode());
        JsonNode comments = doc == null ? null : doc.get("comments");
        out.set("comments", comments != null && comments.isArray()
                ? comments.deepCopy() : UiDocumentJson.MAPPER.createArrayNode());
        JsonNode view = doc == null ? null : doc.get("view");
        out.set("view", view != null && !view.isNull() ? view.deepCopy() : defaultView());
        JsonNode background = doc == null ? null : doc.get("background");
        out.set("background", doc != null && doc.has("background") && background != null
                ? background.deepCopy() : NullNode.instance);
        JsonNode guides = doc == null ? null : doc.get("guides");
        out.set("guides", guides != null && guides.isArray()
                ? guides.deepCopy() : UiDocumentJson.MAPPER.createArrayNode());
        JsonNode events = doc == null ? null : doc.get("events");
        if (events != null && events.isArray() && events.size() > 0) {
            out.set("events", events.deepCopy());
        }
        JsonNode variables = doc == null ? null : doc.get("variables");
        if (variables != null && variables.isArray() && variables.size() > 0) {
            out.set("variables", variables.deepCopy());
        }
        if (doc != null && doc.has("preview")) {
            out.set("preview", doc.get("preview").deepCopy());
        }
        if (doc != null && doc.has("workspaceBackground")) {
            out.set("workspaceBackground", doc.get("workspaceBackground").deepCopy());
        }
        JsonNode breakpoints = doc == null ? null : doc.get("breakpoints");
        if (breakpoints != null && breakpoints.isArray() && breakpoints.size() > 0) {
            out.set("breakpoints", breakpoints.deepCopy());
        }
        if (doc != null && doc.has("activeBreakpointId")) {
            out.set("activeBreakpointId", doc.get("activeBreakpointId").deepCopy());
        }
        if (preserveV2Fields) {
            JsonNode dataSources = doc == null ? null : doc.get("dataSources");
            out.set("dataSources", dataSources != null && dataSources.isArray()
                    ? dataSources.deepCopy() : UiDocumentJson.MAPPER.createArrayNode());
            JsonNode theme = doc == null ? null : doc.get("theme");
            out.set("theme", theme != null && !theme.isNull()
                    ? theme.deepCopy() : UiDocumentTheme.createDefaultTheme());
            if (doc != null && doc.has("meta")) {
                out.set("meta", doc.get("meta").deepCopy());
            }
        }
        return out;
    }

    public static ObjectNode toV1Compat(JsonNode doc, boolean preserveV2Fields) {
        return decompile(doc, preserveV2Fields);
    }

    /** 保存兼容写入：写前校验 v2 文档，成功则返回 v1 兼容 JSON 字符串。 */
    public static String writeDocument(JsonNode doc, boolean preserveV2Fields, UiDocumentValidateOptions options) {
        UiDocumentValidationSummary summary = UiDocumentValidator.validate(doc, options);
        if (!summary.ok()) {
            throw new UiDocumentValidationException(summary.errors());
        }
        return serializeV1Compat(doc, preserveV2Fields);
    }

    /** 写入 v2 原生 JSON 字符串（写前校验同上）。 */
    public static String writeDocumentV2(JsonNode doc, UiDocumentValidateOptions options) {
        UiDocumentValidationSummary summary = UiDocumentValidator.validate(doc, options);
        if (!summary.ok()) {
            throw new UiDocumentValidationException(summary.errors());
        }
        return serializeV2(doc);
    }

    /** v1 兼容输出序列化（不校验，供内部热路径/回放使用）。 */
    public static String serializeV1Compat(JsonNode doc, boolean preserveV2Fields) {
        return writeJson(decompile(doc, preserveV2Fields));
    }

    /** v2 原生序列化（不校验）。 */
    public static String serializeV2(JsonNode doc) {
        return writeJson(doc);
    }

    private static String writeJson(JsonNode node) {
        try {
            return UiDocumentJson.MAPPER.writeValueAsString(node);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("JSON 序列化失败", e);
        }
    }
}
