package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.studio.application.ai.validation.FieldValidationRules;
import org.flowengine.studio.domain.ai.AiGeneratedNode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 20261227-chenweihua STUDIO-AI-12：数据、事件与交互生成协议校验 + 确定性编译。
 * <p>
 * 规则以 {@code spec/studio/generation-protocol/data-events-v1.json} 与只读的
 * {@code spec/studio/ui-document-v2.schema.json} 为准：
 * <ul>
 *   <li>dataSources：static/mock 编译为 {@code {type:"static", staticData|mock}}；
 *       action 仅允许只读白名单 Action，编译为 {@code {type:"http", method:"GET", params:{action,args}}}；
 *       任何 url/headers/endpoint 等外链字段、未知类型或非白名单 Action 一律结构化 error 拒绝；</li>
 *   <li>variables：严格对齐 UI Document v2 variableDef（id/name/type/scope/defaultValue 及类型匹配）；</li>
 *   <li>events：页面级 trigger 仅 pageTriggers，节点级 trigger 取 triggerEnum 非 page 值；
 *       动作类型仅 eventActionTypes 白名单（拒绝 openUrl/url 外链），fetchData 引用已声明 dataSource，
 *       setVariable 引用已声明 variable，submitForm 仅绑定 controlledWrite 白名单并强制 HITL 标记；</li>
 *   <li>condition / repeat / fieldValidation：对齐 UI Document v2 renderCondition / repeatConfig
 *       与前端既有 props.validation 形状；fieldValidation 统一编译进 props.validation。</li>
 * </ul>
 * 违规一律以结构化 {@link GenerationValidationIssue} 返回（进入修复轮），不静默剥离。
 */
public final class GenerationProtocolValidator {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    public static final int MAX_DATA_SOURCES = 20;
    public static final int MAX_VARIABLES = 50;
    public static final int MAX_EVENTS = 100;
    public static final int MAX_ACTIONS_PER_EVENT = 20;
    public static final int MAX_CONDITION_DEPTH = 4;

    private static final Set<String> DATA_SOURCE_KEYS = Set.of(
            "id", "name", "type", "staticData", "mock", "actionCode", "args", "auto");
    private static final Set<String> FORBIDDEN_DATA_SOURCE_KEYS = Set.of(
            "url", "headers", "body", "endpoint", "method", "baseurl");
    private static final Set<String> VARIABLE_KEYS = Set.of("id", "name", "type", "scope", "defaultValue");
    private static final Set<String> VARIABLE_TYPES = Set.of("text", "number", "boolean", "color");
    private static final Set<String> VARIABLE_SCOPES = Set.of("global", "page", "local");
    private static final Set<String> STUDIO_EVENT_KEYS = Set.of("id", "trigger", "triggerParam", "actions", "enabled");
    private static final Set<String> EVENT_ACTION_KEYS = Set.of(
            "id", "type", "targetId", "url", "newWindow", "mode", "params", "variable",
            "conditions", "eventName", "eventParams", "transition", "delayMs");
    private static final Set<String> EVENT_ACTION_SCHEMA_KEYS = Set.of(
            "id", "type", "targetId", "newWindow", "mode", "params", "variable",
            "conditions", "eventName", "eventParams", "transition", "delayMs");
    private static final Set<String> ACTION_MODES = Set.of(
            "show", "hide", "toggle", "focus", "blur", "enable", "disable", "checked", "unchecked");
    private static final Set<String> CONDITION_FALLBACKS = Set.of("hide", "placeholder", "remove");
    private static final Set<String> CONDITION_KEYS = Set.of("expression", "fallback");
    private static final Set<String> REPEAT_KEYS = Set.of("source", "itemName", "indexName", "limit");
    private static final Set<String> VARIABLE_REF_KEYS = Set.of("id", "value", "scope");
    private static final Set<String> BRANCH_KEYS = Set.of("op", "clauses", "actions");
    private static final Set<String> CLAUSE_KEYS = Set.of("expression");

    private GenerationProtocolValidator() {
    }

    /** 协议校验 + 编译结果；dataSources/variables/events 为 UI Document v2 可接受形状。 */
    public record CompileResult(
            boolean ok,
            List<GenerationValidationIssue> issues,
            JsonNode dataSources,
            JsonNode variables,
            JsonNode events,
            Map<String, GeneratedPageData.NodeExtras> nodeExtras
    ) {
        public CompileResult {
            issues = issues == null ? List.of() : List.copyOf(issues);
            nodeExtras = nodeExtras == null
                    ? Map.of()
                    : Collections.unmodifiableMap(new LinkedHashMap<>(nodeExtras));
        }

        public GeneratedPageData pageData() {
            return new GeneratedPageData(
                    GeneratedPageData.toMapList(dataSources),
                    GeneratedPageData.toMapList(variables),
                    GeneratedPageData.toMapList(events),
                    nodeExtras);
        }
    }

    private record EventContext(Set<String> nodeIds, Set<String> dataSourceIds,
                                Set<String> variableRefs, Set<String> eventIds) {
    }

