package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.studio.application.ai.catalog.CatalogComponent;
import org.flowengine.studio.application.ai.catalog.CatalogPropSchema;
import org.flowengine.studio.application.ai.catalog.StudioCatalog;
import org.flowengine.studio.application.ai.catalog.StudioCatalogLoader;
import org.flowengine.studio.domain.ai.AiGeneratedNode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * STUDIO-AI-11-WP1：服务端 AI 输出校验器（模型输出视为不可信数据；规则以 Catalog/白名单为准）。
 * <p>
 * 覆盖规则：
 * <ul>
 *   <li>白名单：type 必须在 Catalog 且 generatable=true；未知/不可生成拒绝；</li>
 *   <li>props：Catalog propsSchema 类型（string/number/boolean/array/object，number 必须有限）、
 *       options 枚举、required 必填、通用 radius/opacity；未登记 props 键确定性剥离并记录（PROP_UNKNOWN_STRIPPED）；</li>
 *   <li>引用完整性：节点 id 唯一、parentId 存在、无自引用/环、父链深度上限；
 *       dataSources/variables/events/actions 的 id 唯一及动作引用存在；</li>
 *   <li>坐标与尺寸：left/top/width/height/rotate 有限数、left/top 非负、width/height &gt; 0；</li>
 *   <li>数量/深度：节点数上限、嵌套与父链深度上限、文案长度上限；</li>
 *   <li>安全：脚本/HTML/事件属性/动态函数注入；URL 白名单（仅 http/https、/ 开头站内路径、data:image/，
 *       拒绝 javascript:/vbscript:/data:text/*、协议相对 //、data:image/svg+xml）；</li>
 *   <li>ECharts option 安全白名单（{@link ChartOptionValidator}，props.option/echartsOption/chartOption 通道）；</li>
 *   <li>autoLayout 归一化：autoLayout 生效的父容器下非 absolute 子节点绝对 left/top 确定性剥离归零，
 *       记录归一码 {@code AUTO_LAYOUT_CHILD_XY_STRIPPED}（warning，不静默丢弃）；</li>
 *   <li>质量阻断项（确定性可计算）：显式背景/前景 hex 配色 WCAG AA 对比度 &lt; 4.5:1 阻断；
 *       布局信息齐全且非 autoLayout 父容器下子节点越界父容器阻断；空必填内容/空文档阻断。</li>
 * </ul>
 * 归一化在原始安全扫描之后进行（未知键中的恶意脚本仍会被拦截），安全规则只拦截不自动修复。
 * 20261227-chenweihua
 */
public final class StudioAiOutputValidator implements GenerationValidatorPort {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String GENERIC_RADIUS = "radius";
    private static final String GENERIC_OPACITY = "opacity";
    private static final Set<String> CHART_OPTION_CHANNELS = Set.of("option", "echartsOption", "chartOption");
    private static final Set<String> URL_SAFE_NODE_ACTIONS = Set.of(
            "setText", "setImage", "showHide", "focus", "resize", "move", "rotate", "zOrder",
            "setOpacity", "enableDisable", "setSelected", "refreshComponent", "scrollTo");
    private static final double CONTRAST_MIN_RATIO = 4.5;
    private static final double BOUNDS_EPSILON = 0.01;
    private static final int ERROR_VALUE_ABBREVIATE = 80;

    private final StudioCatalog catalog;
    private final StudioAiValidationLimits limits;
    private final StudioAiValidationMetrics metrics;

    public StudioAiOutputValidator(StudioCatalog catalog) {
        this(catalog, StudioAiValidationLimits.defaults(), StudioAiValidationMetrics.defaults());
    }

    public StudioAiOutputValidator(StudioCatalog catalog, StudioAiValidationLimits limits) {
        this(catalog, limits, StudioAiValidationMetrics.defaults());
    }

