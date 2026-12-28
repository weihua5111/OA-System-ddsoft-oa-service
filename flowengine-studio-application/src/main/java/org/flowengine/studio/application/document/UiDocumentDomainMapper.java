package org.flowengine.studio.application.document;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * STUDIO-AI-03-WP2：v2 顶层域 ↔ 既有存储实体映射（与前端 WP1 mapping.ts 同口径，不新造平行存储）。
 * <p>
 * - variables ↔ studio_variable 行（global 的 pageId=null；local 映射时降级为 page；布尔写 'true'/'false'）；
 * - events ↔ studio_event 行（页面事件 scope='page' nodeId=''；节点事件 scope='component' nodeId=节点 id；
 *   children 递归；actions 序列化 JSON 文本；enabled '1'/'0'）；
 * - dataSources ↔ libraryJson.dataSources（同构直存；空数组移除键）；
 * - theme 引用既有 libraryJson.tokens / textStyles（解析辅助见 UiDocumentTheme）。
 * 20261227-chenweihua
 */
public final class UiDocumentDomainMapper {

    private static final Set<String> VARIABLE_TYPES = Set.of("text", "number", "boolean", "color");

    private UiDocumentDomainMapper() {
    }

    /** 变量行映射上下文（对应前端 StudioRecordContext）。 */
    public record VariableRecordContext(
            String projectId, String pageId, String id, Integer sortNo, Integer revision) {

        public static VariableRecordContext of(String projectId, String pageId) {
            return new VariableRecordContext(projectId, pageId, null, null, null);
        }
    }

    /** 事件行映射上下文（对应前端 StudioEventRecordContext）。 */
    public record EventRecordContext(
            String projectId, String pageId, String nodeId, String scope,
            String id, Integer sortNo, Integer revision) {

        public static EventRecordContext of(String projectId, String pageId) {
            return new EventRecordContext(projectId, pageId, null, null, null, null, null);
        }
    }

    /** VariableDef.defaultValue → studio_variable.value 文本（布尔写 'true'/'false'，与 persistBridge 一致）。 */
    public static String stringifyVariableValue(JsonNode value) {
        if (value == null || value.isMissingNode() || value.isNull()) {
            return "";
        }
        if (value.isBoolean()) {
            return value.booleanValue() ? "true" : "false";
        }
        if (value.isNumber()) {
            return UiDocumentJson.jsNumberToString(value.doubleValue());
        }
        if (value.isTextual()) {
            return value.textValue();
        }
        return UiDocumentJson.jsonText(value);
    }

    /** studio_variable.value 文本 → VariableDef.defaultValue（与 persistBridge.parseDefaultValue 一致）。 */
    public static JsonNode parseVariableValue(String raw, String valueType) {
        if ("number".equals(valueType)) {
            Double parsed = parseJsNumber(raw);
            return UiDocumentJson.numberNode(parsed == null ? 0d : parsed);
        }
        if ("boolean".equals(valueType)) {
            boolean flag = "true".equals(raw) || "1".equals(raw);
            return UiDocumentJson.MAPPER.getNodeFactory().booleanNode(flag);
        }
        return UiDocumentJson.MAPPER.getNodeFactory().textNode(raw == null ? "" : raw);
    }