    /**
     * 校验并编译一个页面的数据/事件协议扩展。{@code nodes} 为解析后的页面节点（用于节点扩展与引用完整性）。
     */
    public static CompileResult compile(List<AiGeneratedNode> nodes, GenerationProtocolPayload payload) {
        List<GenerationValidationIssue> issues = new ArrayList<>();
        ArrayNode compiledDataSources = MAPPER.createArrayNode();
        ArrayNode compiledVariables = MAPPER.createArrayNode();
        ArrayNode compiledPageEvents = MAPPER.createArrayNode();
        Map<String, GeneratedPageData.NodeExtras> compiledExtras = new LinkedHashMap<>();

        List<AiGeneratedNode> safeNodes = nodes == null ? List.of() : nodes;
        Set<String> nodeIds = new LinkedHashSet<>();
        for (AiGeneratedNode node : safeNodes) {
            if (node != null && node.id() != null && !node.id().isBlank()) {
                nodeIds.add(node.id());
            }
        }
        Set<String> dataSourceIds = new LinkedHashSet<>();
        Set<String> variableRefs = new LinkedHashSet<>();
        Set<String> eventIds = new LinkedHashSet<>();
        GenerationProtocolPayload safePayload = payload == null ? GenerationProtocolPayload.EMPTY : payload;

        compileDataSources(safePayload.dataSources(), dataSourceIds, compiledDataSources, issues);
        compileVariables(safePayload.variables(), variableRefs, compiledVariables, issues);
        EventContext ctx = new EventContext(nodeIds, dataSourceIds, variableRefs, eventIds);
        compileStudioEvents(safePayload.events(), "$.events", true, ctx, compiledPageEvents, issues);

        for (int i = 0; i < safeNodes.size(); i++) {
            AiGeneratedNode node = safeNodes.get(i);
            if (node == null) {
                continue;
            }
            String nodePath = "nodes[" + i + "]";
            GenerationProtocolPayload.NodeExtras raw = node.id() == null
                    ? null : safePayload.nodeExtras().get(node.id());
            Map<String, Object> validation = compileFieldValidation(node, raw, nodePath, issues);
            Map<String, Object> condition = compileConditionField(raw, nodePath, issues);
            Map<String, Object> repeat = compileRepeatField(raw, nodePath, issues);
            List<Map<String, Object>> nodeEvents = compileNodeEvents(raw, nodePath, ctx, issues);
            GeneratedPageData.NodeExtras extras =
                    new GeneratedPageData.NodeExtras(validation, condition, repeat, nodeEvents);
            if (node.id() != null && !node.id().isBlank() && extras.hasAny()) {
                compiledExtras.put(node.id(), extras);
            }
        }
        return new CompileResult(issues.isEmpty(), issues, compiledDataSources, compiledVariables,
                compiledPageEvents, compiledExtras);
    }

    /* ------------------------------------------------------------------ */
    /* dataSources                                                         */
    /* ------------------------------------------------------------------ */

    private static void compileDataSources(JsonNode raw, Set<String> dataSourceIds,
                                           ArrayNode out, List<GenerationValidationIssue> issues) {
        if (raw == null || raw.isNull()) {
            return;
        }
        if (!raw.isArray()) {
            issue(issues, "$.dataSources", "DATA_SOURCE_INVALID", "dataSources 必须是数组",
                    "输出 [{id,name,type,...}] 且 type ∈ static|mock|action");
            return;
        }
        if (raw.size() > MAX_DATA_SOURCES) {
            issue(issues, "$.dataSources", "TOO_MANY_DATASOURCES",
                    "dataSources 数量 " + raw.size() + " 超过上限 " + MAX_DATA_SOURCES,
                    "最多输出 " + MAX_DATA_SOURCES + " 个数据源");
        }
        for (int i = 0; i < Math.min(raw.size(), MAX_DATA_SOURCES); i++) {
            compileDataSource(raw.get(i), "$.dataSources[" + i + "]", dataSourceIds, out, issues);
        }
    }

    private static void compileDataSource(JsonNode item, String path, Set<String> dataSourceIds,
                                          ArrayNode out, List<GenerationValidationIssue> issues) {
        int before = issues.size();
        if (item == null || !item.isObject()) {
            issue(issues, path, "DATA_SOURCE_INVALID", "dataSource 必须是 JSON 对象", null);
            return;
        }
        Iterator<Map.Entry<String, JsonNode>> fields = item.fields();
        while (fields.hasNext()) {
            String key = fields.next().getKey();
            if (DATA_SOURCE_KEYS.contains(key)) {
                continue;
            }
            if (key != null && (FORBIDDEN_DATA_SOURCE_KEYS.contains(key.toLowerCase(Locale.ROOT))
                    || key.toLowerCase(Locale.ROOT).contains("url"))) {
                issue(issues, path + "." + key, "DATA_SOURCE_URL_FORBIDDEN",
                        "数据源禁止声明外部 URL/请求配置字段: " + key,
                        "数据源仅允许 static/mock/action；禁止 url/headers/endpoint 等直连外网字段");
            } else {
                issue(issues, path + "." + key, "DATA_SOURCE_FIELD_FORBIDDEN",
                        "不支持的 dataSource 字段: " + key,
                        "允许字段: id,name,type,staticData,mock,actionCode,args,auto");
            }
        }
        String id = text(item.get("id"));
        if (id == null) {
            issue(issues, path + ".id", "DATA_SOURCE_INVALID", "dataSource 缺少非空 id", null);
        } else if (id.length() > 64) {
            issue(issues, path + ".id", "DATA_SOURCE_INVALID", "dataSource id 不能超过 64 个字符", null);
        } else if (!dataSourceIds.add(id)) {
            issue(issues, path + ".id", "DUPLICATE_DATASOURCE_ID", "数据源 id 重复: " + id,
                    "确保 dataSources[].id 唯一");
        }
        String name = text(item.get("name"));
        if (name == null) {
            issue(issues, path + ".name", "DATA_SOURCE_INVALID", "dataSource 缺少非空 name", null);
        } else if (name.length() > 64) {
            issue(issues, path + ".name", "DATA_SOURCE_INVALID", "dataSource name 不能超过 64 个字符", null);
        }
        String type = text(item.get("type"));
        if (type == null || !Set.of("static", "mock", "action").contains(type)) {
            issue(issues, path + ".type", "DATA_SOURCE_TYPE_INVALID",
                    "dataSource type 仅允许 static/mock/action（实际 " + type + "）",
                    "static 需 staticData；mock 需 mock；action 需 actionCode（只读白名单）");
            return;
        }
        ObjectNode compiled = MAPPER.createObjectNode();
        if (id != null) {
            compiled.put("id", id);
        }
        if (name != null) {
            compiled.put("name", name);
        }
        JsonNode autoNode = item.get("auto");
        if (autoNode != null && !autoNode.isNull() && !autoNode.isBoolean()) {
            issue(issues, path + ".auto", "DATA_SOURCE_INVALID", "auto 必须为 boolean", null);
        }
        switch (type) {
            case "static" -> {
                if (item.get("staticData") == null || item.get("staticData").isMissingNode()) {
                    issue(issues, path + ".staticData", "DATA_SOURCE_INVALID",
                            "type=static 必须提供 staticData", null);
                } else {
                    compiled.put("type", "static");
                    compiled.set("staticData", item.get("staticData").deepCopy());
                }
            }
            case "mock" -> {
                if (item.get("mock") == null || item.get("mock").isMissingNode()) {
                    issue(issues, path + ".mock", "DATA_SOURCE_INVALID",
                            "type=mock 必须提供 mock", null);
                } else {
                    compiled.put("type", "static");
                    compiled.set("mock", item.get("mock").deepCopy());
                }
            }
            case "action" -> compileActionDataSource(item, path, compiled, issues);
            default -> {
                // 已在上方拦截
            }
        }
        if (autoNode != null && autoNode.isBoolean()) {
            compiled.put("auto", autoNode.booleanValue());
        }
        if (issues.size() == before && compiled.hasNonNull("type")) {
            out.add(compiled);
        }
    }