    public StudioAiOutputValidator(StudioCatalog catalog,
                                   StudioAiValidationLimits limits,
                                   StudioAiValidationMetrics metrics) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.limits = limits == null ? StudioAiValidationLimits.defaults() : limits;
        this.metrics = metrics == null ? StudioAiValidationMetrics.noop() : metrics;
    }

    /** 默认校验器：从仓库唯一真源加载 Catalog（失败即抛错，不静默跳过）。 */
    public static StudioAiOutputValidator defaultValidator() {
        return new StudioAiOutputValidator(StudioCatalogLoader.shared());
    }

    public StudioCatalog catalog() {
        return catalog;
    }

    public StudioAiValidationLimits limits() {
        return limits;
    }

    public StudioAiValidationMetrics metrics() {
        return metrics;
    }

    /* ------------------------------------------------------------------ */
    /* 入口                                                                 */
    /* ------------------------------------------------------------------ */

    @Override
    public StudioAiValidationResult validate(JsonNode candidate) {
        Collector out = new Collector();
        List<StudioAiNormalization> normalizations = new ArrayList<>();
        if (candidate == null || candidate.isNull() || (!candidate.isObject() && !candidate.isArray())) {
            out.error("$", "INVALID_DOCUMENT",
                    "候选输出必须是 UI Document v2 对象或节点数组（实际 " + typeName(candidate) + "）",
                    "返回 {\"schemaVersion\":\"2.0\",\"nodes\":[...]} 结构的 JSON 对象", FailureCategory.MODEL_OUTPUT_INVALID);
            return finish(out, normalizations, null);
        }
        ObjectNode document;
        if (candidate.isArray()) {
            document = MAPPER.createObjectNode();
            document.put("schemaVersion", "2.0");
            document.set("nodes", candidate.deepCopy());
        } else {
            document = ((ObjectNode) candidate).deepCopy();
        }

        JsonNode nodesField = document.get("nodes");
        List<NodeEntry> rawEntries = new ArrayList<>();
        if (nodesField == null || nodesField.isNull()) {
            out.error("$.nodes", "NODES_REQUIRED", "候选文档缺少 nodes 数组",
                    "返回包含 nodes 数组的 UI Document v2 草案", FailureCategory.MODEL_OUTPUT_INVALID);
        } else if (!nodesField.isArray()) {
            out.error("$.nodes", "NODES_REQUIRED",
                    "nodes 必须是数组（实际 " + typeName(nodesField) + "）",
                    "nodes 必须为节点对象数组", FailureCategory.MODEL_OUTPUT_INVALID);
        } else {
            if (nodesField.isEmpty()) {
                out.error("$.nodes", "EMPTY_DOCUMENT", "候选文档没有任何节点",
                        "至少生成一个根容器与内容节点", FailureCategory.QUALITY_BLOCKING);
            }
            collectNodeEntries(nodesField, "$.nodes", 0, rawEntries, out);
        }

        List<NodeEntry> activeEntries = rawEntries;
        if (rawEntries.size() > limits.maxNodes()) {
            out.error("$.nodes", "NODE_COUNT_EXCEEDED",
                    "节点数量 " + rawEntries.size() + " 超过上限 " + limits.maxNodes(),
                    "精简节点数量或拆分为多个页面", FailureCategory.LIMIT_EXCEEDED);
            activeEntries = new ArrayList<>(rawEntries.subList(0, limits.maxNodes()));
        }

        // 1) 原始安全扫描：在归一化剥离未知键之前执行，保证恶意值不会被静默丢弃
        scanDocumentSecurity(document, rawEntries, out);

        // 2) 确定性归一化（类型规范值、未知 props 剥离、autoLayout 子节点绝对坐标剥离）
        normalizeDocument(activeEntries, out, normalizations);

        // 3) 全量规则校验（针对归一化后的候选文档）
        validateNodes(activeEntries, out);
        validateDocumentReferences(document, activeEntries, out);

        return finish(out, normalizations, document);
    }

    @Override
    public StudioAiValidationResult validateNodes(List<AiGeneratedNode> nodes) {
        ObjectNode document = MAPPER.createObjectNode();
        document.put("schemaVersion", "2.0");
        ArrayNode nodesArray = document.putArray("nodes");
        if (nodes != null) {
            for (AiGeneratedNode node : nodes) {
                if (node == null) {
                    nodesArray.addNull();
                    continue;
                }
                ObjectNode item = nodesArray.addObject();
                item.put("id", node.id());
                item.put("type", node.type());
                if (node.parentId() == null) {
                    item.putNull("parentId");
                } else {
                    item.put("parentId", node.parentId());
                }
                item.put("name", node.name());
                item.put("left", node.left());
                item.put("top", node.top());
                item.put("width", node.width());
                item.put("height", node.height());
                item.put("rotate", node.rotate());
                item.set("style", MAPPER.valueToTree(node.style()));
                item.set("props", MAPPER.valueToTree(node.props()));
            }
        }
        return validate(document);
    }

    /** 单独校验一个 ECharts option（供 AI-08 在其它入口复用）。 */
    public List<StudioAiValidationIssue> validateChartOption(Object option, String basePath) {
        Collector out = new Collector();
        validateChartOptionValue(option, basePath == null ? "option" : basePath, out);
        return out.list();
    }

    private StudioAiValidationResult finish(Collector out, List<StudioAiNormalization> normalizations,
                                            JsonNode document) {
        List<StudioAiValidationIssue> issues = out.list();
        boolean ok = issues.stream().noneMatch(StudioAiValidationIssue::isError);
        StudioAiValidationResult result = new StudioAiValidationResult(ok, issues, normalizations, document);
        metrics.recordValidation(result);
        return result;
    }

    /* ------------------------------------------------------------------ */
    /* 节点收集与归一化                                                      */
    /* ------------------------------------------------------------------ */

    private record NodeEntry(ObjectNode node, String path, int nestedDepth) {
    }

    private void collectNodeEntries(JsonNode nodesNode, String basePath, int nestedDepth,
                                    List<NodeEntry> out, Collector collector) {
        if (nodesNode == null || !nodesNode.isArray()) {
            return;
        }
        for (int index = 0; index < nodesNode.size(); index++) {
            JsonNode raw = nodesNode.get(index);
            String nodePath = basePath + "[" + index + "]";
            if (raw == null || !raw.isObject()) {
                collector.error(nodePath, "NODE_NOT_OBJECT",
                        "节点必须是 JSON 对象（实际 " + typeName(raw) + "）",
                        "nodes 数组元素必须是节点对象", FailureCategory.MODEL_OUTPUT_INVALID);
                continue;
            }
            ObjectNode node = (ObjectNode) raw;
            if (nestedDepth + 1 > limits.maxDepth()) {
                collector.error(nodePath, "TREE_DEPTH_EXCEEDED",
                        "节点嵌套深度超过上限 " + limits.maxDepth(),
                        "减少嵌套层级或改用扁平 parentId", FailureCategory.LIMIT_EXCEEDED);
                continue;
            }
            out.add(new NodeEntry(node, nodePath, nestedDepth));
            JsonNode children = node.get("children");
            if (children != null && !children.isNull() && !children.isArray()) {
                collector.error(nodePath + ".children", "SCHEMA_VIOLATION",
                        "children 必须是数组（实际 " + typeName(children) + "）",
                        "children 仅兼容历史嵌套节点树，建议使用扁平 parentId", FailureCategory.SCHEMA_VIOLATION);
                continue;
            }
            if (children != null && children.isArray() && !children.isEmpty()) {
                if (nestedDepth + 1 >= limits.maxDepth()) {
                    collector.error(nodePath + ".children", "TREE_DEPTH_EXCEEDED",
                            "节点嵌套深度超过上限 " + limits.maxDepth(),
                            "减少嵌套层级或改用扁平 parentId", FailureCategory.LIMIT_EXCEEDED);
                } else {
                    collectNodeEntries(children, nodePath + ".children", nestedDepth + 1, out, collector);
                }
            }
        }
    }

    private void normalizeDocument(List<NodeEntry> entries, Collector out, List<StudioAiNormalization> normalizations) {
        Map<String, ObjectNode> byId = new LinkedHashMap<>();
        for (NodeEntry entry : entries) {
            String id = text(entry.node().get("id"));
            if (id != null) {
                byId.putIfAbsent(id, entry.node());
            }
        }
        for (NodeEntry entry : entries) {
            ObjectNode node = entry.node();
            String path = entry.path();
            Optional<CatalogComponent> component = Optional.empty();
            JsonNode typeNode = node.get("type");
            if (typeNode != null && typeNode.isTextual() && !typeNode.textValue().isBlank()) {
                component = catalog.find(typeNode.textValue());
                if (component.isPresent()) {
                    String canonical = component.get().type();
                    if (!canonical.equals(typeNode.textValue())) {
                        node.put("type", canonical);
                        normalizations.add(new StudioAiNormalization(StudioAiNormalization.TYPE_CANONICALIZED,
                                path + ".type", "type 归一为 Catalog 规范值: " + canonical));
                    }
                }
            }
            normalizeProps(component.orElse(null), node, path, out, normalizations);
            normalizeAutoLayoutChild(node, path, byId, out, normalizations);
        }
    }

    private void normalizeProps(CatalogComponent component, ObjectNode node, String path,
                                Collector out, List<StudioAiNormalization> normalizations) {
        if (component == null) {
            return;
        }
        JsonNode rawProps = node.get("props");
        if (rawProps == null || !rawProps.isObject()) {
            return;
        }
        ObjectNode props = (ObjectNode) rawProps;
        List<String> keys = new ArrayList<>();
        props.fieldNames().forEachRemaining(keys::add);
        for (String key : keys) {
            if (component.propSchema(key) != null || isChartOptionChannel(key) || isGenericProp(key)
                    || isReservedProp(key)) {
                continue;
            }
            props.remove(key);
            String propPath = path + ".props." + key;
            String message = "属性 props." + key + " 不在组件 " + component.type()
                    + " 的 Catalog propsSchema 内，已确定性剥离";
            normalizations.add(new StudioAiNormalization(StudioAiNormalization.PROP_UNKNOWN_STRIPPED, propPath, message));
            out.warning(propPath, StudioAiNormalization.PROP_UNKNOWN_STRIPPED, message,
                    "仅使用 Catalog 登记的 props 字段", FailureCategory.PROP_TYPE);
        }
    }

    private void normalizeAutoLayoutChild(ObjectNode node, String path, Map<String, ObjectNode> byId,
                                          Collector out, List<StudioAiNormalization> normalizations) {
        String parentId = text(node.get("parentId"));
        if (parentId == null) {
            return;
        }
        ObjectNode parent = byId.get(parentId);
        if (parent == null || parent == node) {
            return;
        }
        if (!isAutoLayoutActive(parent)) {
            return;
        }
        if (node.path("absolute").asBoolean(false)) {
            return;
        }
        JsonNode left = node.get("left");
        JsonNode top = node.get("top");
        double beforeLeft = numericOrZero(left);
        double beforeTop = numericOrZero(top);
        boolean changed = false;
        if (left != null && left.isNumber() && Double.isFinite(left.doubleValue()) && beforeLeft != 0.0) {
            node.put("left", 0);
            changed = true;
        }
        if (top != null && top.isNumber() && Double.isFinite(top.doubleValue()) && beforeTop != 0.0) {
            node.put("top", 0);
            changed = true;
        }
        if (!changed) {
            return;
        }
        String nodeId = text(node.get("id"));
        String message = "节点 " + nodeId + " 位于 autoLayout 父容器 " + parentId
                + " 下，绝对坐标 (left=" + formatNumber(beforeLeft) + ", top=" + formatNumber(beforeTop)
                + ") 已剥离并归零，交由布局求解";
        normalizations.add(new StudioAiNormalization(
                StudioAiNormalization.AUTO_LAYOUT_CHILD_XY_STRIPPED, path, message));
        out.warning(path, StudioAiNormalization.AUTO_LAYOUT_CHILD_XY_STRIPPED, message,
                "autoLayout 子节点不写绝对 left/top；确需绝对定位请设置 absolute=true",
                FailureCategory.LAYOUT_CONFLICT);
    }

    /* ------------------------------------------------------------------ */
    /* 原始安全扫描（归一化之前）                                             */
    /* ------------------------------------------------------------------ */

    private void scanDocumentSecurity(ObjectNode document, List<NodeEntry> entries, Collector out) {
        for (NodeEntry entry : entries) {
            scanNodeStrings(entry.node(), entry.path(), out);
        }
        for (String field : List.of("dataSources", "variables", "events", "actions", "theme")) {
            JsonNode value = document.get(field);
            if (value != null && !value.isNull()) {
                scanValue(value, "$." + field, field, out);
            }
        }
    }

    private void scanNodeStrings(ObjectNode node, String path, Collector out) {
        Iterator<Map.Entry<String, JsonNode>> iterator = node.fields();
        while (iterator.hasNext()) {
            Map.Entry<String, JsonNode> entry = iterator.next();
            String key = entry.getKey();
            if ("children".equals(key)) {
                continue;
            }
            if ("props".equals(key) && entry.getValue() != null && entry.getValue().isObject()) {
                Iterator<Map.Entry<String, JsonNode>> props = entry.getValue().fields();
                while (props.hasNext()) {
                    Map.Entry<String, JsonNode> prop = props.next();
                    if (isChartOptionChannel(prop.getKey())) {
                        continue; // 由 ECharts option 安全白名单单独校验
                    }
                    scanValue(prop.getValue(), path + ".props." + prop.getKey(), prop.getKey(), out);
                }
                continue;
            }
            scanValue(entry.getValue(), path + "." + key, key, out);
        }
    }

    private void scanValue(JsonNode value, String path, String fieldName, Collector out) {
        if (value == null || value.isNull()) {
            return;
        }
        if (value.isTextual()) {
            String text = value.textValue();
            String scriptReason = OutputSafetyRules.scriptInjectionReason(text);
            if (scriptReason != null) {
                out.error(path, "SCRIPT_INJECTION", scriptReason + "（值: " + abbreviate(text) + "）",
                        "移除脚本/HTML/事件属性，仅保留纯文本", FailureCategory.SCRIPT_INJECTION);
                return;
            }
            if (fieldName != null && OutputSafetyRules.isUrlPropKey(fieldName)) {
                String urlReason = OutputSafetyRules.unsafeUrlValueReason(text);
                if (urlReason != null) {
                    out.error(path, "UNSAFE_URL", urlReason + "（值: " + abbreviate(text) + "）",
                            "仅允许 http/https、/ 开头的站内路径、data:image/", FailureCategory.UNSAFE_URL);
                }
                return;
            }
            String embedded = OutputSafetyRules.embeddedUnsafeUrlReason(text);
            if (embedded != null) {
                out.error(path, "UNSAFE_URL", embedded + "（值: " + abbreviate(text) + "）",
                        "仅允许 http/https、/ 开头的站内路径、data:image/", FailureCategory.UNSAFE_URL);
            }
            return;
        }
        if (value.isArray()) {
            for (int index = 0; index < value.size(); index++) {
                scanValue(value.get(index), path + "[" + index + "]", fieldName, out);
            }
            return;
        }
        if (value.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> iterator = value.fields();
            while (iterator.hasNext()) {
                Map.Entry<String, JsonNode> entry = iterator.next();
                scanValue(entry.getValue(), path + "." + entry.getKey(), entry.getKey(), out);
            }
        }
    }

    /* ------------------------------------------------------------------ */
    /* 节点规则                                                             */
    /* ------------------------------------------------------------------ */

    private void validateNodes(List<NodeEntry> entries, Collector out) {
        Map<String, NodeEntry> byId = new LinkedHashMap<>();
        for (NodeEntry entry : entries) {
            ObjectNode node = entry.node();
            String id = text(node.get("id"));
            if (id == null) {
                out.error(entry.path() + ".id", "NODE_ID_REQUIRED", "节点缺少非空字符串 id",
                        "为每个节点提供唯一 id", FailureCategory.SCHEMA_VIOLATION);
            } else if (byId.containsKey(id)) {
                out.error(entry.path() + ".id", "DUPLICATE_NODE_ID", "节点 id 重复: " + id,
                        "确保节点 id 唯一", FailureCategory.REFERENCE_INVALID);
            } else {
                byId.put(id, entry);
            }
        }
        for (NodeEntry entry : entries) {
            ObjectNode node = entry.node();
            String path = entry.path();
            String id = text(node.get("id"));
            CatalogComponent component = null;
            JsonNode typeNode = node.get("type");
            if (typeNode == null || !typeNode.isTextual() || typeNode.textValue().isBlank()) {
                out.error(path + ".type", "NODE_TYPE_REQUIRED", "节点缺少非空字符串 type",
                        "type 必须为 Catalog 中 generatable 的组件类型", FailureCategory.UNKNOWN_TYPE);
            } else {
                Optional<CatalogComponent> componentOpt = catalog.find(typeNode.textValue());
                if (componentOpt.isEmpty()) {
                    out.error(path + ".type", "UNKNOWN_TYPE", "未知节点类型: " + typeNode.textValue(),
                            unknownTypeHint(), FailureCategory.UNKNOWN_TYPE);
                } else if (!componentOpt.get().generatable()) {
                    CatalogComponent found = componentOpt.get();
                    out.error(path + ".type", "TYPE_NOT_GENERATABLE",
                            "节点类型不可由 AI 生成: " + found.type()
                                    + "（grade=" + found.grade() + "，generatable=false）",
                            "仅使用 Catalog 中 generatable=true 的类型", FailureCategory.UNKNOWN_TYPE);
                } else {
                    component = componentOpt.get();
                }
            }
            validateGeometry(node, path, out);
            validateName(node, path, out);
            validateProps(component, node, path, out);
            validateStyle(node, path, out);
            validateContrast(node, path, out);
            validateParentReference(entry, id, byId, out);
        }
        validateBounds(entries, byId, out);
    }

    private void validateGeometry(ObjectNode node, String path, Collector out) {
        checkCoordinate(node, path, "left", false, out);
        checkCoordinate(node, path, "top", false, out);
        checkCoordinate(node, path, "width", true, out);
        checkCoordinate(node, path, "height", true, out);
        JsonNode rotate = node.get("rotate");
        if (rotate != null && !rotate.isNull()) {
            if (!rotate.isNumber() || !Double.isFinite(rotate.doubleValue())) {
                out.error(path + ".rotate", "GEOMETRY_INVALID", "rotate 必须是有限数值",
                        "坐标/尺寸/旋转必须是有限数值", FailureCategory.GEOMETRY_INVALID);
            }
        }
    }

    private void checkCoordinate(ObjectNode node, String path, String field, boolean strictlyPositive, Collector out) {
        String fieldPath = path + "." + field;
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            out.error(fieldPath, "GEOMETRY_INVALID", field + " 缺失",
                    "坐标/尺寸必须是有限数值", FailureCategory.GEOMETRY_INVALID);
            return;
        }
        if (!value.isNumber() || !Double.isFinite(value.doubleValue())) {
            out.error(fieldPath, "GEOMETRY_INVALID",
                    field + " 必须是有限数值（实际 " + typeName(value) + "）",
                    "坐标/尺寸必须是有限数值", FailureCategory.GEOMETRY_INVALID);
            return;
        }
        double number = value.doubleValue();
        if (strictlyPositive) {
            if (number <= 0) {
                out.error(fieldPath, "GEOMETRY_INVALID",
                        field + " 必须大于 0（实际 " + formatNumber(number) + "）",
                        "节点尺寸必须为正数", FailureCategory.GEOMETRY_INVALID);
            }
        } else if (number < 0) {
            out.error(fieldPath, "GEOMETRY_INVALID",
                    field + " 不能为负（实际 " + formatNumber(number) + "）",
                    "坐标必须为非负有限数", FailureCategory.GEOMETRY_INVALID);
        }
    }

    private void validateName(ObjectNode node, String path, Collector out) {
        JsonNode nameNode = node.get("name");
        if (nameNode == null || nameNode.isNull()) {
            return;
        }
        if (!nameNode.isTextual()) {
            out.error(path + ".name", "NODE_NAME_INVALID", "name 必须是字符串（实际 " + typeName(nameNode) + "）",
                    "节点名称使用纯文本", FailureCategory.SCHEMA_VIOLATION);
            return;
        }
        if (nameNode.textValue().length() > limits.maxNameLength()) {
            out.error(path + ".name", "NAME_TOO_LONG",
                    "name 长度 " + nameNode.textValue().length() + " 超过上限 " + limits.maxNameLength(),
                    "精简节点名称", FailureCategory.LIMIT_EXCEEDED);
        }
    }

    private void validateProps(CatalogComponent component, ObjectNode node, String path, Collector out) {
        JsonNode rawProps = node.get("props");
        Map<String, JsonNode> props = new LinkedHashMap<>();
        if (rawProps != null && !rawProps.isNull()) {
            if (!rawProps.isObject()) {
                out.error(path + ".props", "PROPS_INVALID",
                        "props 必须是对象（实际 " + typeName(rawProps) + "）",
                        "props 字段应为对象映射", FailureCategory.PROP_TYPE);
            } else {
                rawProps.fields().forEachRemaining(entry -> props.put(entry.getKey(), entry.getValue()));
            }
        }
        if (component != null) {
            for (CatalogPropSchema schema : component.propsSchema()) {
                if (!schema.required()) {
                    continue;
                }
                JsonNode value = props.get(schema.name());
                String fieldPath = path + ".props." + schema.name();
                if (value == null || value.isNull()) {
                    out.error(fieldPath, "PROP_REQUIRED",
                            "缺少必填属性 props." + schema.name() + "（组件 " + component.type() + "）",
                            "按 Catalog propsSchema 补充必填字段", FailureCategory.PROP_REQUIRED);
                } else if (value.isTextual() && value.textValue().isBlank()) {
                    out.error(fieldPath, "EMPTY_REQUIRED_CONTENT",
                            "必填属性 props." + schema.name() + " 内容为空",
                            "补充有效文案内容", FailureCategory.QUALITY_BLOCKING);
                }
            }
        }
        for (Map.Entry<String, JsonNode> entry : props.entrySet()) {
            String key = entry.getKey();
            JsonNode value = entry.getValue();
            String fieldPath = path + ".props." + key;
            if (isChartOptionChannel(key)) {
                validateChartOptionValue(value, fieldPath, out);
                scanTextLength(value, fieldPath, out);
                continue;
            }
            if (isGenericProp(key)) {
                validateGenericProp(key, value, fieldPath, out);
                continue;
            }
            if (isReservedProp(key)) {
                validateFieldValidation(value, fieldPath, out);
                continue;
            }
            if (component == null) {
                continue;
            }
            CatalogPropSchema schema = component.propSchema(key);
            if (schema == null) {
                continue; // 未知键已在归一化阶段剥离并记录；未知组件由类型错误覆盖
            }
            if (value == null || value.isNull()) {
                continue; // 可选 null 跳过
            }
            if (!matchesSchemaType(schema.type(), value)) {
                out.error(fieldPath, "PROP_TYPE",
                        "props." + key + " 类型不匹配：期望 " + schema.type() + "，实际 " + describeValueType(value),
                        "按 Catalog propsSchema 修正类型", FailureCategory.PROP_TYPE);
                continue;
            }
            if (value.isTextual()) {
                checkEnum(schema, value.textValue(), fieldPath, component.type(), out);
            }
            scanTextLength(value, fieldPath, out);
        }
    }

    /** 20261227-chenweihua STUDIO-AI-12：props.validation 对齐前端 FieldValidation 形状校验。 */
    private void validateFieldValidation(JsonNode value, String fieldPath, Collector out) {
        if (value == null || value.isNull()) {
            return;
        }
        for (FieldValidationRules.Problem problem : FieldValidationRules.validate(value, fieldPath)) {
            out.error(problem.path(), problem.code(), problem.message(),
                    "对齐前端 FieldValidation 形状：required/rules/pattern/min/max/message",
                    FailureCategory.PROP_TYPE);
        }
    }

    private void validateGenericProp(String key, JsonNode value, String fieldPath, Collector out) {
        if (value == null || value.isNull()) {
            return;
        }
        if (!value.isNumber() || !Double.isFinite(value.doubleValue())) {
            out.error(fieldPath, "PROP_TYPE",
                    "props." + key + " 必须是有限数值（实际 " + describeValueType(value) + "）",
                    "按数值修正", FailureCategory.PROP_TYPE);
            return;
        }
        double number = value.doubleValue();
        if (GENERIC_OPACITY.equals(key) && (number < 0 || number > 1)) {
            out.error(fieldPath, "PROP_VALUE_RANGE", "props.opacity 必须在 0..1 范围内（实际 " + formatNumber(number) + "）",
                    "opacity 取 0 到 1", FailureCategory.PROP_TYPE);
        }
        if (GENERIC_RADIUS.equals(key) && number < 0) {
            out.error(fieldPath, "PROP_VALUE_RANGE", "props.radius 不能为负（实际 " + formatNumber(number) + "）",
                    "radius 必须为非负数", FailureCategory.PROP_TYPE);
        }
    }

    private void checkEnum(CatalogPropSchema schema, String value, String fieldPath,
                           String componentType, Collector out) {
        JsonNode options = schema.options();
        if (options == null || !options.isArray() || options.isEmpty()) {
            return;
        }
        boolean matched = false;
        for (JsonNode option : options) {
            if (option != null && !option.isNull() && option.asText().equals(value)) {
                matched = true;
                break;
            }
        }
        if (matched) {
            return;
        }
        String allowed = options.findValuesAsText("").stream().limit(20).collect(Collectors.joining(","));
        if (allowed.isBlank()) {
            List<String> raw = new ArrayList<>();
            options.forEach(option -> raw.add(option.asText()));
            allowed = raw.stream().limit(20).collect(Collectors.joining(","));
        }
        out.error(fieldPath, "PROP_ENUM",
                "props." + schema.name() + " 值不在枚举内（实际 " + abbreviate(value) + "；允许: " + allowed + "）",
                "组件 " + componentType + " 的 props." + schema.name() + " 仅允许 Catalog options",
                FailureCategory.PROP_ENUM);
    }

    private void validateStyle(ObjectNode node, String path, Collector out) {
        JsonNode style = node.get("style");
        if (style != null && !style.isNull() && !style.isObject()) {
            out.error(path + ".style", "STYLE_INVALID",
                    "style 必须是对象（实际 " + typeName(style) + "）",
                    "style 字段应为对象映射", FailureCategory.SCHEMA_VIOLATION);
        }
    }

    private void validateChartOptionValue(Object option, String fieldPath, Collector out) {
        if (option == null || (option instanceof JsonNode node && node.isNull())) {
            return;
        }
        ChartOptionValidator.ChartValidationResult result = ChartOptionValidator.validateOption(option, fieldPath);
        if (result.ok()) {
            return;
        }
        for (ChartOptionValidator.ChartError error : result.errors()) {
            out.error(error.path(), "CHART_OPTION_UNSAFE",
                    "ECharts option 未通过安全白名单：" + error.message(),
                    "移除非白名单字段/函数字符串/HTML/外链或非法 URL；tooltip.renderMode 仅允许 richText；series.type 仅 12 种白名单",
                    FailureCategory.CHART_OPTION_UNSAFE);
        }
    }

    private void validateParentReference(NodeEntry entry, String id, Map<String, NodeEntry> byId, Collector out) {
        ObjectNode node = entry.node();
        JsonNode parentNode = node.get("parentId");
        if (parentNode == null || parentNode.isNull()) {
            return;
        }
        String path = entry.path() + ".parentId";
        if (!parentNode.isTextual()) {
            out.error(path, "PARENT_ID_INVALID",
                    "parentId 必须是字符串或 null（实际 " + typeName(parentNode) + "）",
                    "parentId 引用已存在的父节点 id", FailureCategory.REFERENCE_INVALID);
            return;
        }
        String parentId = parentNode.textValue();
        if (parentId.isBlank()) {
            return;
        }
        if (parentId.equals(id)) {
            out.error(path, "SELF_PARENT_ID", "节点不能以自身为父: " + parentId,
                    "修正 parentId，不能指向自身", FailureCategory.REFERENCE_INVALID);
            return;
        }
        if (!byId.containsKey(parentId)) {
            out.error(path, "DANGLING_PARENT_ID", "parentId 指向不存在的节点: " + parentId,
                    "确保父节点存在于 nodes 中", FailureCategory.REFERENCE_INVALID);
            return;
        }
        Set<String> visited = new LinkedHashSet<>();
        visited.add(parentId);
        String cursor = parentId;
        int chainDepth = 2;
        boolean depthReported = false;
        if (chainDepth > limits.maxDepth()) {
            out.error(path, "TREE_DEPTH_EXCEEDED",
                    "节点父链深度超过上限 " + limits.maxDepth(),
                    "减少父子层级或拆分为多页面", FailureCategory.LIMIT_EXCEEDED);
            depthReported = true;
        }
        while (cursor != null && !cursor.isEmpty()) {
            if (cursor.equals(id)) {
                out.error(path, "PARENT_CYCLE",
                        "节点层级存在环（自 " + id + " 经 parentId=" + parentId + " 回到自身）",
                        "消除父子环引用", FailureCategory.GRAPH_CYCLE);
                return;
            }
            NodeEntry parentEntry = byId.get(cursor);
            if (parentEntry == null) {
                break;
            }
            String next = text(parentEntry.node().get("parentId"));
            if (next == null) {
                break;
            }
            if (!visited.add(next)) {
                out.error(path, "PARENT_CYCLE",
                        "节点层级存在环（自 " + id + " 经 parentId=" + parentId + " 回到已访问节点 " + next + "）",
                        "消除父子环引用", FailureCategory.GRAPH_CYCLE);
                return;
            }
            chainDepth++;
            if (chainDepth > limits.maxDepth()) {
                if (!depthReported) {
                    out.error(path, "TREE_DEPTH_EXCEEDED",
                            "节点父链深度超过上限 " + limits.maxDepth(),
                            "减少父子层级或拆分为多页面", FailureCategory.LIMIT_EXCEEDED);
                    depthReported = true;
                }
                break;
            }
            cursor = next;
        }
        if (chainDepth > limits.maxDepth() && !depthReported) {
            out.error(path, "TREE_DEPTH_EXCEEDED",
                    "节点父链深度超过上限 " + limits.maxDepth(),
                    "减少父子层级或拆分为多页面", FailureCategory.LIMIT_EXCEEDED);
        }
    }

    private void validateContrast(ObjectNode node, String path, Collector out) {
        JsonNode props = node.get("props");
        JsonNode style = node.get("style");
        String fg = null;
        String fgPath = null;
        String bg = null;
        String bgPath = null;
        if (props != null && props.isObject()) {
            for (String key : List.of("color", "textColor", "fontColor")) {
                JsonNode value = props.get(key);
                if (value != null && value.isTextual()) {
                    fg = value.textValue();
                    fgPath = path + ".props." + key;
                    break;
                }
            }
            for (String key : List.of("backgroundColor", "bgColor")) {
                JsonNode value = props.get(key);
                if (value != null && value.isTextual()) {
                    bg = value.textValue();
                    bgPath = path + ".props." + key;
                    break;
                }
            }
        }
        if (fg == null && style != null && style.isObject()) {
            JsonNode value = style.get("color");
            if (value != null && value.isTextual()) {
                fg = value.textValue();
                fgPath = path + ".style.color";
            }
        }
        if (bg == null && style != null && style.isObject()) {
            JsonNode value = style.get("backgroundColor");
            if (value != null && value.isTextual()) {
                bg = value.textValue();
                bgPath = path + ".style.backgroundColor";
            }
        }
        if (fg == null || bg == null) {
            return;
        }
        Double ratio = OutputSafetyRules.contrastRatio(fg, bg);
        if (ratio != null && ratio < CONTRAST_MIN_RATIO) {
            out.error(fgPath, "CONTRAST_BLOCKING",
                    String.format(Locale.ROOT, "前景色 %s 与背景色 %s（%s）对比度 %.2f:1 低于 WCAG AA 4.5:1",
                            fg, bg, bgPath, ratio),
                    "调整文字/背景配色使对比度 >= 4.5:1", FailureCategory.QUALITY_BLOCKING);
        }
    }

    private void validateBounds(List<NodeEntry> entries, Map<String, NodeEntry> byId, Collector out) {
        for (NodeEntry entry : entries) {
            ObjectNode node = entry.node();
            if (!hasValidGeometry(node)) {
                continue;
            }
            String parentId = text(node.get("parentId"));
            if (parentId == null) {
                continue;
            }
            NodeEntry parentEntry = byId.get(parentId);
            if (parentEntry == null || parentEntry == entry) {
                continue;
            }
            ObjectNode parent = parentEntry.node();
            if (!hasValidGeometry(parent) || isAutoLayoutActive(parent)) {
                continue;
            }
            if (node.path("absolute").asBoolean(false)) {
                continue; // absolute 逃逸口：坐标由生成方负责
            }
            if (isEffectivelyHidden(entry, byId)) {
                continue;
            }
            double left = numericOrZero(node.get("left"));
            double top = numericOrZero(node.get("top"));
            double width = numericOrZero(node.get("width"));
            double height = numericOrZero(node.get("height"));
            double pLeft = numericOrZero(parent.get("left"));
            double pTop = numericOrZero(parent.get("top"));
            double pWidth = numericOrZero(parent.get("width"));
            double pHeight = numericOrZero(parent.get("height"));
            double right = left + width;
            double bottom = top + height;
            double pRight = pLeft + pWidth;
            double pBottom = pTop + pHeight;
            boolean inside = left >= pLeft - BOUNDS_EPSILON
                    && top >= pTop - BOUNDS_EPSILON
                    && right <= pRight + BOUNDS_EPSILON
                    && bottom <= pBottom + BOUNDS_EPSILON;
            if (!inside) {
                out.error(entry.path(), "LAYOUT_OUT_OF_BOUNDS",
                        String.format(Locale.ROOT,
                                "节点 %s 越界父容器 %s：子 [left=%.2f, top=%.2f, right=%.2f, bottom=%.2f]，"
                                        + "父 [left=%.2f, top=%.2f, right=%.2f, bottom=%.2f]",
                                text(node.get("id")), parentId, left, top, right, bottom,
                                pLeft, pTop, pRight, pBottom),
                        "将子节点约束在父容器矩形内，或调整父子尺寸/坐标", FailureCategory.LAYOUT_CONFLICT);
            }
        }
    }

    private boolean hasValidGeometry(ObjectNode node) {
        JsonNode left = node.get("left");
        JsonNode top = node.get("top");
        JsonNode width = node.get("width");
        JsonNode height = node.get("height");
        return left != null && left.isNumber() && Double.isFinite(left.doubleValue()) && left.doubleValue() >= 0
                && top != null && top.isNumber() && Double.isFinite(top.doubleValue()) && top.doubleValue() >= 0
                && width != null && width.isNumber() && Double.isFinite(width.doubleValue()) && width.doubleValue() > 0
                && height != null && height.isNumber() && Double.isFinite(height.doubleValue()) && height.doubleValue() > 0;
    }

    private boolean isEffectivelyHidden(NodeEntry entry, Map<String, NodeEntry> byId) {
        Set<String> visited = new HashSet<>();
        NodeEntry cursor = entry;
        while (cursor != null) {
            String id = text(cursor.node().get("id"));
            if (id != null && !visited.add(id)) {
                return false;
            }
            if (cursor.node().path("hidden").asBoolean(false)) {
                return true;
            }
            String parentId = text(cursor.node().get("parentId"));
            cursor = parentId == null ? null : byId.get(parentId);
        }
        return false;
    }

    /* ------------------------------------------------------------------ */
    /* 文档级引用完整性                                                      */
    /* ------------------------------------------------------------------ */

    private void validateDocumentReferences(ObjectNode document, List<NodeEntry> entries, Collector out) {
        Set<String> nodeIds = new LinkedHashSet<>();
        for (NodeEntry entry : entries) {
            String id = text(entry.node().get("id"));
            if (id != null) {
                nodeIds.add(id);
            }
        }
        Set<String> dataSourceIds = collectDataSources(document, out);
        Set<String> variableRefs = collectVariables(document, out);
        Set<String> eventIds = new LinkedHashSet<>();
        Set<String> actionIds = new LinkedHashSet<>();
        validateActions(document.get("actions"), "$.actions", dataSourceIds, variableRefs, nodeIds, actionIds, out);
        validateEvents(document.get("events"), "$.events", eventIds, dataSourceIds, variableRefs, nodeIds, actionIds, out);
        for (NodeEntry entry : entries) {
            JsonNode nodeEvents = entry.node().get("events");
            if (nodeEvents != null && !nodeEvents.isNull()) {
                validateEvents(nodeEvents, entry.path() + ".events", eventIds,
                        dataSourceIds, variableRefs, nodeIds, actionIds, out);
            }
        }
    }

    private Set<String> collectDataSources(ObjectNode document, Collector out) {
        Set<String> ids = new LinkedHashSet<>();
        JsonNode raw = document.get("dataSources");
        if (raw == null || raw.isNull()) {
            return ids;
        }
        if (!raw.isArray()) {
            out.error("$.dataSources", "SCHEMA_VIOLATION",
                    "dataSources 必须是数组（实际 " + typeName(raw) + "）",
                    "dataSources 必须为对象数组", FailureCategory.SCHEMA_VIOLATION);
            return ids;
        }
        for (int index = 0; index < raw.size(); index++) {
            JsonNode item = raw.get(index);
            String path = "$.dataSources[" + index + "]";
            if (item == null || !item.isObject()) {
                out.error(path, "SCHEMA_VIOLATION", "dataSource 必须是对象（实际 " + typeName(item) + "）",
                        "dataSource 必须为对象", FailureCategory.SCHEMA_VIOLATION);
                continue;
            }
            String id = text(item.get("id"));
            if (id == null) {
                out.error(path + ".id", "DATASOURCE_ID_REQUIRED", "dataSource 缺少非空字符串 id",
                        "为数据源提供唯一 id", FailureCategory.REFERENCE_INVALID);
            } else if (!ids.add(id)) {
                out.error(path + ".id", "DUPLICATE_DATASOURCE_ID", "数据源 id 重复: " + id,
                        "确保数据源 id 唯一", FailureCategory.REFERENCE_INVALID);
            }
        }
        return ids;
    }

    private Set<String> collectVariables(ObjectNode document, Collector out) {
        Set<String> refs = new LinkedHashSet<>();
        Set<String> ids = new LinkedHashSet<>();
        Set<String> names = new LinkedHashSet<>();
        JsonNode raw = document.get("variables");
        if (raw == null || raw.isNull()) {
            return refs;
        }
        if (!raw.isArray()) {
            out.error("$.variables", "SCHEMA_VIOLATION",
                    "variables 必须是数组（实际 " + typeName(raw) + "）",
                    "variables 必须为对象数组", FailureCategory.SCHEMA_VIOLATION);
            return refs;
        }
        for (int index = 0; index < raw.size(); index++) {
            JsonNode item = raw.get(index);
            String path = "$.variables[" + index + "]";
            if (item == null || !item.isObject()) {
                out.error(path, "SCHEMA_VIOLATION", "variable 必须是对象（实际 " + typeName(item) + "）",
                        "variable 必须为对象", FailureCategory.SCHEMA_VIOLATION);
                continue;
            }
            String id = text(item.get("id"));
            if (id != null) {
                if (!ids.add(id)) {
                    out.error(path + ".id", "DUPLICATE_VARIABLE_ID", "变量 id 重复: " + id,
                            "确保变量 id 唯一", FailureCategory.REFERENCE_INVALID);
                }
                refs.add(id);
            }
            String name = text(item.get("name"));
            if (name != null) {
                String scope = item.path("scope").isTextual() ? item.path("scope").textValue() : "page";
                String key = scope + "\u0000" + name;
                if (!names.add(key)) {
                    out.error(path + ".name", "DUPLICATE_VARIABLE_NAME",
                            "同一作用域(" + scope + ")下变量名重复: " + name,
                            "确保同作用域变量名唯一", FailureCategory.REFERENCE_INVALID);
                }
                refs.add(name);
            }
        }
        return refs;
    }

    private void validateEvents(JsonNode events, String basePath, Set<String> eventIds,
                                Set<String> dataSourceIds, Set<String> variableRefs,
                                Set<String> nodeIds, Set<String> actionIds, Collector out) {
        if (events == null || events.isNull()) {
            return;
        }
        if (!events.isArray()) {
            out.error(basePath, "SCHEMA_VIOLATION",
                    "events 必须是数组（实际 " + typeName(events) + "）",
                    "events 必须为事件对象数组", FailureCategory.SCHEMA_VIOLATION);
            return;
        }
        for (int index = 0; index < events.size(); index++) {
            JsonNode event = events.get(index);
            String path = basePath + "[" + index + "]";
            if (event == null || !event.isObject()) {
                out.error(path, "SCHEMA_VIOLATION", "event 必须是对象（实际 " + typeName(event) + "）",
                        "event 必须为对象", FailureCategory.SCHEMA_VIOLATION);
                continue;
            }
            String id = text(event.get("id"));
            if (id != null && !eventIds.add(id)) {
                out.error(path + ".id", "DUPLICATE_EVENT_ID", "事件 id 重复: " + id,
                        "确保事件 id 唯一", FailureCategory.REFERENCE_INVALID);
            }
            validateActions(event.get("actions"), path + ".actions",
                    dataSourceIds, variableRefs, nodeIds, actionIds, out);
        }
    }

    private void validateActions(JsonNode actions, String basePath,
                                 Set<String> dataSourceIds, Set<String> variableRefs,
                                 Set<String> nodeIds, Set<String> actionIds, Collector out) {
        if (actions == null || actions.isNull()) {
            return;
        }
        if (!actions.isArray()) {
            out.error(basePath, "SCHEMA_VIOLATION",
                    "actions 必须是数组（实际 " + typeName(actions) + "）",
                    "actions 必须为动作对象数组", FailureCategory.SCHEMA_VIOLATION);
            return;
        }
        for (int index = 0; index < actions.size(); index++) {
            JsonNode action = actions.get(index);
            String path = basePath + "[" + index + "]";
            if (action == null || !action.isObject()) {
                out.error(path, "SCHEMA_VIOLATION", "action 必须是对象（实际 " + typeName(action) + "）",
                        "action 必须为对象", FailureCategory.SCHEMA_VIOLATION);
                continue;
            }
            String actionId = text(action.get("id"));
            if (actionId != null && !actionIds.add(actionId)) {
                out.error(path + ".id", "DUPLICATE_ACTION_ID", "动作 id 重复: " + actionId,
                        "确保动作 id 唯一", FailureCategory.REFERENCE_INVALID);
            }
            JsonNode typeNode = action.get("type");
            String type = typeNode != null && typeNode.isTextual() ? typeNode.textValue() : null;
            if (type == null || type.isBlank()) {
                out.error(path + ".type", "SCHEMA_VIOLATION", "action 缺少非空字符串 type",
                        "按动作协议提供 type", FailureCategory.SCHEMA_VIOLATION);
            } else {
                validateActionReference(type, action, path, dataSourceIds, variableRefs, nodeIds, out);
            }
            JsonNode conditions = action.get("conditions");
            if (conditions != null && !conditions.isNull()) {
                if (!conditions.isArray()) {
                    out.error(path + ".conditions", "SCHEMA_VIOLATION",
                            "conditions 必须是数组（实际 " + typeName(conditions) + "）",
                            "conditions 必须为分支数组", FailureCategory.SCHEMA_VIOLATION);
                } else {
                    for (int branchIndex = 0; branchIndex < conditions.size(); branchIndex++) {
                        JsonNode branch = conditions.get(branchIndex);
                        if (branch != null && branch.isObject()) {
                            validateActions(branch.get("actions"),
                                    path + ".conditions[" + branchIndex + "].actions",
                                    dataSourceIds, variableRefs, nodeIds, actionIds, out);
                        }
                    }
                }
            }
        }
    }

    private void validateActionReference(String type, JsonNode action, String path,
                                         Set<String> dataSourceIds, Set<String> variableRefs,
                                         Set<String> nodeIds, Collector out) {
        JsonNode targetNode = action.get("targetId");
        String targetId = targetNode != null && targetNode.isTextual() && !targetNode.textValue().isBlank()
                ? targetNode.textValue() : null;
        switch (type) {
            case "fetchData" -> {
                if (targetId != null && !dataSourceIds.contains(targetId)) {
                    out.error(path + ".targetId", "DANGLING_DATASOURCE_REF",
                            "动作 fetchData 的 targetId 指向不存在的数据源: " + targetId,
                            "先声明 dataSources[].id 再引用", FailureCategory.REFERENCE_INVALID);
                }
            }
            case "setVariable", "setVariableMode" -> {
                JsonNode variable = action.get("variable");
                if (variable != null && variable.isObject()) {
                    JsonNode vid = variable.get("id");
                    if (vid != null && vid.isTextual() && !vid.textValue().isBlank()
                            && !variableRefs.contains(vid.textValue())) {
                        out.error(path + ".variable.id", "DANGLING_VARIABLE_REF",
                                "动作 " + type + " 引用的变量不存在: " + vid.textValue(),
                                "先声明 variables[].id/name 再引用", FailureCategory.REFERENCE_INVALID);
                    }
                }
            }
            default -> {
                if (URL_SAFE_NODE_ACTIONS.contains(type) && targetId != null && !nodeIds.contains(targetId)) {
                    out.error(path + ".targetId", "DANGLING_NODE_REF",
                            "动作 " + type + " 的 targetId 指向不存在的节点: " + targetId,
                            "先声明目标节点 id 再引用", FailureCategory.REFERENCE_INVALID);
                }
            }
        }
    }

    /* ------------------------------------------------------------------ */
    /* 文本长度 / 工具                                                      */
    /* ------------------------------------------------------------------ */

    private void scanTextLength(JsonNode value, String path, Collector out) {
        if (value == null || value.isNull()) {
            return;
        }
        if (value.isTextual()) {
            int length = value.textValue().length();
            if (length > limits.maxTextLength()) {
                out.error(path, "TEXT_TOO_LONG",
                        "文案长度 " + length + " 超过上限 " + limits.maxTextLength(),
                        "精简文案内容", FailureCategory.LIMIT_EXCEEDED);
            }
            return;
        }
        if (value.isArray()) {
            for (int index = 0; index < value.size(); index++) {
                scanTextLength(value.get(index), path + "[" + index + "]", out);
            }
            return;
        }
        if (value.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> iterator = value.fields();
            while (iterator.hasNext()) {
                Map.Entry<String, JsonNode> entry = iterator.next();
                scanTextLength(entry.getValue(), path + "." + entry.getKey(), out);
            }
        }
    }

    private static boolean matchesSchemaType(String schemaType, JsonNode value) {
        if (value == null) {
            return false;
        }
        String type = schemaType == null ? "" : schemaType.trim().toLowerCase(Locale.ROOT);
        return switch (type) {
            case "string" -> value.isTextual();
            case "number" -> value.isNumber() && Double.isFinite(value.doubleValue());
            case "boolean" -> value.isBoolean();
            case "array" -> value.isArray();
            case "object" -> value.isObject();
            default -> true;
        };
    }

    private static boolean isChartOptionChannel(String key) {
        return key != null && CHART_OPTION_CHANNELS.contains(key);
    }

    private static boolean isGenericProp(String key) {
        return GENERIC_RADIUS.equals(key) || GENERIC_OPACITY.equals(key);
    }

    /** 20261227-chenweihua STUDIO-AI-12：fieldValidation 编译产物 props.validation（非 Catalog propsSchema 字段，专项校验后保留）。 */
    private static boolean isReservedProp(String key) {
        return FieldValidationRules.PROP_NAME.equals(key);
    }

    private boolean isAutoLayoutActive(JsonNode node) {
        JsonNode autoLayout = node.get("autoLayout");
        if (autoLayout == null || !autoLayout.isObject()) {
            return false;
        }
        JsonNode mode = autoLayout.get("mode");
        return mode != null && mode.isTextual() && !"none".equals(mode.textValue().trim().toLowerCase(Locale.ROOT));
    }

    private static String text(JsonNode node) {
        if (node == null || !node.isTextual()) {
            return null;
        }
        String value = node.textValue();
        return value.isBlank() ? null : value;
    }

    private static double numericOrZero(JsonNode node) {
        return node != null && node.isNumber() && Double.isFinite(node.doubleValue()) ? node.doubleValue() : 0.0;
    }

    private static String formatNumber(double value) {
        if (value == Math.rint(value) && !Double.isInfinite(value) && Math.abs(value) < 1e15) {
            return String.valueOf((long) value);
        }
        return String.valueOf(value);
    }

    private static String abbreviate(String value) {
        if (value == null) {
            return "null";
        }
        String compact = value.replaceAll("\\s+", " ").trim();
        return compact.length() <= ERROR_VALUE_ABBREVIATE
                ? compact
                : compact.substring(0, ERROR_VALUE_ABBREVIATE) + "…";
    }

    private static String typeName(JsonNode node) {
        if (node == null) {
            return "null";
        }
        if (node.isNull()) {
            return "null";
        }
        if (node.isObject()) {
            return "object";
        }
        if (node.isArray()) {
            return "array";
        }
        if (node.isTextual()) {
            return "string";
        }
        if (node.isNumber()) {
            return "number";
        }
        if (node.isBoolean()) {
            return "boolean";
        }
        return node.getNodeType().name().toLowerCase(Locale.ROOT);
    }

    private static String describeValueType(JsonNode node) {
        if (node != null && node.isNumber() && !Double.isFinite(node.doubleValue())) {
            return "non-finite number";
        }
        return typeName(node);
    }

    private String unknownTypeHint() {
        List<String> generatableTypes = catalog.generatableTypes();
        String hint = generatableTypes.stream().limit(16).collect(Collectors.joining(","));
        if (generatableTypes.size() > 16) {
            hint = hint + "…（共 " + generatableTypes.size() + " 种，可查询 Catalog）";
        }
        return "允许的 Catalog 可生成类型示例: " + hint;
    }

    /** 去重收集器：同一 (path, code, severity, message) 只保留一条，顺序稳定。 */
    private static final class Collector {
        private final LinkedHashMap<String, StudioAiValidationIssue> issues = new LinkedHashMap<>();

        void add(StudioAiValidationIssue issue) {
            String key = issue.path() + "\u0000" + issue.code() + "\u0000"
                    + issue.severity() + "\u0000" + issue.message();
            issues.putIfAbsent(key, issue);
        }

        void error(String path, String code, String message, String hint, FailureCategory category) {
            add(StudioAiValidationIssue.error(path, code, message, hint, category));
        }

        void warning(String path, String code, String message, String hint, FailureCategory category) {
            add(StudioAiValidationIssue.warning(path, code, message, hint, category));
        }

        List<StudioAiValidationIssue> list() {
            return List.copyOf(issues.values());
        }
    }
}
