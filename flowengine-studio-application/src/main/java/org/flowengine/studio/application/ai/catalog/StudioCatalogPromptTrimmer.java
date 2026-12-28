package org.flowengine.studio.application.ai.catalog;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 确定性 Catalog prompt 裁剪器：
 * 只取 generatable=true 的类型；优先 GENERATABLE 低 tier / 低复杂度，其次 BUSINESS 按 tier 与复杂度，
 * 同级按 type 升序稳定排序；每类输出紧凑摘要（type、名称、props 字段名/类型/默认值、
 * acceptsChildren/childRules/sizeMode、ai.promptHint）；超出字符预算时按稳定前缀截断并在末尾注明未列类型。
 * 同一 Catalog 与预算的两次输出完全一致。
 * 开发日期：2026-12-27
 */
public final class StudioCatalogPromptTrimmer {

    /** 注入 UI_GENERATION system prompt 的默认字符预算（含表头与裁剪说明）。 */
    public static final int DEFAULT_BUDGET_CHARS = 12000;

    private static final int MAX_DEFAULT_CHARS = 16;

    private static final Comparator<CatalogComponent> PRIORITY = Comparator
            .comparingInt((CatalogComponent component) -> StudioCatalog.GRADE_GENERATABLE.equals(component.grade()) ? 0 : 1)
            .thenComparingInt(component -> component.tier() == null ? Integer.MAX_VALUE : component.tier())
            .thenComparingInt(CatalogComponent::complexity)
            .thenComparing(CatalogComponent::type);

    public String trim(StudioCatalog catalog, int budgetChars) {
        Objects.requireNonNull(catalog, "catalog");
        if (budgetChars <= 0) {
            throw new IllegalArgumentException("Catalog prompt 预算必须大于 0: " + budgetChars);
        }
        List<CatalogComponent> candidates = new ArrayList<>(catalog.generatableComponents());
        candidates.sort(PRIORITY);
        String header = "可用组件类型（Catalog " + catalog.schemaVersion() + "，generatable=true，共 "
                + candidates.size() + " 种）：";
        int total = candidates.size();
        if (total == 0) {
            return header.length() <= budgetChars ? header : header.substring(0, budgetChars);
        }
        List<String> lines = new ArrayList<>(total);
        for (CatalogComponent candidate : candidates) {
            lines.add(summaryLine(candidate));
        }
        int best = 0;
        int running = 0;
        for (int k = 1; k <= total; k++) {
            running += lines.get(k - 1).length() + (k == 1 ? 0 : 1);
            boolean truncated = k < total;
            int cost = header.length() + 1 + running + (truncated ? 1 + footer(k, total).length() : 0);
            if (cost <= budgetChars) {
                best = k;
            }
        }
        if (best == 0) {
            String empty = header + "\n" + footer(0, total);
            return empty.length() <= budgetChars ? empty : empty.substring(0, budgetChars);
        }
        StringBuilder out = new StringBuilder(best == total ? header.length() + 1 + running : budgetChars);
        out.append(header).append('\n');
        for (int i = 0; i < best; i++) {
            if (i > 0) {
                out.append('\n');
            }
            out.append(lines.get(i));
        }
        if (best < total) {
            out.append('\n').append(footer(best, total));
        }
        return out.toString();
    }

    /** 单个类型一行紧凑摘要（不换行，稳定输出）。 */
    public String summaryLine(CatalogComponent component) {
        StringBuilder props = new StringBuilder();
        for (CatalogPropSchema prop : component.propsSchema()) {
            if (props.length() > 0) {
                props.append(',');
            }
            props.append(prop.name()).append(':').append(prop.type())
                    .append('=').append(defaultPreview(prop.defaultValue()));
        }
        StringBuilder rules = new StringBuilder("children=").append(component.acceptsChildren() ? "yes" : "no");
        if (component.acceptsChildren()) {
            if (!component.childAllowedTypes().isEmpty()) {
                rules.append(",allow=").append(String.join("/", component.childAllowedTypes()));
            }
            if (component.childMaxChildren() != null) {
                rules.append(",max=").append(component.childMaxChildren());
            }
        }
        String size = "size=" + component.sizeModeDefault() + "[" + String.join("/", component.sizeModeSupported()) + "]";
        return "- " + compact(component.type())
                + "|" + compact(component.displayName())
                + "|" + component.grade()
                + "|tier=" + (component.tier() == null ? "-" : component.tier())
                + "|props=" + (props.length() == 0 ? "-" : props)
                + "|" + rules
                + "|" + size
                + "|" + compact(component.promptHint());
    }

    private static String footer(int listed, int total) {
        return "（已裁剪：仅列出 " + listed + "/" + total + " 种可生成类型，其余 " + (total - listed)
                + " 种未列出；需要时可按 type 查询 Catalog 获取完整 propsSchema）";
    }

    private static String defaultPreview(JsonNode value) {
        if (value == null || value.isNull() || value.isMissingNode()) {
            return "null";
        }
        if (value.isTextual()) {
            String text = compact(value.asText());
            if (text.length() > MAX_DEFAULT_CHARS) {
                text = text.substring(0, MAX_DEFAULT_CHARS) + "…";
            }
            return "\"" + text + "\"";
        }
        if (value.isNumber() || value.isBoolean()) {
            return value.asText();
        }
        String compact = compact(value.toString());
        if (compact.length() > MAX_DEFAULT_CHARS) {
            compact = compact.substring(0, MAX_DEFAULT_CHARS) + "…";
        }
        return compact;
    }

    private static String compact(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('\r', ' ').replace('\n', ' ').trim();
    }
}