    private static void compileActionDataSource(JsonNode item, String path, ObjectNode compiled,
                                                List<GenerationValidationIssue> issues) {
        String actionCode = text(item.get("actionCode"));
        if (actionCode == null) {
            issue(issues, path + ".actionCode", "ACTION_NOT_ALLOWED",
                    "type=action 必须提供 actionCode",
                    "只读白名单: " + String.join(",", GenerationProtocolActions.READ_ONLY_ACTIONS));
            return;
        }
        if (!GenerationProtocolActions.isReadOnlyAction(actionCode)) {
            issue(issues, path + ".actionCode", "ACTION_NOT_ALLOWED",
                    "数据源绑定的 Action 不在只读白名单内: " + actionCode,
                    "只读白名单: " + String.join(",", GenerationProtocolActions.READ_ONLY_ACTIONS));
            return;
        }
        String argsJson = null;
        JsonNode argsNode = item.get("args");
        if (argsNode != null && !argsNode.isNull()) {
            if (!argsNode.isObject()) {
                issue(issues, path + ".args", "DATA_SOURCE_ARGS_INVALID",
                        "action 数据源 args 必须是对象（标量值）", null);
                return;
            }
            Iterator<Map.Entry<String, JsonNode>> argsFields = argsNode.fields();
            while (argsFields.hasNext()) {
                Map.Entry<String, JsonNode> entry = argsFields.next();
                if (!isScalar(entry.getValue())) {
                    issue(issues, path + ".args." + entry.getKey(), "DATA_SOURCE_ARGS_INVALID",
                            "args 仅允许 string/number/boolean 标量值", null);
                    return;
                }
            }
            if (!argsNode.isEmpty()) {
                try {
                    argsJson = MAPPER.writeValueAsString(argsNode);
                } catch (Exception e) {
                    issue(issues, path + ".args", "DATA_SOURCE_ARGS_INVALID", "args 序列化失败", null);
                    return;
                }
            }
        }
        compiled.put("type", "http");
        compiled.put("method", "GET");
        ObjectNode params = compiled.putObject("params");
        params.put("action", actionCode);
        if (argsJson != null) {
            params.put("args", argsJson);
        }
    }

    /* ------------------------------------------------------------------ */
    /* variables                                                           */
    /* ------------------------------------------------------------------ */

    private static void compileVariables(JsonNode raw, Set<String> variableRefs,
                                         ArrayNode out, List<GenerationValidationIssue> issues) {
        if (raw == null || raw.isNull()) {
            return;
        }
        if (!raw.isArray()) {
            issue(issues, "$.variables", "VARIABLE_INVALID", "variables 必须是数组",
                    "变量对齐 UI Document v2 variableDef: {id,name,type,scope,defaultValue}");
            return;
        }
        if (raw.size() > MAX_VARIABLES) {
            issue(issues, "$.variables", "TOO_MANY_VARIABLES",
                    "variables 数量 " + raw.size() + " 超过上限 " + MAX_VARIABLES, null);
        }
        Set<String> ids = new LinkedHashSet<>();
        Set<String> names = new LinkedHashSet<>();
        for (int i = 0; i < Math.min(raw.size(), MAX_VARIABLES); i++) {
            compileVariable(raw.get(i), "$.variables[" + i + "]", ids, names, variableRefs, out, issues);
        }
    }