    /** 近似 JS Number(raw)：空串/null/空白 → 0，0x 十六进制支持，非法/非有限 → null。 */
    private static Double parseJsNumber(String raw) {
        if (raw == null) {
            return 0d;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return 0d;
        }
        try {
            if (trimmed.startsWith("0x") || trimmed.startsWith("0X")
                    || trimmed.startsWith("-0x") || trimmed.startsWith("-0X")) {
                boolean negative = trimmed.startsWith("-");
                String body = negative ? trimmed.substring(1) : trimmed;
                long hex = Long.parseLong(body.substring(2), 16);
                return negative ? (double) -hex : (double) hex;
            }
            double value = Double.parseDouble(trimmed);
            return Double.isFinite(value) ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** v2 VariableDef → studio_variable 行。 */
    public static StudioVariableRow variableDefToStudioRecord(JsonNode variable, VariableRecordContext ctx) {
        JsonNode v = variable == null ? UiDocumentJson.MAPPER.createObjectNode() : variable;
        String rawScope = textOrNull(v.get("scope"));
        String scope = "global".equals(rawScope) ? "global" : "page";
        String id = ctx != null && ctx.id() != null ? ctx.id() : textOrNull(v.get("id"));
        String projectId = ctx != null && ctx.projectId() != null ? ctx.projectId() : "";
        String pageId = "global".equals(scope) ? null : (ctx != null ? ctx.pageId() : null);
        String name = textOrNull(v.get("name"));
        String value = stringifyVariableValue(v.get("defaultValue"));
        String valueType = textOrNull(v.get("type"));
        int sortNo = ctx != null && ctx.sortNo() != null ? ctx.sortNo() : 0;
        int revision = ctx != null && ctx.revision() != null ? ctx.revision() : 0;
        return new StudioVariableRow(id, projectId, pageId, scope, name, value, valueType, sortNo, revision);
    }

    /** studio_variable 行 → v2 VariableDef（与 persistBridge.recordToVariable 等价，非法 type 回落 text）。 */
    public static ObjectNode studioRecordToVariableDef(StudioVariableRow row) {
        String type = row.valueType() != null && VARIABLE_TYPES.contains(row.valueType()) ? row.valueType() : "text";
        String scope = "global".equals(row.scope()) ? "global" : "page";
        ObjectNode out = UiDocumentJson.MAPPER.createObjectNode();
        out.put("id", row.id());
        out.put("name", row.name());
        out.put("type", type);
        out.put("scope", scope);
        out.set("defaultValue", parseVariableValue(row.value(), type));
        return out;
    }

    /** 文档内全部变量（含 global/page/local）→ studio_variable 行列表。 */
    public static List<StudioVariableRow> documentVariablesToStudioRecords(JsonNode doc,
                                                                            String projectId, String pageId) {
        List<StudioVariableRow> rows = new ArrayList<>();
        JsonNode variables = doc == null ? null : doc.get("variables");
        if (variables == null || !variables.isArray()) {
            return rows;
        }
        for (int index = 0; index < variables.size(); index++) {
            rows.add(variableDefToStudioRecord(variables.get(index),
                    new VariableRecordContext(projectId, pageId, null, index, null)));
        }
        return rows;
    }

    /** v2 StudioEvent → studio_event 行（actions 序列化为 JSON 文本）。 */
    public static StudioEventRow studioEventToRecord(JsonNode event, EventRecordContext ctx) {
        JsonNode ev = event == null ? UiDocumentJson.MAPPER.createObjectNode() : event;
        String scope;
        if (ctx != null && ctx.scope() != null) {
            scope = ctx.scope();
        } else if (ctx != null && ctx.nodeId() != null && !ctx.nodeId().isEmpty()) {
            scope = "component";
        } else {
            scope = "page";
        }
        String id = ctx != null && ctx.id() != null ? ctx.id() : textOrNull(ev.get("id"));
        String projectId = ctx != null && ctx.projectId() != null ? ctx.projectId() : "";
        String pageId = ctx != null && ctx.pageId() != null ? ctx.pageId() : "";
        String nodeId = "page".equals(scope) ? "" : (ctx != null && ctx.nodeId() != null ? ctx.nodeId() : "");
        String trigger = textOrNull(ev.get("trigger"));
        JsonNode triggerParamNode = ev.get("triggerParam");
        String triggerParam = triggerParamNode == null || triggerParamNode.isNull()
                ? null : jsStringValue(triggerParamNode);
        JsonNode actionsNode = ev.get("actions");
        String actions;
        if (actionsNode == null || actionsNode.isNull()) {
            actions = "[]";
        } else {
            try {
                actions = UiDocumentJson.MAPPER.writeValueAsString(actionsNode);
            } catch (JsonProcessingException e) {
                actions = "[]";
            }
        }
        int sortNo = ctx != null && ctx.sortNo() != null ? ctx.sortNo() : 0;
        boolean enabledFlag = !(ev.has("enabled") && ev.get("enabled").isBoolean()
                && !ev.get("enabled").booleanValue());
        String enabled = enabledFlag ? "1" : "0";
        int revision = ctx != null && ctx.revision() != null ? ctx.revision() : 0;
        return new StudioEventRow(id, projectId, pageId, nodeId, scope, trigger, triggerParam,
                actions, sortNo, enabled, revision);
    }

    /** studio_event 行 → v2 StudioEvent（与 persistBridge.recordToEvent 等价）。 */
    public static ObjectNode studioRecordToEvent(StudioEventRow row) {
        ObjectNode out = UiDocumentJson.MAPPER.createObjectNode();
        out.put("id", row.id());
        out.put("trigger", row.trigger());
        out.set("actions", parseActions(row.actions()));
        out.put("enabled", !"0".equals(row.enabled()));
        JsonNode param = parseTriggerParam(row.triggerParam());
        if (param != null) {
            out.set("triggerParam", param);
        }
        return out;
    }

    private static String jsStringValue(JsonNode node) {
        if (node == null || node.isNull()) {
            return "null";
        }
        if (node.isTextual()) {
            return node.textValue();
        }
        if (node.isNumber()) {
            return UiDocumentJson.jsNumberToString(node.doubleValue());
        }
        if (node.isBoolean()) {
            return node.booleanValue() ? "true" : "false";
        }
        return UiDocumentJson.jsonText(node);
    }

    private static ArrayNode parseActions(String raw) {
        ArrayNode empty = UiDocumentJson.MAPPER.createArrayNode();
        if (raw == null || raw.isEmpty()) {
            return empty;
        }
        try {
            JsonNode parsed = UiDocumentJson.MAPPER.readTree(raw);
            if (parsed != null && parsed.isArray()) {
                return (ArrayNode) parsed.deepCopy();
            }
            return empty;
        } catch (JsonProcessingException e) {
            return empty;
        }
    }

    private static JsonNode parseTriggerParam(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        String trimmed = raw.trim();
        try {
            double asNum = Double.parseDouble(trimmed);
            if (Double.isFinite(asNum) && UiDocumentJson.jsNumberToString(asNum).equals(trimmed)) {
                return UiDocumentJson.numberNode(asNum);
            }
        } catch (NumberFormatException ignored) {
            // 非数值文本按原样保留
        }
        return UiDocumentJson.MAPPER.getNodeFactory().textNode(raw);
    }

    /**
     * 文档内全部事件（页面级 + 各节点 events，含历史嵌套 children）→ studio_event 行列表。
     * 页面事件 nodeId='' / scope='page'；节点事件 nodeId=节点 id / scope='component'。
     */
    public static List<StudioEventRow> documentEventsToStudioRecords(JsonNode doc,
                                                                     String projectId, String pageId) {
        List<StudioEventRow> rows = new ArrayList<>();
        String resolvedProjectId = projectId == null ? "" : projectId;
        String resolvedPageId = pageId == null ? "" : pageId;
        JsonNode pageEvents = doc == null ? null : doc.get("events");
        if (pageEvents != null && pageEvents.isArray()) {
            for (int index = 0; index < pageEvents.size(); index++) {
                rows.add(studioEventToRecord(pageEvents.get(index),
                        new EventRecordContext(resolvedProjectId, resolvedPageId, null, "page",
                                null, index, null)));
            }
        }
        walkNodeEvents(doc == null ? null : doc.get("nodes"), resolvedProjectId, resolvedPageId, rows);
        return rows;
    }

    private static void walkNodeEvents(JsonNode rawNodes, String projectId, String pageId,
                                       List<StudioEventRow> rows) {
        if (rawNodes == null || !rawNodes.isArray()) {
            return;
        }
        for (JsonNode raw : rawNodes) {
            if (raw == null || !raw.isObject()) {
                continue;
            }
            JsonNode idNode = raw.get("id");
            String nodeId = idNode != null && idNode.isTextual() ? idNode.textValue() : "";
            JsonNode events = raw.get("events");
            if (events != null && events.isArray()) {
                for (int index = 0; index < events.size(); index++) {
                    JsonNode event = events.get(index);
                    if (event == null || !event.isObject()) {
                        continue;
                    }
                    rows.add(studioEventToRecord(event,
                            new EventRecordContext(projectId, pageId, nodeId, "component",
                                    null, index, null)));
                }
            }
            JsonNode children = raw.get("children");
            if (children != null && children.isArray()) {
                walkNodeEvents(children, projectId, pageId, rows);
            }
        }
    }

    /** libraryJson（对象或 JSON 字符串）→ DataSource[]；缺失/损坏返回空数组（深拷贝，不原地改入参）。 */
    public static ArrayNode extractDataSourcesFromLibraryJson(JsonNode raw) {
        ArrayNode empty = UiDocumentJson.MAPPER.createArrayNode();
        if (raw == null || raw.isNull() || raw.isMissingNode()) {
            return empty;
        }
        JsonNode parsed = raw;
        if (raw.isTextual()) {
            String text = raw.textValue();
            if (text.trim().isEmpty()) {
                return empty;
            }
            try {
                parsed = UiDocumentJson.MAPPER.readTree(text);
            } catch (JsonProcessingException e) {
                return empty;
            }
        }
        if (parsed == null || !parsed.isObject()) {
            return empty;
        }
        JsonNode dataSources = parsed.get("dataSources");
        if (dataSources == null || !dataSources.isArray()) {
            return empty;
        }
        return (ArrayNode) dataSources.deepCopy();
    }

    public static ArrayNode extractDataSourcesFromLibraryJson(String raw) {
        if (raw == null) {
            return UiDocumentJson.MAPPER.createArrayNode();
        }
        return extractDataSourcesFromLibraryJson(UiDocumentJson.MAPPER.getNodeFactory().textNode(raw));
    }

    /**
     * 把 v2 dataSources 写回 libraryJson 对象（不原地改入参）：
     * 非空时写入 dataSources；空数组时移除该键（与既有「有才写」约定一致）。
     */
    public static ObjectNode attachDataSourcesToLibraryJson(JsonNode library, JsonNode dataSources) {
        ObjectNode base = UiDocumentJson.MAPPER.createObjectNode();
        if (library != null) {
            JsonNode parsed = library;
            if (library.isTextual()) {
                String text = library.textValue();
                if (!text.trim().isEmpty()) {
                    try {
                        parsed = UiDocumentJson.MAPPER.readTree(text);
                    } catch (JsonProcessingException e) {
                        parsed = null;
                    }
                } else {
                    parsed = null;
                }
            }
            if (parsed != null && parsed.isObject()) {
                base = (ObjectNode) parsed.deepCopy();
            }
        }
        if (dataSources != null && dataSources.isArray() && dataSources.size() > 0) {
            base.set("dataSources", dataSources.deepCopy());
        } else {
            base.remove("dataSources");
        }
        return base;
    }

    public static ObjectNode attachDataSourcesToLibraryJson(String library, JsonNode dataSources) {
        if (library == null) {
            return attachDataSourcesToLibraryJson((JsonNode) null, dataSources);
        }
        return attachDataSourcesToLibraryJson(UiDocumentJson.MAPPER.getNodeFactory().textNode(library), dataSources);
    }

    /** 既有 ComponentLibrary（tokens / textStyles）→ 校验器可用的 library 上下文。 */
    public static UiDocumentLibraryContext libraryContextFromComponentLibrary(JsonNode library) {
        JsonNode tokenCollections = null;
        JsonNode textStyles = null;
        if (library != null && library.isObject()) {
            JsonNode tokens = library.get("tokens");
            if (tokens != null && tokens.isArray()) {
                tokenCollections = tokens;
            } else {
                JsonNode alternative = library.get("tokenCollections");
                if (alternative != null && alternative.isArray()) {
                    tokenCollections = alternative;
                }
            }
            JsonNode styles = library.get("textStyles");
            if (styles != null && styles.isArray()) {
                textStyles = styles;
            }
        }
        return new UiDocumentLibraryContext(tokenCollections, textStyles);
    }

    /** libraryJson → 校验器可用的 library 上下文（tokens/textStyles 与 ComponentLibrary 同构）。 */
    public static UiDocumentLibraryContext libraryContextFromLibraryJson(JsonNode libraryJson) {
        return libraryContextFromComponentLibrary(libraryJson);
    }

    private static String textOrNull(JsonNode node) {
        return node != null && node.isTextual() ? node.textValue() : null;
    }
}
