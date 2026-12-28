package org.flowengine.studio.application.ai.context;

import com.fasterxml.jackson.databind.JsonNode;
import org.flowengine.studio.application.ai.catalog.CatalogComponent;
import org.flowengine.studio.application.ai.catalog.CatalogPropSchema;
import org.flowengine.studio.application.ai.catalog.StudioCatalog;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Catalog 两段式注入与检索器：
 * <ol>
 *   <li>紧凑索引：每个 generatable 类型一行（type｜名称｜分组｜关键 props 名称），按优先级确定排序并裁剪到字符预算；</li>
 *   <li>关键词/分组检索：在 generatable=true 类型中按确定性关键词打分（type/名称/分组/分类/props 名/描述/whenToUse/promptHint）
 *       与分组命中排序，返回命中类型列表；</li>
 *   <li>命中详情：列出命中类型的 propsSchema 字段（名称/类型/必填/默认值/选项/说明）与 ai.examples 摘要，预算内确定性裁剪。</li>
 * </ol>
 * 首期不引入向量库，纯分组 + 关键词；同一输入两次输出逐字符一致。
 * 20261227-chenweihua STUDIO-AI-13 WP1
 */
public final class CatalogRetriever {

    /** 与既有 {@code StudioCatalogPromptTrimmer} 一致的确定性优先级。 */
    static final Comparator<CatalogComponent> PRIORITY = Comparator
            .comparingInt((CatalogComponent component) ->
                    StudioCatalog.GRADE_GENERATABLE.equals(component.grade()) ? 0 : 1)
            .thenComparingInt(component -> component.tier() == null ? Integer.MAX_VALUE : component.tier())
            .thenComparingInt(CatalogComponent::complexity)
            .thenComparing(CatalogComponent::type);

    private static final int MAX_OPTIONS = 6;
    private static final int MAX_PROP_DESC_CHARS = 36;
    private static final int MAX_DEFAULT_CHARS = 16;
    private static final int MAX_DETAIL_PROPS = 30;

    private final StudioCatalog catalog;
    private final CatalogExamples examples;
    private final int maxExamples;
    private final int maxIndexProps;

    public CatalogRetriever(StudioCatalog catalog) {
        this(catalog, CatalogExamples.empty(), 1, 8);
    }