    private static void compileVariable(JsonNode item, String path, Set<String> ids, Set<String> names,
                                        Set<String> variableRefs, ArrayNode out,
                                        List<GenerationValidationIssue> issues) {
        int before = issues.size();
        if (item == null || !item.isObject()) {
            issue(issues, path, "VARIABLE_INVALID", "variable 必须是 JSON 对象", null);
            return;
        }
        Iterator<Map.Entry<String, JsonNode>> fields = item.fields();
        while (fields.hasNext()) {
            String key = fields.next().getKey();
            if (!VARIABLE_KEYS.contains(key)) {
                issue(issues, path + "." + key, "VARIABLE_INVALID",
                        "不支持的 variable 字段: " + key,
                        "允许字段: id,name,type,scope,defaultValue");
            }
        }
        String id = text(item.get("id"));
        if (id == null) {
            issue(issues, path + ".id", "VARIABLE_INVALID", "variable 缺少非空 id", null);
        } else if (id.length() > 128) {
            issue(issues, path + ".id", "VARIABLE_INVALID", "variable id 不能超过 128 个字符", null);
        } else if (!ids.add(id)) {
            issue(issues, path + ".id", "DUPLICATE_VARIABLE_ID", "变量 id 重复: " + id, null);
        }
        String name = text(item.get("name"));
        String type = text(item.get("type"));
        String scope = text(item.get("scope"));
        if (name == null) {
            issue(issues, path + ".name", "VARIABLE_INVALID", "variable 缺少非空 name", null);
        } else if (name.length() > 64) {
            issue(issues, path + ".name", "VARIABLE_INVALID", "variable name 不能超过 64 个字符", null);
        }
        if (type == null || !VARIABLE_TYPES.contains(type)) {
            issue(issues, path + ".type", "VARIABLE_INVALID",
                    "variable type 仅允许 text/number/boolean/color（实际 " + type + "）", null);
        }
        if (scope == null || !VARIABLE_SCOPES.contains(scope)) {
            issue(issues, path + ".scope", "VARIABLE_INVALID",
                    "variable scope 仅允许 global/page/local（实际 " + scope + "）", null);
        }
        if (name != null && scope != null) {
            String key = scope + "\u0000" + name;
            if (!names.add(key)) {
                issue(issues, path + ".name", "DUPLICATE_VARIABLE_NAME",
                        "同一作用域(" + scope + ")下变量名重复: " + name, null);
            }
        }
        JsonNode defaultValue = item.get("defaultValue");
        if (!matchesVariableType(type, defaultValue)) {
            issue(issues, path + ".defaultValue", "VARIABLE_DEFAULT_TYPE_MISMATCH",
                    "defaultValue 与 type=" + type + " 不匹配",
                    "text/color -> string，number -> 数值，boolean -> boolean");
        }
        if (issues.size() == before) {
            ObjectNode compiled = MAPPER.createObjectNode();
            compiled.put("id", id);
            compiled.put("name", name);
            compiled.put("type", type);
            compiled.put("scope", scope);
            compiled.set("defaultValue", defaultValue.deepCopy());
            out.add(compiled);
            variableRefs.add(id);
            variableRefs.add(name);
        } else {
            // 即使当前变量非法也登记 id/name，减少后续事件的连锁悬空报错
            if (id != null) {
                variableRefs.add(id);
            }
            if (name != null) {
                variableRefs.add(name);
            }
        }
    }

    private static boolean matchesVariableType(String type, JsonNode value) {
        if (type == null || value == null || value.isNull()) {
            return false;
        }
        return switch (type) {
            case "text", "color" -> value.isTextual();
            case "number" -> value.isNumber() && Double.isFinite(value.doubleValue());
            case "boolean" -> value.isBoolean();
            default -> false;
        };
    }

    /* ------------------------------------------------------------------ */
    /* events                                                              */
    /* ------------------------------------------------------------------ */

    private static void compileStudioEvents(JsonNode raw, String basePath, boolean pageLevel,
                                            EventContext ctx, ArrayNode out,
                                            List<GenerationValidationIssue> issues) {
        if (raw == null || raw.isNull()) {
            return;
        }
        if (!raw.isArray()) {
            issue(issues, basePath, "EVENT_INVALID", "events 必须是数组", "事件形状为 studioEvent[]");
            return;
        }
        if (raw.size() > MAX_EVENTS) {
            issue(issues, basePath, "TOO_MANY_EVENTS",
                    "事件数量 " + raw.size() + " 超过上限 " + MAX_EVENTS, null);
        }
        for (int i = 0; i < Math.min(raw.size(), MAX_EVENTS); i++) {
            compileStudioEvent(raw.get(i), basePath + "[" + i + "]", pageLevel, ctx, out, issues);
        }
    }

    private static void compileStudioEvent(JsonNode item, String path, boolean pageLevel,
                                           EventContext ctx, ArrayNode out,
                                           List<GenerationValidationIssue> issues) {
        int before = issues.size();
        if (item == null || !item.isObject()) {
            issue(issues, path, "EVENT_INVALID", "事件必须是 JSON 对象", null);
            return;
        }
        Iterator<Map.Entry<String, JsonNode>> fields = item.fields();
        while (fields.hasNext()) {
            String key = fields.next().getKey();
            if (!STUDIO_EVENT_KEYS.contains(key)) {
                issue(issues, path + "." + key, "EVENT_INVALID", "不支持的事件字段: " + key,
                        "允许字段: id,trigger,triggerParam,actions,enabled");
            }
        }
        String id = text(item.get("id"));
        if (id == null) {
            issue(issues, path + ".id", "EVENT_INVALID", "事件缺少非空 id", null);
        } else if (!ctx.eventIds().add(id)) {
            issue(issues, path + ".id", "DUPLICATE_EVENT_ID", "事件 id 重复: " + id, null);
        }
        String trigger = text(item.get("trigger"));
        if (trigger == null) {
            issue(issues, path + ".trigger", "EVENT_TRIGGER_INVALID", "事件缺少非空 trigger", null);
        } else if (pageLevel) {
            if (!GenerationProtocolActions.isPageTrigger(trigger)) {
                issue(issues, path + ".trigger", "EVENT_TRIGGER_INVALID",
                        "页面级事件 trigger 仅允许 pageLoad/pageShow/pageReady/pageHide/pageUnload（实际 "
                                + trigger + "）",
                        "页面级加载取数使用 pageLoad + fetchData");
            }
        } else if (!GenerationProtocolActions.isNodeTrigger(trigger)) {
            issue(issues, path + ".trigger", "EVENT_TRIGGER_INVALID",
                    "节点级事件 trigger 非法或为页面级触发器: " + trigger,
                    "允许: " + String.join(",", GenerationProtocolActions.FULL_TRIGGERS));
        }
        JsonNode triggerParam = item.get("triggerParam");
        if (triggerParam != null && !triggerParam.isNull()
                && !(triggerParam.isNumber() || triggerParam.isTextual())) {
            issue(issues, path + ".triggerParam", "EVENT_INVALID",
                    "triggerParam 必须为 number 或 string", null);
        }
        JsonNode enabled = item.get("enabled");
        if (enabled != null && !enabled.isNull() && !enabled.isBoolean()) {
            issue(issues, path + ".enabled", "EVENT_INVALID", "enabled 必须为 boolean", null);
        }
        JsonNode actionsNode = item.get("actions");
        ArrayNode compiledActions = MAPPER.createArrayNode();
        if (actionsNode == null || !actionsNode.isArray() || actionsNode.isEmpty()) {
            issue(issues, path + ".actions", "EVENT_ACTION_INVALID",
                    "事件 actions 必须为非空数组", null);
        } else if (actionsNode.size() > MAX_ACTIONS_PER_EVENT) {
            issue(issues, path + ".actions", "EVENT_ACTION_INVALID",
                    "单个事件动作数超过上限 " + MAX_ACTIONS_PER_EVENT, null);
        } else {
            compiledActions = compileEventActions(actionsNode, path + ".actions", ctx, 0, issues);
        }
        if (issues.size() == before) {
            ObjectNode compiled = MAPPER.createObjectNode();
            compiled.put("id", id);
            compiled.put("trigger", trigger);
            if (triggerParam != null && !triggerParam.isNull()) {
                compiled.set("triggerParam", triggerParam.deepCopy());
            }
            if (enabled != null && enabled.isBoolean()) {
                compiled.put("enabled", enabled.booleanValue());
            }
            compiled.set("actions", compiledActions);
            out.add(compiled);
        }
    }

