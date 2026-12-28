package org.flowengine.studio.application.ai.catalog;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.domain.ai.AiGeneratedNode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * AI 生成节点 Catalog 校验器：
 * <ul>
 *   <li>type 必须存在于 Catalog（大小写不敏感，归一为快照规范 type）；未知类型拒绝并给出可用类型提示；</li>
 *   <li>generatable=false（DESIGN_ONLY/WHITEBOARD_ONLY）在生成任务中拒绝；</li>
 *   <li>props 对齐 propsSchema：未登记键丢弃并记录日志（与既有 style 白名单归一策略一致）；
 *       已登记字段按 snapshot 的 type 口径（string/number/boolean/array/object）做基本类型校验，不匹配拒绝；
 *       画布通用字段 radius/opacity 为提示契约允许的跨类型字段，按 number 校验并保留。</li>
 * </ul>
 * 开发日期：2026-12-27
 */
@Slf4j
public final class StudioCatalogValidator {

    private static final String GENERIC_RADIUS = "radius";
    private static final String GENERIC_OPACITY = "opacity";
    private static final int UNKNOWN_TYPE_HINT_LIMIT = 16;

    private final StudioCatalog catalog;

    public StudioCatalogValidator(StudioCatalog catalog) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
    }

    public StudioCatalog catalog() {
        return catalog;
    }

    /** 按 type 查询 Catalog 条目（只读校验入口，大小写不敏感）。 */
    public Optional<CatalogComponent> findComponent(String type) {
        return catalog.find(type);
    }

    /** 按 type 取可生成 Catalog 条目；未知或不可生成一律拒绝。 */
    public CatalogComponent requireGeneratable(String type) {
        CatalogComponent component = catalog.find(type)
                .orElseThrow(() -> new IllegalArgumentException(unknownTypeMessage(type)));
        if (!component.generatable()) {
            throw new IllegalArgumentException("节点类型不可由 AI 生成: " + component.type()
                    + "（grade=" + component.grade() + "，generatable=false）；生成任务仅允许 Catalog 中 generatable=true 的类型");
        }
        return component;
    }

    public List<AiGeneratedNode> validateAndNormalize(List<AiGeneratedNode> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            return List.of();
        }
        List<AiGeneratedNode> normalized = new ArrayList<>(nodes.size());
        for (AiGeneratedNode node : nodes) {
            normalized.add(validateAndNormalize(node));
        }
        return List.copyOf(normalized);
    }

    public AiGeneratedNode validateAndNormalize(AiGeneratedNode node) {
        Objects.requireNonNull(node, "node");
        CatalogComponent component = requireGeneratable(node.type());
        Map<String, Object> props = normalizeProps(component, node.id(), node.props());
        return new AiGeneratedNode(
                node.id(),
                component.type(),
                node.parentId(),
                node.name(),
                node.left(),
                node.top(),
                node.width(),
                node.height(),
                node.rotate(),
                node.style(),
                props
        );
    }

    private Map<String, Object> normalizeProps(CatalogComponent component, String nodeId, Map<String, Object> rawProps) {
        Map<String, Object> props = rawProps == null ? Map.of() : rawProps;
        if (props.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> normalized = new LinkedHashMap<>();
        List<String> dropped = new ArrayList<>();
        for (Map.Entry<String, Object> entry : props.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (key == null || key.isBlank() || value == null) {
                dropped.add(String.valueOf(key));
                continue;
            }
            CatalogPropSchema schema = component.propSchema(key);
            if (schema == null) {
                if (GENERIC_RADIUS.equals(key) || GENERIC_OPACITY.equals(key)) {
                    requireType(component, nodeId, key, "number", value);
                    normalized.put(key, value);
                } else {
                    dropped.add(key);
                }
                continue;
            }
            requireType(component, nodeId, key, schema.type(), value);
            normalized.put(key, value);
        }
        if (!dropped.isEmpty()) {
            log.warn("[StudioCatalog] 节点 {}（type={}）丢弃未登记 props 键: {}", nodeId, component.type(), dropped);
        }
        return normalized.isEmpty() ? Map.of() : normalized;
    }

    private static void requireType(CatalogComponent component, String nodeId, String key,
                                    String schemaType, Object value) {
        if (!matchesType(schemaType, value)) {
            throw new IllegalArgumentException("节点 " + nodeId + "（type=" + component.type() + "）的 props." + key
                    + " 类型不匹配: 期望 " + schemaType + "，实际 " + describeType(value));
        }
    }

    private static boolean matchesType(String schemaType, Object value) {
        String type = schemaType == null ? "" : schemaType.trim().toLowerCase(Locale.ROOT);
        return switch (type) {
            case "string" -> value instanceof String;
            case "number" -> value instanceof Number number && Double.isFinite(number.doubleValue());
            case "boolean" -> value instanceof Boolean;
            case "array" -> value instanceof Collection<?> || value.getClass().isArray();
            case "object" -> value instanceof Map<?, ?>;
            default -> true;
        };
    }

    private static String describeType(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof String) {
            return "string";
        }
        if (value instanceof Number) {
            return "number";
        }
        if (value instanceof Boolean) {
            return "boolean";
        }
        if (value instanceof Map<?, ?>) {
            return "object";
        }
        if (value instanceof Collection<?> || value.getClass().isArray()) {
            return "array";
        }
        return value.getClass().getSimpleName();
    }

    private String unknownTypeMessage(String type) {
        List<String> generatableTypes = catalog.generatableTypes();
        String hint = String.join(",", generatableTypes.stream().limit(UNKNOWN_TYPE_HINT_LIMIT).toList());
        if (generatableTypes.size() > UNKNOWN_TYPE_HINT_LIMIT) {
            hint = hint + "…（共 " + generatableTypes.size() + " 种，可查询 Catalog）";
        }
        return "未知节点类型: " + type + "；允许的 Catalog 可生成类型示例: " + hint;
    }
}