    public CatalogRetriever(StudioCatalog catalog, CatalogExamples examples, int maxExamples, int maxIndexProps) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.examples = examples == null ? CatalogExamples.empty() : examples;
        this.maxExamples = Math.max(0, maxExamples);
        this.maxIndexProps = Math.max(1, maxIndexProps);
    }

    public StudioCatalog catalog() {
        return catalog;
    }

    /** 紧凑索引（默认预算 {@link #compactIndex(int)} 传入）；预算必须大于 0。 */
    public String compactIndex(int budgetChars) {
        if (budgetChars <= 0) {
            throw new IllegalArgumentException("Catalog 紧凑索引预算必须大于 0: " + budgetChars);
        }
        List<CatalogComponent> candidates = sortedGeneratable();
        int total = candidates.size();
        String header = "Catalog 紧凑索引（" + catalog.schemaVersion() + "，generatable=true 共 " + total
                + " 种；格式：type|名称|分组|关键props）：";
        if (total == 0) {
            return ContextText.clip(header, budgetChars);
        }
        List<String> lines = new ArrayList<>(total);
        for (CatalogComponent candidate : candidates) {
            lines.add(indexLine(candidate));
        }
        return fitLines(header, lines, budgetChars, truncated -> footer(truncated, total));
    }

    /** 单类型索引行：- type|名称|分组|props=p1,p2,... */
    public String indexLine(CatalogComponent component) {
        List<String> propNames = new ArrayList<>();
        List<CatalogPropSchema> schema = component.propsSchema();
        for (int i = 0; i < schema.size() && propNames.size() < maxIndexProps; i++) {
            propNames.add(ContextText.compact(schema.get(i).name()));
        }
        String props = propNames.isEmpty() ? "-" : String.join(",", propNames);
        if (schema.size() > propNames.size()) {
            props = props + "(+" + (schema.size() - propNames.size()) + ")";
        }
        return "- " + ContextText.compact(component.type())
                + "|" + ContextText.compact(component.displayName())
                + "|" + ContextText.compact(component.group())
                + "|props=" + props;
    }

    /**
     * 关键词/分组检索（OR 语义）：仅搜索 generatable=true 类型；返回 score 降序、优先级升序、type 升序的命中。
     */
    public List<CatalogComponent> retrieve(String query, Collection<String> groups, int limit) {
        if (limit <= 0) {
            return List.of();
        }
        Set<String> tokens = ContextText.tokenize(query);
        String rawLower = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        Set<String> normalizedGroups = new LinkedHashSet<>();
        if (groups != null) {
            for (String group : groups) {
                if (group != null && !group.isBlank()) {
                    normalizedGroups.add(group.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        if (tokens.isEmpty() && normalizedGroups.isEmpty()) {
            return List.of();
        }
        List<Scored> scored = new ArrayList<>();
        for (CatalogComponent component : sortedGeneratable()) {
            int score = score(component, tokens, rawLower, normalizedGroups);
            if (score > 0) {
                scored.add(new Scored(component, score));
            }
        }
        scored.sort(Comparator.comparingInt((Scored item) -> -item.score)
                .thenComparing(item -> item.component, PRIORITY));
        List<CatalogComponent> result = new ArrayList<>(Math.min(limit, scored.size()));
        for (int i = 0; i < scored.size() && i < limit; i++) {
            result.add(scored.get(i).component);
        }
        return List.copyOf(result);
    }

    /** 命中详情：propsSchema 字段 + ai.examples 摘要；预算内按命中顺序确定性裁剪并注明未展示数量。 */
    public String details(List<CatalogComponent> hits, int budgetChars) {
        if (budgetChars <= 0) {
            throw new IllegalArgumentException("Catalog 命中详情预算必须大于 0: " + budgetChars);
        }
        if (hits == null || hits.isEmpty()) {
            return "";
        }
        List<String> blocks = new ArrayList<>(hits.size());
        for (CatalogComponent hit : hits) {
            blocks.add(detailBlock(hit));
        }
        int total = blocks.size();
        String header = "Catalog 命中详情（命中 " + total + " 种）：";
        return fitLines(header, blocks, budgetChars, listed -> detailsFooter(listed, total));
    }

    /** 单个命中类型详情块（多行）。 */
    public String detailBlock(CatalogComponent component) {
        StringBuilder out = new StringBuilder();
        out.append("### ").append(ContextText.compact(component.type()))
                .append("（").append(ContextText.compact(component.displayName()))
                .append("｜group=").append(ContextText.compact(component.group()))
                .append("｜category=").append(ContextText.compact(component.category()))
                .append("｜grade=").append(ContextText.compact(component.grade()))
                .append("）");
        out.append("\nprops: ").append(propsLine(component));
        if (component.whenToUse() != null && !component.whenToUse().isBlank()) {
            out.append("\nwhen: ").append(ContextText.compact(component.whenToUse()));
        }
        if (component.promptHint() != null && !component.promptHint().isBlank()) {
            out.append("\nhint: ").append(ContextText.compact(component.promptHint()));
        }
        if (maxExamples > 0) {
            List<String> list = examples.examples(component.type());
            for (int i = 0; i < list.size() && i < maxExamples; i++) {
                out.append("\nexample: ").append(list.get(i));
            }
        }
        return out.toString();
    }

    private String propsLine(CatalogComponent component) {
        List<CatalogPropSchema> schema = component.propsSchema();
        if (schema.isEmpty()) {
            return "-";
        }
        StringBuilder props = new StringBuilder();
        int listed = 0;
        for (CatalogPropSchema prop : schema) {
            if (listed >= MAX_DETAIL_PROPS) {
                props.append(" …(+").append(schema.size() - listed).append(")");
                break;
            }
            if (listed > 0) {
                props.append(", ");
            }
            listed++;
            props.append(ContextText.compact(prop.name())).append(':').append(ContextText.compact(prop.type()));
            if (prop.required()) {
                props.append('*');
            }
            if (prop.options() != null && prop.options().isArray() && !prop.options().isEmpty()) {
                props.append('(');
                int n = Math.min(MAX_OPTIONS, prop.options().size());
                for (int i = 0; i < n; i++) {
                    if (i > 0) {
                        props.append('/');
                    }
                    props.append(ContextText.compact(prop.options().get(i).asText()));
                }
                if (prop.options().size() > n) {
                    props.append("/…");
                }
                props.append(')');
            }
            JsonNode defaultValue = prop.defaultValue();
            if (defaultValue != null && !defaultValue.isNull() && !defaultValue.isMissingNode()) {
                props.append('=').append(defaultPreview(defaultValue));
            }
            if (prop.description() != null && !prop.description().isBlank()) {
                props.append("（").append(ContextText.clip(ContextText.compact(prop.description()), MAX_PROP_DESC_CHARS))
                        .append("）");
            }
        }
        return props.toString();
    }

    private static String defaultPreview(JsonNode value) {
        if (value.isTextual()) {
            return "\"" + ContextText.clip(ContextText.compact(value.asText()), MAX_DEFAULT_CHARS) + "\"";
        }
        if (value.isNumber() || value.isBoolean()) {
            return value.asText();
        }
        return ContextText.clip(ContextText.compact(value.toString()), MAX_DEFAULT_CHARS);
    }

    private int score(CatalogComponent component, Set<String> tokens, String rawLower,
                      Set<String> normalizedGroups) {
        String type = ContextText.compact(component.type()).toLowerCase(Locale.ROOT);
        String name = ContextText.compact(component.displayName()).toLowerCase(Locale.ROOT);
        String group = ContextText.compact(component.group()).toLowerCase(Locale.ROOT);
        String category = ContextText.compact(component.category()).toLowerCase(Locale.ROOT);
        StringBuilder corpus = new StringBuilder();
        corpus.append(ContextText.compact(component.description())).append(' ')
                .append(ContextText.compact(component.promptHint())).append(' ')
                .append(ContextText.compact(component.whenToUse())).append(' ')
                .append(ContextText.compact(component.displayName())).append(' ')
                .append(ContextText.compact(component.group())).append(' ')
                .append(ContextText.compact(component.category()));
        StringBuilder propNames = new StringBuilder();
        for (CatalogPropSchema prop : component.propsSchema()) {
            propNames.append(ContextText.compact(prop.name()).toLowerCase(Locale.ROOT)).append(' ');
        }
        String text = corpus.toString().toLowerCase(Locale.ROOT);
        String props = propNames.toString();

        int score = 0;
        if (!rawLower.isEmpty() && rawLower.equals(type)) {
            score += 120;
        }
        for (String token : tokens) {
            if (token.equals(type)) {
                score += 60;
            } else if (type.contains(token)) {
                score += 30;
            }
            if (name.contains(token)) {
                score += 25;
            }
            if (token.equals(group) || token.equals(category)) {
                score += 20;
            }
            if (!props.isEmpty() && props.contains(token)) {
                score += 10;
            }
            if (text.contains(token)) {
                score += 8;
            }
        }
        for (String wanted : normalizedGroups) {
            if (wanted.equals(group) || wanted.equals(category)) {
                score += 40;
            }
        }
        return score;
    }

    private List<CatalogComponent> sortedGeneratable() {
        List<CatalogComponent> candidates = new ArrayList<>(catalog.generatableComponents());
        candidates.sort(PRIORITY);
        return candidates;
    }

    private static String footer(int listed, int total) {
        return "（已裁剪：仅列出 " + listed + "/" + total
                + " 种类型；未列类型可按关键词/分组检索或按 type 查询 Catalog 获取 propsSchema 详情）";
    }

    private static String detailsFooter(int listed, int total) {
        return "（已裁剪：仅展示 " + listed + "/" + total + " 种命中详情；其余命中类型可缩小关键词再次检索）";
    }

    /** 稳定前缀拟合：在预算内尽量容纳 header + 前 k 行（k<total 时自动追加 footer）。 */
    private static String fitLines(String header, List<String> lines, int budgetChars,
                                   java.util.function.IntFunction<String> footerForListed) {
        int total = lines.size();
        if (total == 0) {
            return ContextText.clip(header, budgetChars);
        }
        int best = 0;
        int running = 0;
        for (int k = 1; k <= total; k++) {
            running += lines.get(k - 1).length() + (k == 1 ? 0 : 1);
            boolean truncated = k < total;
            int cost = header.length() + 1 + running + (truncated ? 1 + footerForListed.apply(k).length() : 0);
            if (cost <= budgetChars) {
                best = k;
            } else {
                break;
            }
        }
        if (best == 0) {
            String empty = header + "\n" + footerForListed.apply(0);
            return ContextText.clip(empty, budgetChars);
        }
        StringBuilder out = new StringBuilder(Math.min(budgetChars, header.length() + 1 + running));
        out.append(header);
        for (int i = 0; i < best; i++) {
            out.append('\n').append(lines.get(i));
        }
        if (best < total) {
            out.append('\n').append(footerForListed.apply(best));
        }
        return ContextText.clip(out.toString(), budgetChars);
    }

    private record Scored(CatalogComponent component, int score) {
    }
}