    private static ArrayNode compileEventActions(JsonNode actionsNode, String basePath, EventContext ctx,
                                                 int depth, List<GenerationValidationIssue> issues) {
        ArrayNode out = MAPPER.createArrayNode();
        if (actionsNode == null || !actionsNode.isArray()) {
            issue(issues, basePath, "EVENT_ACTION_INVALID", "actions 必须是数组", null);
            return out;
        }
        for (int i = 0; i < actionsNode.size(); i++) {
            ObjectNode compiled = compileEventAction(actionsNode.get(i), basePath + "[" + i + "]",
                    ctx, depth, issues);
            if (compiled != null) {
                out.add(compiled);
            }
        }
        return out;
    }

    private static ObjectNode compileEventAction(JsonNode action, String path, EventContext ctx,
                                                 int depth, List<GenerationValidationIssue> issues) {
        int before = issues.size();
        if (action == null || !action.isObject()) {
            issue(issues, path, "EVENT_ACTION_INVALID", "事件动作必须是 JSON 对象", null);
            return null;
        }
        Iterator<Map.Entry<String, JsonNode>> fields = action.fields();
        while (fields.hasNext()) {
            String key = fields.next().getKey();
            if ("url".equals(key)) {
                issue(issues, path + ".url", "EVENT_URL_FORBIDDEN",
                        "事件动作禁止使用外链 url 字段",
                        "站内跳转使用 navigate + targetId；禁止外链 URL");
                continue;
            }
            if (!EVENT_ACTION_SCHEMA_KEYS.contains(key)) {
                issue(issues, path + "." + key, "EVENT_ACTION_INVALID",
                        "不支持的事件动作字段: " + key,
                        "允许字段: " + String.join(",", EVENT_ACTION_SCHEMA_KEYS));
            }
        }
        String type = text(action.get("type"));
        if (type == null) {
            issue(issues, path + ".type", "EVENT_ACTION_INVALID", "事件动作缺少非空 type", null);
        } else if (!GenerationProtocolActions.isAllowedEventActionType(type)) {
            issue(issues, path + ".type", "EVENT_ACTION_FORBIDDEN",
                    "事件动作类型不在生成白名单内: " + type,
                    "允许类型: " + String.join(",", GenerationProtocolActions.EVENT_ACTION_TYPES));
        }

        ObjectNode out = MAPPER.createObjectNode();
        if (type != null) {
            out.put("type", type);
        }
        String actionId = text(action.get("id"));
        if (actionId != null) {
            out.put("id", actionId);
        }
        String targetId = text(action.get("targetId"));
        if (action.get("targetId") != null && !action.get("targetId").isNull()
                && targetId == null) {
            issue(issues, path + ".targetId", "EVENT_ACTION_INVALID",
                    "targetId 必须为非空字符串", null);
        }
        if (targetId != null) {
            out.put("targetId", targetId);
        }
        JsonNode newWindow = action.get("newWindow");
        if (newWindow != null && !newWindow.isNull()) {
            if (!newWindow.isBoolean()) {
                issue(issues, path + ".newWindow", "EVENT_ACTION_INVALID", "newWindow 必须为 boolean", null);
            } else {
                out.put("newWindow", newWindow.booleanValue());
            }
        }
        String mode = text(action.get("mode"));
        if (action.get("mode") != null && !action.get("mode").isNull()) {
            if (mode == null || !ACTION_MODES.contains(mode)) {
                issue(issues, path + ".mode", "EVENT_ACTION_INVALID", "mode 不在允许枚举内: " + mode, null);
            } else {
                out.put("mode", mode);
            }
        }
        ObjectNode compiledParams = compileScalarMap(action.get("params"), path + ".params", "params", issues);
        ObjectNode compiledVariable = null;
        JsonNode variableNode = action.get("variable");
        if (variableNode != null && !variableNode.isNull()) {
            compiledVariable = compileVariableRef(variableNode, path + ".variable", ctx, issues);
        }
        ArrayNode compiledConditions = null;
        JsonNode conditionsNode = action.get("conditions");
        if (conditionsNode != null && !conditionsNode.isNull()) {
            if (!conditionsNode.isArray()) {
                issue(issues, path + ".conditions", "EVENT_ACTION_INVALID", "conditions 必须是数组", null);
            } else if (depth >= MAX_CONDITION_DEPTH) {
                issue(issues, path + ".conditions", "CONDITION_DEPTH_EXCEEDED",
                        "事件条件分支嵌套超过上限 " + MAX_CONDITION_DEPTH, null);
            } else {
                compiledConditions = compileConditionBranches(conditionsNode, path + ".conditions",
                        ctx, depth, issues);
            }
        }
        String eventName = text(action.get("eventName"));
        if (eventName != null) {
            out.put("eventName", eventName);
        }
        ObjectNode compiledEventParams = compileScalarMap(action.get("eventParams"),
                path + ".eventParams", "eventParams", issues);
        JsonNode transition = action.get("transition");
        if (transition != null && !transition.isNull()) {
            if (!transition.isObject()) {
                issue(issues, path + ".transition", "EVENT_ACTION_INVALID", "transition 必须是对象", null);
            } else {
                out.set("transition", transition.deepCopy());
            }
        }
        JsonNode delayMs = action.get("delayMs");
        if (delayMs != null && !delayMs.isNull()) {
            if (!delayMs.isNumber() || !Double.isFinite(delayMs.doubleValue())
                    || delayMs.doubleValue() < 0) {
                issue(issues, path + ".delayMs", "EVENT_ACTION_INVALID",
                        "delayMs 必须为非负有限数值", null);
            } else {
                out.set("delayMs", delayMs.deepCopy());
            }
        }
        if (type != null && GenerationProtocolActions.isAllowedEventActionType(type)) {
            switch (type) {
                case "navigate" -> {
                    if (targetId == null) {
                        issue(issues, path + ".targetId", "EVENT_TARGET_INVALID",
                                "navigate 必须提供 targetId（页面 key 或站内路由）",
                                "例如 targetId=\"detail\" 或 \"/studio/pages/orders/list\"");
                    }
                }
                case "openDrawer", "openOverlay", "validateForm",
                        "showHide", "focus", "scrollTo", "setText" -> {
                    if (targetId == null || !ctx.nodeIds().contains(targetId)) {
                        issue(issues, path + ".targetId", "EVENT_TARGET_INVALID",
                                type + " 的 targetId 必须引用已存在节点: " + targetId,
                                "先声明节点 id 再引用");
                    }
                }
                case "closeOverlay", "refreshComponent" -> {
                    if (targetId != null && !ctx.nodeIds().contains(targetId)) {
                        issue(issues, path + ".targetId", "EVENT_TARGET_INVALID",
                                type + " 的 targetId 指向不存在的节点: " + targetId, null);
                    }
                }
                case "fetchData" -> {
                    if (targetId == null || !ctx.dataSourceIds().contains(targetId)) {
                        issue(issues, path + ".targetId", "DANGLING_DATASOURCE_REF",
                                "fetchData 的 targetId 必须引用已声明 dataSources[].id: " + targetId,
                                "先声明 dataSources[].id 再引用");
                    }
                }
                case "setVariable" -> {
                    if (compiledVariable == null) {
                        issue(issues, path + ".variable", "EVENT_ACTION_INVALID",
                                "setVariable 必须提供 variable {id,value}",
                                "先声明 variables[].id 再引用");
                    }
                }
                case "conditional" -> {
                    if (compiledConditions == null || compiledConditions.isEmpty()) {
                        issue(issues, path + ".conditions", "EVENT_ACTION_INVALID",
                                "conditional 必须提供非空 conditions 分支", null);
                    }
                }
                case "submitForm" -> {
                    if (targetId != null && !ctx.nodeIds().contains(targetId)) {
                        issue(issues, path + ".targetId", "EVENT_TARGET_INVALID",
                                "submitForm 的 targetId 指向不存在的节点: " + targetId, null);
                    }
                    if (compiledParams == null) {
                        compiledParams = MAPPER.createObjectNode();
                    }
                    String actionCode = text(compiledParams.get("action"));
                    if (actionCode == null) {
                        issue(issues, path + ".params.action", "ACTION_NOT_ALLOWED",
                                "submitForm 必须通过 params.action 绑定受治理写 Action",
                                "允许的受治理写 Action: "
                                        + String.join(",", GenerationProtocolActions.CONTROLLED_WRITE_ACTIONS));
                    } else if (!GenerationProtocolActions.isControlledWriteAction(actionCode)) {
                        issue(issues, path + ".params.action", "ACTION_NOT_ALLOWED",
                                "submitForm 绑定的 Action 不在受治理写白名单内: " + actionCode,
                                "允许的受治理写 Action: "
                                        + String.join(",", GenerationProtocolActions.CONTROLLED_WRITE_ACTIONS));
                    }
                    JsonNode requiresConfirmation = compiledParams.get("requiresConfirmation");
                    if (requiresConfirmation != null && !requiresConfirmation.isNull()) {
                        String rc = requiresConfirmation.isBoolean()
                                ? String.valueOf(requiresConfirmation.booleanValue())
                                : requiresConfirmation.asText();
                        if (!"true".equalsIgnoreCase(rc.trim())) {
                            issue(issues, path + ".params.requiresConfirmation", "HITL_REQUIRED",
                                    "受治理写操作必须 requiresConfirmation=true（写操作默认 HITL/审批）",
                                    "写操作默认需要人工确认，不允许声明 false");
                        }
                    }
                    // 编译时强制写入 HITL 默认标记
                    compiledParams.put("requiresConfirmation", "true");
                }
                default -> {
                    // back/toast/wait：无可选引用必填
                }
            }
        }
        if (compiledParams != null && !compiledParams.isEmpty()) {
            out.set("params", compiledParams);
        }
        if (compiledVariable != null) {
            out.set("variable", compiledVariable);
        }
        if (compiledConditions != null) {
            out.set("conditions", compiledConditions);
        }
        if (compiledEventParams != null && !compiledEventParams.isEmpty()) {
            out.set("eventParams", compiledEventParams);
        }
        return issues.size() == before ? out : null;
    }

    private static ObjectNode compileVariableRef(JsonNode node, String path, EventContext ctx,
                                                 List<GenerationValidationIssue> issues) {
        if (!node.isObject()) {
            issue(issues, path, "EVENT_ACTION_INVALID", "variable 必须是对象 {id,value}", null);
            return null;
        }
        Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
        while (fields.hasNext()) {
            String key = fields.next().getKey();
            if (!VARIABLE_REF_KEYS.contains(key)) {
                issue(issues, path + "." + key, "EVENT_ACTION_INVALID",
                        "不支持的 variable 字段: " + key, null);
            }
        }
        String id = text(node.get("id"));
        if (id == null) {
            issue(issues, path + ".id", "EVENT_ACTION_INVALID", "variable.id 必须为非空字符串", null);
        } else if (!ctx.variableRefs().contains(id)) {
            issue(issues, path + ".id", "DANGLING_VARIABLE_REF",
                    "动作引用的变量不存在: " + id, "先声明 variables[].id/name 再引用");
        }
        JsonNode value = node.get("value");
        if (value == null || !isScalar(value)) {
            issue(issues, path + ".value", "EVENT_ACTION_INVALID",
                    "variable.value 必须为 string/number/boolean", null);
        }
        String scope = text(node.get("scope"));
        if (node.get("scope") != null && !node.get("scope").isNull()
                && (scope == null || !VARIABLE_SCOPES.contains(scope))) {
            issue(issues, path + ".scope", "EVENT_ACTION_INVALID",
                    "variable.scope 仅允许 global/page/local", null);
        }
        if (id == null || value == null || !isScalar(value)) {
            return null;
        }
        ObjectNode out = MAPPER.createObjectNode();
        out.put("id", id);
        out.set("value", value.deepCopy());
        if (scope != null) {
            out.put("scope", scope);
        }
        return out;
    }

    private static ObjectNode compileScalarMap(JsonNode node, String path, String fieldLabel,
                                               List<GenerationValidationIssue> issues) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (!node.isObject()) {
            issue(issues, path, "EVENT_ACTION_INVALID", fieldLabel + " 必须是对象", null);
            return null;
        }
        ObjectNode out = MAPPER.createObjectNode();
        Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            if (!isScalar(entry.getValue())) {
                issue(issues, path + "." + entry.getKey(), "EVENT_ACTION_INVALID",
                        fieldLabel + " 仅允许 string/number/boolean 标量值", null);
                continue;
            }
            out.set(entry.getKey(), entry.getValue().deepCopy());
        }
        return out;
    }

    private static ArrayNode compileConditionBranches(JsonNode conditionsNode, String basePath,
                                                      EventContext ctx, int depth,
                                                      List<GenerationValidationIssue> issues) {
        ArrayNode out = MAPPER.createArrayNode();
        for (int i = 0; i < conditionsNode.size(); i++) {
            String branchPath = basePath + "[" + i + "]";
            JsonNode branch = conditionsNode.get(i);
            if (branch == null || !branch.isObject()) {
                issue(issues, branchPath, "EVENT_ACTION_INVALID", "条件分支必须是 JSON 对象", null);
                continue;
            }
            int before = issues.size();
            Iterator<Map.Entry<String, JsonNode>> fields = branch.fields();
            while (fields.hasNext()) {
                String key = fields.next().getKey();
                if (!BRANCH_KEYS.contains(key)) {
                    issue(issues, branchPath + "." + key, "EVENT_ACTION_INVALID",
                            "不支持的条件分支字段: " + key, null);
                }
            }
            ObjectNode compiled = MAPPER.createObjectNode();
            String op = text(branch.get("op"));
            if (op != null) {
                if (!op.equals("and") && !op.equals("or")) {
                    issue(issues, branchPath + ".op", "EVENT_ACTION_INVALID", "op 仅允许 and/or", null);
                } else {
                    compiled.put("op", op);
                }
            }
            JsonNode clauses = branch.get("clauses");
            ArrayNode compiledClauses = MAPPER.createArrayNode();
            if (clauses == null || !clauses.isArray()) {
                issue(issues, branchPath + ".clauses", "EVENT_ACTION_INVALID", "clauses 必须是数组", null);
            } else {
                for (int c = 0; c < clauses.size(); c++) {
                    String clausePath = branchPath + ".clauses[" + c + "]";
                    JsonNode clause = clauses.get(c);
                    if (clause == null || !clause.isObject()) {
                        issue(issues, clausePath, "EVENT_ACTION_INVALID", "clause 必须是对象", null);
                        continue;
                    }
                    Iterator<Map.Entry<String, JsonNode>> cf = clause.fields();
                    while (cf.hasNext()) {
                        String key = cf.next().getKey();
                        if (!CLAUSE_KEYS.contains(key)) {
                            issue(issues, clausePath + "." + key, "EVENT_ACTION_INVALID",
                                    "不支持的 clause 字段: " + key, null);
                        }
                    }
                    JsonNode expression = clause.get("expression");
                    if (expression == null || !expression.isTextual()
                            || expression.textValue().trim().isEmpty()) {
                        issue(issues, clausePath + ".expression", "EVENT_ACTION_INVALID",
                                "clause.expression 必须为非空字符串", null);
                    } else {
                        compiledClauses.addObject().put("expression", expression.textValue());
                    }
                }
            }
            compiled.set("clauses", compiledClauses);
            JsonNode actions = branch.get("actions");
            if (actions == null || !actions.isArray()) {
                issue(issues, branchPath + ".actions", "EVENT_ACTION_INVALID", "actions 必须是数组", null);
            } else {
                compiled.set("actions", compileEventActions(actions, branchPath + ".actions",
                        ctx, depth + 1, issues));
            }
            if (issues.size() == before) {
                out.add(compiled);
            }
        }
        return out;
    }

    /* ------------------------------------------------------------------ */
    /* 节点扩展：fieldValidation / condition / repeat / events               */
    /* ------------------------------------------------------------------ */

    private static Map<String, Object> compileFieldValidation(AiGeneratedNode node,
                                                              GenerationProtocolPayload.NodeExtras raw,
                                                              String nodePath,
                                                              List<GenerationValidationIssue> issues) {
        JsonNode rawValidation = raw == null ? null : raw.fieldValidation();
        if (rawValidation == null || rawValidation.isNull()) {
            if (node != null && node.props() != null && node.props().get("validation") != null) {
                try {
                    rawValidation = MAPPER.valueToTree(node.props().get("validation"));
                } catch (RuntimeException e) {
                    issue(issues, nodePath + ".props.validation", "FIELD_VALIDATION_INVALID",
                            "props.validation 无法解析: " + e.getMessage(), null);
                    return null;
                }
            }
        }
        if (rawValidation == null || rawValidation.isNull()) {
            return null;
        }
        List<FieldValidationRules.Problem> problems =
                FieldValidationRules.validate(rawValidation, nodePath + ".fieldValidation");
        if (!problems.isEmpty()) {
            for (FieldValidationRules.Problem problem : problems) {
                issue(issues, problem.path(), problem.code(), problem.message(),
                        "对齐前端 FieldValidation 形状：required/rules/pattern/min/max/message");
            }
            return null;
        }
        if (!rawValidation.isObject() || rawValidation.isEmpty()) {
            return null;
        }
        return GeneratedPageData.toMap(rawValidation);
    }

    private static Map<String, Object> compileConditionField(GenerationProtocolPayload.NodeExtras raw,
                                                             String nodePath,
                                                             List<GenerationValidationIssue> issues) {
        JsonNode condition = raw == null ? null : raw.condition();
        if (condition == null || condition.isNull()) {
            return null;
        }
        int before = issues.size();
        String path = nodePath + ".condition";
        if (!condition.isObject()) {
            issue(issues, path, "CONDITION_INVALID", "condition 必须是对象 {expression,fallback}", null);
            return null;
        }
        Iterator<Map.Entry<String, JsonNode>> fields = condition.fields();
        while (fields.hasNext()) {
            String key = fields.next().getKey();
            if (!CONDITION_KEYS.contains(key)) {
                issue(issues, path + "." + key, "CONDITION_INVALID",
                        "不支持的 condition 字段: " + key, "仅允许 expression/fallback");
            }
        }
        String expression = text(condition.get("expression"));
        if (expression == null) {
            issue(issues, path + ".expression", "CONDITION_INVALID",
                    "condition.expression 必须为非空字符串", null);
        }
        String fallback = text(condition.get("fallback"));
        if (fallback == null || !CONDITION_FALLBACKS.contains(fallback)) {
            issue(issues, path + ".fallback", "CONDITION_INVALID",
                    "condition.fallback 仅允许 hide/placeholder/remove（实际 " + fallback + "）", null);
        }
        if (issues.size() != before) {
            return null;
        }
        ObjectNode compiled = MAPPER.createObjectNode();
        compiled.put("expression", expression);
        compiled.put("fallback", fallback);
        return GeneratedPageData.toMap(compiled);
    }

    private static Map<String, Object> compileRepeatField(GenerationProtocolPayload.NodeExtras raw,
                                                          String nodePath,
                                                          List<GenerationValidationIssue> issues) {
        JsonNode repeat = raw == null ? null : raw.repeat();
        if (repeat == null || repeat.isNull()) {
            return null;
        }
        int before = issues.size();
        String path = nodePath + ".repeat";
        if (!repeat.isObject()) {
            issue(issues, path, "REPEAT_INVALID",
                    "repeat 必须是对象 {source,itemName,indexName,limit?}", null);
            return null;
        }
        Iterator<Map.Entry<String, JsonNode>> fields = repeat.fields();
        while (fields.hasNext()) {
            String key = fields.next().getKey();
            if (!REPEAT_KEYS.contains(key)) {
                issue(issues, path + "." + key, "REPEAT_INVALID",
                        "不支持的 repeat 字段: " + key, "仅允许 source/itemName/indexName/limit");
            }
        }
        String source = text(repeat.get("source"));
        String itemName = text(repeat.get("itemName"));
        String indexName = text(repeat.get("indexName"));
        if (source == null) {
            issue(issues, path + ".source", "REPEAT_INVALID", "repeat.source 必须为非空字符串", null);
        }
        if (itemName == null) {
            issue(issues, path + ".itemName", "REPEAT_INVALID", "repeat.itemName 必须为非空字符串", null);
        }
        if (indexName == null) {
            issue(issues, path + ".indexName", "REPEAT_INVALID", "repeat.indexName 必须为非空字符串", null);
        }
        JsonNode limit = repeat.get("limit");
        if (limit != null && !limit.isNull()) {
            if (!limit.isIntegralNumber() || limit.asInt() < 1 || limit.asInt() > 1000) {
                issue(issues, path + ".limit", "REPEAT_INVALID",
                        "repeat.limit 必须为 1..1000 的整数", null);
            }
        }
        if (issues.size() != before) {
            return null;
        }
        ObjectNode compiled = MAPPER.createObjectNode();
        compiled.put("source", source);
        compiled.put("itemName", itemName);
        compiled.put("indexName", indexName);
        if (limit != null && limit.isIntegralNumber()) {
            compiled.put("limit", limit.asInt());
        }
        return GeneratedPageData.toMap(compiled);
    }

    private static List<Map<String, Object>> compileNodeEvents(GenerationProtocolPayload.NodeExtras raw,
                                                               String nodePath, EventContext ctx,
                                                               List<GenerationValidationIssue> issues) {
        JsonNode events = raw == null ? null : raw.events();
        if (events == null || events.isNull()) {
            return null;
        }
        int before = issues.size();
        ArrayNode out = MAPPER.createArrayNode();
        compileStudioEvents(events, nodePath + ".events", false, ctx, out, issues);
        if (issues.size() != before || out.isEmpty()) {
            return null;
        }
        return GeneratedPageData.toMapList(out);
    }

    /* ------------------------------------------------------------------ */
    /* 工具                                                                */
    /* ------------------------------------------------------------------ */

    private static boolean isScalar(JsonNode value) {
        return value != null && (value.isTextual() || value.isNumber() || value.isBoolean());
    }

    private static String text(JsonNode value) {
        if (value == null || !value.isTextual()) {
            return null;
        }
        String text = value.textValue().trim();
        return text.isEmpty() ? null : text;
    }

    private static void issue(List<GenerationValidationIssue> issues, String path, String code,
                              String message, String hint) {
        issues.add(GenerationValidationIssue.of(path, code, message, hint));
    }
}
