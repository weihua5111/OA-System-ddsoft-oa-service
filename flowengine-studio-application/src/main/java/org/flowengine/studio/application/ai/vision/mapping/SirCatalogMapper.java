package org.flowengine.studio.application.ai.vision.mapping;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.ai.catalog.CatalogComponent;
import org.flowengine.studio.application.ai.catalog.CatalogPropSchema;
import org.flowengine.studio.application.ai.catalog.StudioCatalog;
import org.flowengine.studio.application.ai.catalog.StudioCatalogLoader;
import org.flowengine.studio.application.ai.vision.sir.SirDocument;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 20261227-chenweihua STUDIO-AI-21 WP2：SIR → Studio Catalog 节点映射。
 * <p>
 * 只产出 Catalog generatable 类型；别名（row/stack/heading/page-shell/stats-row/legend/grid(2col) 等）按
 * 固定表归一；无法映射的 SIR 元素进入 `unmapped` 并给出建议，不静默丢弃（覆盖率指标可追溯）。
 * <p>
 * R1 整改：不再一律扁平化——保留/重建页面与区块容器层级：
 * <ul>
 *   <li>页面根容器 page-shell（frame）：优先采用 SIR 顶层显式 page-shell，缺失时合成覆盖整页的根容器；</li>
 *   <li>SIR 嵌套 children 逐层转换为 parentId 父子节点；</li>
 *   <li>section.layout 转换为区块容器（row→flex 横向、column→flex 纵向、grid→grid、并排双卡 row→grid(2col)）；</li>
 *   <li>容器 bbox 自底向上取自身与后代并集并 clamp 至视口内，保证子节点不越界父容器（AI-11 严格校验）。</li>
 * </ul>
 */
@Slf4j
@Component
public class SirCatalogMapper {

    private static final int MAX_NAME_LENGTH = 120;
    private static final int MAX_TEXT_LENGTH = 2000;
    private static final int MAX_ID_LENGTH = 64;

    private static final Pattern COL_QUALIFIER = Pattern.compile("(\\d+)\\s*(?:col|column|列)");

    /** 别名 → Catalog 规范类型（键为小写）。 */
    private static final Map<String, String> ALIASES = buildAliases();

    private static final Set<String> VERTICAL_HINTS = Set.of(
            "stack", "stack-box", "column", "vbox", "col", "flex-col", "vertical", "columns-1");

    private static final Set<String> HORIZONTAL_HINTS = Set.of(
            "row", "row-box", "hbox", "flex-row", "toolbar", "inline", "list-row", "form-row",
            "stats-row", "statsrow", "legend", "图例");

    private static final Map<String, String> CHART_TYPES = Map.ofEntries(
            Map.entry("line", "line"),
            Map.entry("lines", "line"),
            Map.entry("折线图", "line"),
            Map.entry("曲线图", "line"),
            Map.entry("bar", "bar"),
            Map.entry("column", "bar"),
            Map.entry("hbar", "bar"),
            Map.entry("柱状图", "bar"),
            Map.entry("条形图", "bar"),
            Map.entry("pie", "pie"),
            Map.entry("donut", "pie"),
            Map.entry("环形图", "pie"),
            Map.entry("饼图", "pie"),
            Map.entry("area", "area"),
            Map.entry("面积图", "area"),
            Map.entry("scatter", "scatter"),
            Map.entry("散点图", "scatter"),
            Map.entry("radar", "radar"),
            Map.entry("雷达图", "radar"),
            Map.entry("gauge", "gauge"),
            Map.entry("仪表盘", "gauge"),
            Map.entry("funnel", "funnel"),
            Map.entry("漏斗图", "funnel"),
            Map.entry("heatmap", "heatmap"),
            Map.entry("热力图", "heatmap"),
            Map.entry("treemap", "treemap"),
            Map.entry("矩形树图", "treemap"),
            Map.entry("sankey", "sankey"),
            Map.entry("桑基图", "sankey"),
            Map.entry("graph", "graph"),
            Map.entry("关系图", "graph")
    );

    private final StudioCatalog catalog;

    public SirCatalogMapper() {
        this(StudioCatalogLoader.shared());
    }

    public SirCatalogMapper(StudioCatalog catalog) {
        this.catalog = catalog == null ? StudioCatalogLoader.shared() : catalog;
    }

    /** 未能映射到 Catalog 的 SIR 元素（保留原因与建议，不静默丢弃）。 */
    public record UnmappedElement(String elementId, String catalogType, String reason, String suggestion) {
    }

    public record MappingOutcome(
            List<AiGeneratedNode> nodes,
            int totalElements,
            int mappedElements,
            List<UnmappedElement> unmapped,
            Map<String, Integer> typeCounts,
            double mappingCoverage,
            int truncatedTexts
    ) {
    }

    public MappingOutcome map(SirDocument sir, int viewportWidth, int viewportHeight) {
        Map<String, Integer> typeCounts = new LinkedHashMap<>();
        if (sir == null || sir.getSections() == null || sir.getSections().isEmpty()) {
            return new MappingOutcome(List.of(), 0, 0, List.of(), typeCounts, 0d, 0);
        }
        int width = viewportWidth > 0 ? viewportWidth : 1440;
        int height = viewportHeight > 0 ? viewportHeight : 900;
        BuildContext ctx = new BuildContext(width, height);
        NodeDraft root = ctx.newRoot();

        for (SirDocument.Section section : sir.getSections()) {
            if (section == null || section.getChildren() == null || section.getChildren().isEmpty()) {
                continue;
            }
            boolean rootCandidate = false;
            for (SirDocument.Child child : section.getChildren()) {
                if (child != null && isRootCandidate(child, width, height)) {
                    rootCandidate = true;
                    break;
                }
            }
            if (rootCandidate) {
                for (SirDocument.Child child : section.getChildren()) {
                    if (child == null) {
                        continue;
                    }
                    if (isRootCandidate(child, width, height)) {
                        convertRootCandidate(child, root, ctx);
                    } else {
                        convertChild(child, root, ctx);
                    }
                }
                continue;
            }
            NodeDraft container = createSectionContainer(section, ctx);
            if (container == null) {
                for (SirDocument.Child child : section.getChildren()) {
                    if (child != null) {
                        convertChild(child, root, ctx);
                    }
                }
            } else {
                root.children.add(container);
                for (SirDocument.Child child : section.getChildren()) {
                    if (child != null) {
                        convertChild(child, container, ctx);
                    }
                }
                if (container.children.isEmpty()) {
                    root.children.remove(container);
                }
            }
        }

        if (ctx.mapped == 0 && !root.explicit && root.children.isEmpty()) {
            double coverage = ctx.total == 0 ? 0d : 0d;
            return new MappingOutcome(List.of(), ctx.total, ctx.mapped, List.copyOf(ctx.unmapped),
                    typeCounts, coverage, ctx.truncatedTexts);
        }

        computeBounds(root, ctx);
        root.left = 0d;
        root.top = 0d;
        root.width = round2(Math.max(1d, width));
        root.height = round2(Math.max(1d, Math.max(height, root.height)));
        // 20261227-chenweihua R1：根 page-shell 默认填充页面背景色（#f5f7fa），
        // 避免新增根 frame 的白底 surface 覆盖参考图页面灰底造成 SSIM 回退
        if (root.style == null) {
            root.style = new LinkedHashMap<>();
        }
        if (!root.style.containsKey("fill")) {
            // 20261227-chenweihua STOP-STUDIO-AI-22 R2：优先采用抓取到的页面真实底色（白底站点不再被统一画成灰底），
            // 缺省仍回退 #f5f7fa（保持 AI-21 既有口径与测试）
            String rootColor = "#f5f7fa";
            if (sir.getTokens() != null && sir.getTokens().getBackgroundColor() != null
                    && isSafeColor(sir.getTokens().getBackgroundColor())) {
                rootColor = sir.getTokens().getBackgroundColor().trim();
            }
            Map<String, Object> pageFill = new LinkedHashMap<>();
            pageFill.put("type", "solid");
            pageFill.put("color", rootColor);
            pageFill.put("opacity", 1d);
            root.style.put("fill", pageFill);
        }

        List<AiGeneratedNode> nodes = new ArrayList<>();
        flatten(root, null, nodes);
        for (AiGeneratedNode node : nodes) {
            typeCounts.merge(node.type(), 1, Integer::sum);
        }
        double coverage = ctx.total == 0 ? 0d : (double) ctx.mapped / (double) ctx.total;
        return new MappingOutcome(List.copyOf(nodes), ctx.total, ctx.mapped, List.copyOf(ctx.unmapped),
                typeCounts, coverage, ctx.truncatedTexts);
    }

    private record Resolved(CatalogComponent component, String rawType, String base, String qualifier) {
    }

    /** 解析别名/原类型到 Catalog 规范类型；无法映射返回 null（供指标与外部复用）。 */
    public String canonicalType(String rawType) {
        Resolved resolved = resolve(rawType);
        return resolved == null ? null : resolved.component.type();
    }

    /** 归一 chartType（line/bar/column/pie...）到 Catalog chart 允许枚举。 */
    public static String canonicalChartType(String rawType) {
        if (rawType == null || rawType.isBlank()) {
            return null;
        }
        String candidate = rawType.trim().toLowerCase(Locale.ROOT);
        if (candidate.startsWith("chart(") && candidate.endsWith(")")) {
            candidate = candidate.substring("chart(".length(), candidate.length() - 1).trim();
        }
        String mapped = CHART_TYPES.get(candidate);
        return mapped == null ? candidate : mapped;
    }

    /**
     * 20261227-chenweihua STOP-STUDIO-AI-22 R1：判断是否为已知图表类型（line/bar/pie... 及中文别名）。
     * 用于区分期望组件里的「图表类型限定」（如 chart(line)）与「渲染载体限定」（如 chart(canvas)、chart(canvas/svg)）：
     * 后者不是图表类型，指标中按泛 chart 处理；真实类型限定仍要求精确命中（AI-21 口径不变）。
     */
    public static boolean isKnownChartType(String rawType) {
        if (rawType == null || rawType.isBlank()) {
            return false;
        }
        String candidate = rawType.trim().toLowerCase(Locale.ROOT);
        if (candidate.startsWith("chart(") && candidate.endsWith(")")) {
            candidate = candidate.substring("chart(".length(), candidate.length() - 1).trim();
        }
        return CHART_TYPES.containsKey(candidate);
    }

    /* ------------------------------------------------------------------ */
    /* 解析与类型别名                                                        */
    /* ------------------------------------------------------------------ */

    private static String[] splitBaseQualifier(String raw) {
        String trimmed = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        int open = trimmed.indexOf('(');
        int close = trimmed.lastIndexOf(')');
        if (open > 0 && close > open) {
            return new String[]{trimmed.substring(0, open).trim(),
                    trimmed.substring(open + 1, close).trim()};
        }
        return new String[]{trimmed, ""};
    }

    private Resolved resolve(String rawType) {
        if (rawType == null || rawType.isBlank()) {
            return null;
        }
        String raw = rawType.trim();
        String lower = raw.toLowerCase(Locale.ROOT);
        String[] parts = splitBaseQualifier(raw);
        String base = parts[0];
        String qualifier = parts[1];

        // 1) 直接命中 Catalog 可生成类型（完整名优先，其次去 qualifier 的 base）
        for (String candidate : candidates(lower, base)) {
            CatalogComponent direct = catalog.find(candidate).orElse(null);
            if (direct != null && direct.generatable()) {
                return new Resolved(direct, lower, base, qualifier);
            }
        }
        // 2) 别名表（完整名 / base / 去前缀后的名字）
        for (String candidate : candidates(lower, base)) {
            String aliasTarget = ALIASES.get(candidate);
            if (aliasTarget == null && candidate.contains(":")) {
                aliasTarget = ALIASES.get(candidate.substring(candidate.indexOf(':') + 1));
            }
            if (aliasTarget != null) {
                CatalogComponent alias = catalog.find(aliasTarget).orElse(null);
                if (alias != null && alias.generatable()) {
                    return new Resolved(alias, lower, base, qualifier);
                }
            }
        }
        // 3) 包含关键字兜底（chart-xxx / biz-xxx 等）
        if (lower.contains("chart") || lower.contains("图")) {
            CatalogComponent chart = catalog.find("chart").orElse(null);
            if (chart != null && chart.generatable()) {
                return new Resolved(chart, lower, base, qualifier);
            }
        }
        if (lower.contains("table") || lower.contains("表格")) {
            CatalogComponent table = catalog.find("table").orElse(null);
            if (table != null && table.generatable()) {
                return new Resolved(table, lower, base, qualifier);
            }
        }
        return null;
    }

    private static List<String> candidates(String lower, String base) {
        List<String> out = new ArrayList<>(4);
        if (lower != null && !lower.isBlank()) {
            out.add(lower);
        }
        if (base != null && !base.isBlank() && !base.equals(lower)) {
            out.add(base);
        }
        if (lower != null && lower.contains(":")) {
            String after = lower.substring(lower.indexOf(':') + 1).trim();
            if (!after.isEmpty() && !out.contains(after)) {
                out.add(after);
            }
            if (base != null && base.contains(":")) {
                String afterBase = base.substring(base.indexOf(':') + 1).trim();
                if (!afterBase.isEmpty() && !out.contains(afterBase)) {
                    out.add(afterBase);
                }
            }
        }
        return out;
    }

    private static String suggest(String rawType) {
        String lower = rawType == null ? "" : rawType.toLowerCase(Locale.ROOT);
        if (lower.contains("chart") || lower.contains("图")) {
            return "映射为 chart（props.chartType）";
        }
        if (lower.contains("text") || lower.contains("label") || lower.contains("title")) {
            return "映射为 text";
        }
        return "使用 Catalog generatable 类型（text/button/card/flex 等）";
    }

    /* ------------------------------------------------------------------ */
    /* 树构建                                                               */
    /* ------------------------------------------------------------------ */

    private static final class NodeDraft {
        String id;
        CatalogComponent component;
        String type;
        String rawType;
        String name;
        double left;
        double top;
        double width;
        double height;
        Map<String, Object> style;
        Map<String, Object> props;
        boolean container;
        boolean explicit;
        final List<NodeDraft> children = new ArrayList<>();
    }

    private final class BuildContext {
        final int width;
        final int height;
        final List<UnmappedElement> unmapped = new ArrayList<>();
        final Set<String> usedIds = new LinkedHashSet<>();
        int sequence = 0;
        int index = 0;
        int total = 0;
        int mapped = 0;
        int truncatedTexts = 0;

        BuildContext(int width, int height) {
            this.width = width;
            this.height = height;
        }

        NodeDraft newRoot() {
            CatalogComponent frame = catalogComponent("frame");
            NodeDraft root = new NodeDraft();
            root.id = uniqueId("page-shell", sequence++, usedIds);
            root.component = frame;
            root.type = "frame";
            root.rawType = "page-shell";
            root.name = "page-shell";
            root.left = 0;
            root.top = 0;
            root.width = width;
            root.height = height;
            root.style = new LinkedHashMap<>();
            root.props = new LinkedHashMap<>();
            root.container = true;
            root.explicit = false;
            return root;
        }

        CatalogComponent catalogComponent(String type) {
            return catalog.find(type)
                    .filter(CatalogComponent::generatable)
                    .orElseThrow(() -> new IllegalStateException("Catalog 缺少可生成类型: " + type));
        }
    }

    private boolean isRootCandidate(SirDocument.Child child, int viewportWidth, int viewportHeight) {
        if (child == null) {
            return false;
        }
        Resolved resolved = resolve(child.getCatalogType());
        if (resolved == null || !"frame".equals(resolved.component.type())) {
            return false;
        }
        String raw = resolved.rawType;
        if (raw.contains("page-shell") || raw.contains("page-root") || raw.contains("page-container")
                || raw.contains("page-root") || raw.equals("page") || raw.equals("root") || raw.equals("canvas")) {
            return true;
        }
        double[] bbox = child.getBbox();
        if (bbox != null && bbox.length >= 4 && viewportWidth > 0 && viewportHeight > 0) {
            double area = Math.max(0, bbox[2]) * Math.max(0, bbox[3]);
            return area >= 0.5d * viewportWidth * viewportHeight;
        }
        return false;
    }

    private void convertRootCandidate(SirDocument.Child child, NodeDraft root, BuildContext ctx) {
        ctx.total++;
        ctx.index++;
        Resolved resolved = resolve(child.getCatalogType());
        if (resolved == null) {
            ctx.unmapped.add(new UnmappedElement(
                    child.getId() == null ? "element-" + ctx.index : child.getId(),
                    child.getCatalogType(), "UNKNOWN_OR_NON_GENERATABLE_TYPE", suggest(child.getCatalogType())));
            return;
        }
        ctx.mapped++;
        if (!root.explicit) {
            root.explicit = true;
            CatalogComponent component = resolved.component;
            root.component = component;
            root.type = component.type();
            root.rawType = resolved.rawType;
            root.name = "page-shell";
            String text = child.getText() == null ? null : child.getText().trim();
            if (text != null && text.length() > MAX_TEXT_LENGTH) {
                text = text.substring(0, MAX_TEXT_LENGTH);
                ctx.truncatedTexts++;
            }
            Map<String, Object> style = buildStyle(child);
            root.style = style;
            if (style.containsKey("fill")) {
                // 显式 page-shell 可能自带背景色，保留；否则最终默认浅灰
            }
            root.props = new LinkedHashMap<>();
        }
        if (child.getChildren() != null) {
            for (SirDocument.Child nested : child.getChildren()) {
                convertChild(nested, root, ctx);
            }
        }
    }

    private NodeDraft createSectionContainer(SirDocument.Section section, BuildContext ctx) {
        SirDocument.Layout layout = section.getLayout();
        if (layout == null || layout.getType() == null || layout.getType().isBlank()) {
            return null;
        }
        String layoutType = layout.getType().trim().toLowerCase(Locale.ROOT);
        String componentType;
        Map<String, Object> props = new LinkedHashMap<>();
        String name;
        String rawType;
        if (layoutType.equals("grid")) {
            componentType = "grid";
            int columns = layout.getColumns() != null && layout.getColumns() > 0
                    ? Math.min(6, layout.getColumns())
                    : inferColumns(section);
            props.put("columns", columns);
            name = "grid(" + columns + "col)";
            rawType = "grid(" + columns + "col)";
        } else if (layoutType.equals("row") || layoutType.equals("horizontal") || layoutType.equals("flex-row")
                || layoutType.equals("hbox") || layoutType.equals("inline")) {
            int cardCount = 0;
            int childCount = 0;
            int statisticCount = 0;
            if (section.getChildren() != null) {
                for (SirDocument.Child child : section.getChildren()) {
                    if (child == null) {
                        continue;
                    }
                    Resolved resolved = resolve(child.getCatalogType());
                    if (resolved == null) {
                        continue;
                    }
                    childCount++;
                    if ("card".equals(resolved.component.type())) {
                        cardCount++;
                    } else if ("statistic".equals(resolved.component.type())) {
                        statisticCount++;
                    }
                }
            }
            if (cardCount >= 2 && cardCount == childCount && cardCount <= 4) {
                componentType = "grid";
                props.put("columns", cardCount);
                name = "grid(" + cardCount + "col)";
                rawType = "grid(" + cardCount + "col)";
            } else {
                componentType = "flex";
                props.put("vertical", false);
                String role = section.getRole() == null ? "" : section.getRole().trim().toLowerCase(Locale.ROOT);
                if (role.contains("summary") || role.contains("stat") || role.contains("kpi") || statisticCount >= 2) {
                    name = "stats-row";
                    rawType = "stats-row";
                } else if (role.contains("legend") || role.contains("图例")) {
                    name = "legend";
                    rawType = "legend";
                } else {
                    name = "row";
                    rawType = "row";
                }
            }
        } else {
            componentType = "flex";
            props.put("vertical", true);
            name = "stack";
            rawType = "stack";
        }
        CatalogComponent component;
        try {
            component = ctx.catalogComponent(componentType);
        } catch (RuntimeException e) {
            return null;
        }
        double[] rect = normalizeRect(section.getBbox(), ctx.width, ctx.height);
        NodeDraft draft = new NodeDraft();
        draft.id = uniqueId(section.getId(), ctx.sequence++, ctx.usedIds);
        draft.component = component;
        draft.type = component.type();
        draft.rawType = rawType;
        draft.name = name;
        draft.left = rect[0];
        draft.top = rect[1];
        draft.width = rect[2];
        draft.height = rect[3];
        draft.style = new LinkedHashMap<>();
        draft.props = filterProps(component, props);
        draft.container = component.acceptsChildren();
        draft.explicit = false;
        return draft;
    }

    private int inferColumns(SirDocument.Section section) {
        if (section.getChildren() == null || section.getChildren().isEmpty()) {
            return 2;
        }
        double sectionWidth = section.getBbox() != null && section.getBbox().length >= 4
                ? section.getBbox()[2] : 0d;
        double tolerance = 24d;
        int maxRow = 1;
        List<double[]> boxes = new ArrayList<>();
        for (SirDocument.Child child : section.getChildren()) {
            if (child != null && child.getBbox() != null && child.getBbox().length >= 4) {
                boxes.add(child.getBbox());
            }
        }
        for (double[] anchor : boxes) {
            int count = 0;
            double left = Double.MAX_VALUE;
            double right = Double.MIN_VALUE;
            for (double[] box : boxes) {
                if (Math.abs(box[1] - anchor[1]) <= tolerance) {
                    double w = box[2];
                    if (sectionWidth > 0 && w > sectionWidth * 0.62d) {
                        continue;
                    }
                    count++;
                    left = Math.min(left, box[0]);
                    right = Math.max(right, box[0] + box[2]);
                }
            }
            if (count >= 2) {
                if (sectionWidth > 0 && right - left < sectionWidth * 0.6d) {
                    // 仅占局部宽度的并排项（如标签+输入框）不推断为网格
                    continue;
                }
                maxRow = Math.max(maxRow, count);
            }
        }
        return Math.max(2, Math.min(4, maxRow));
    }

    private NodeDraft convertChild(SirDocument.Child child, NodeDraft parent, BuildContext ctx) {
        ctx.total++;
        ctx.index++;
        String rawType = child.getCatalogType();
        Resolved resolved = resolve(rawType);
        if (resolved == null) {
            ctx.unmapped.add(new UnmappedElement(
                    child.getId() == null ? "element-" + ctx.index : child.getId(),
                    rawType,
                    "UNKNOWN_OR_NON_GENERATABLE_TYPE",
                    suggest(rawType)));
            return null;
        }
        CatalogComponent component = resolved.component;
        String text = child.getText() == null ? null : child.getText().trim();
        if (text != null && text.length() > MAX_TEXT_LENGTH) {
            text = text.substring(0, MAX_TEXT_LENGTH);
            ctx.truncatedTexts++;
        }
        double[] rect = normalizeRect(child.getBbox(), ctx.width, ctx.height);
        String id = uniqueId(child.getId(), ctx.sequence++, ctx.usedIds);
        Map<String, Object> style = buildStyle(child);
        Map<String, Object> props = buildProps(component, child, text, resolved.rawType, resolved.qualifier);
        String name = buildName(text, component.type(), ctx.index, resolved, child, props);
        NodeDraft draft = new NodeDraft();
        draft.id = id;
        draft.component = component;
        draft.type = component.type();
        draft.rawType = resolved.rawType;
        draft.name = name;
        draft.left = rect[0];
        draft.top = rect[1];
        draft.width = rect[2];
        draft.height = rect[3];
        draft.style = style;
        draft.props = props;
        draft.container = component.acceptsChildren();
        draft.explicit = true;

        if (parent != null) {
            parent.children.add(draft);
        }
        ctx.mapped++;

        if (child.getChildren() != null && !child.getChildren().isEmpty()) {
            NodeDraft targetParent = draft.container ? draft : parent;
            if (targetParent != null) {
                for (SirDocument.Child nested : child.getChildren()) {
                    if (nested != null) {
                        convertChild(nested, targetParent, ctx);
                    }
                }
            }
        }
        return draft;
    }

    private void computeBounds(NodeDraft node, BuildContext ctx) {
        if (node == null) {
            return;
        }
        if (node.children.isEmpty()) {
            return;
        }
        double left = node.left;
        double top = node.top;
        double right = node.left + node.width;
        double bottom = node.top + node.height;
        for (NodeDraft child : node.children) {
            computeBounds(child, ctx);
            left = Math.min(left, child.left);
            top = Math.min(top, child.top);
            right = Math.max(right, child.left + child.width);
            bottom = Math.max(bottom, child.top + child.height);
        }
        left = clamp(left, 0d, Math.max(0d, ctx.width - 1d));
        top = clamp(top, 0d, 200_000d);
        right = clamp(right, left + 1d, (double) ctx.width);
        bottom = clamp(bottom, top + 1d, 200_000d);
        node.left = round2(left);
        node.top = round2(top);
        node.width = round2(Math.max(1d, right - left));
        node.height = round2(Math.max(1d, bottom - top));
        if (node.left + node.width > ctx.width) {
            node.width = Math.max(1d, round2(ctx.width - node.left));
        }
    }

    private static void flatten(NodeDraft node, String parentId, List<AiGeneratedNode> out) {
        if (node == null) {
            return;
        }
        node.children.sort(Comparator
                .comparingDouble((NodeDraft c) -> c.top)
                .thenComparingDouble(c -> c.left)
                .thenComparing(c -> c.id == null ? "" : c.id));
        String id = node.id;
        out.add(new AiGeneratedNode(id, node.component.type(), parentId, node.name,
                node.left, node.top, node.width, node.height, 0d,
                node.style == null ? Map.of() : node.style,
                node.props == null ? Map.of() : node.props));
        for (NodeDraft child : node.children) {
            flatten(child, id, out);
        }
    }

    /* ------------------------------------------------------------------ */
    /* 几何 / id / 名称                                                     */
    /* ------------------------------------------------------------------ */

    private static double[] normalizeRect(double[] bbox, int viewportWidth, int viewportHeight) {
        double x = 0;
        double y = 0;
        double w = Math.min(240, viewportWidth);
        double h = 32;
        if (bbox != null && bbox.length >= 4) {
            if (Double.isFinite(bbox[0])) {
                x = bbox[0];
            }
            if (Double.isFinite(bbox[1])) {
                y = bbox[1];
            }
            if (Double.isFinite(bbox[2])) {
                w = bbox[2];
            }
            if (Double.isFinite(bbox[3])) {
                h = bbox[3];
            }
        }
        x = clamp(x, 0d, Math.max(0, viewportWidth - 1));
        y = clamp(y, 0d, 200_000d);
        w = clamp(w, 1d, Math.max(1, viewportWidth));
        h = clamp(h, 1d, Math.max(1, Math.max(viewportHeight, 1200)));
        if (x + w > viewportWidth) {
            w = Math.max(1, viewportWidth - x);
        }
        return new double[]{
                round2(x), round2(y), round2(w), round2(h)
        };
    }

    private static String uniqueId(String rawId, int sequence, Set<String> used) {
        String base = rawId == null || rawId.isBlank() ? ("el-" + sequence) : rawId.trim();
        StringBuilder clean = new StringBuilder();
        for (int i = 0; i < base.length() && clean.length() < MAX_ID_LENGTH - 8; i++) {
            char c = base.charAt(i);
            if (Character.isLetterOrDigit(c) || c == '-' || c == '_') {
                clean.append(c);
            } else {
                clean.append('-');
            }
        }
        if (clean.length() == 0) {
            clean.append("el-").append(sequence);
        }
        String id = "v-" + sequence + "-" + clean;
        if (id.length() > MAX_ID_LENGTH) {
            id = id.substring(0, MAX_ID_LENGTH);
        }
        String candidate = id;
        int suffix = 1;
        while (!used.add(candidate)) {
            candidate = id + "-" + (++suffix);
        }
        return candidate;
    }

    private static String buildName(String text, String type, int index, Resolved resolved,
                                    SirDocument.Child child, Map<String, Object> props) {
        String raw = resolved.base == null ? "" : resolved.base;
        if ("flex".equals(type)) {
            if (raw.contains("stats-row") || raw.contains("statsrow")) {
                return "stats-row";
            }
            if (raw.contains("legend") || raw.contains("图例")) {
                return "legend";
            }
            Object vertical = props == null ? null : props.get("vertical");
            if (Boolean.TRUE.equals(vertical) || VERTICAL_HINTS.contains(raw)) {
                return "stack";
            }
            return "row";
        }
        if ("grid".equals(type)) {
            Object cols = props == null ? null : props.get("columns");
            return cols instanceof Number n ? "grid(" + n.intValue() + "col)" : "grid";
        }
        if ("split".equals(type)) {
            return "two-column(split)";
        }
        String base = text == null || text.isBlank() ? type + " " + index : text.replaceAll("\\s+", " ").trim();
        if (base.length() > MAX_NAME_LENGTH) {
            base = base.substring(0, MAX_NAME_LENGTH);
        }
        return base.isBlank() ? type + " " + index : base;
    }

    /* ------------------------------------------------------------------ */
    /* style / props                                                        */
    /* ------------------------------------------------------------------ */

    private static Map<String, Object> buildStyle(SirDocument.Child child) {
        Map<String, Object> out = new LinkedHashMap<>();
        Map<String, Object> raw = child.getStyle();
        if (raw == null || raw.isEmpty()) {
            return out;
        }
        Object color = raw.get("color");
        if (color instanceof String c && isSafeColor(c)) {
            out.put("color", c.trim());
        }
        Object fill = raw.get("fill");
        String fillColor = null;
        if (fill instanceof String f && isSafeColor(f)) {
            fillColor = f.trim();
        } else if (fill instanceof Map<?, ?> map && map.get("color") instanceof String f && isSafeColor(f)) {
            fillColor = f.trim();
        }
        if (fillColor != null) {
            Map<String, Object> paint = new LinkedHashMap<>();
            paint.put("type", "solid");
            paint.put("color", fillColor);
            paint.put("opacity", 1d);
            out.put("fill", paint);
        }
        Object fontSize = raw.get("fontSize");
        if (fontSize instanceof Number n && Double.isFinite(n.doubleValue()) && n.doubleValue() >= 6
                && n.doubleValue() <= 200) {
            out.put("fontSize", n);
        }
        Object fontWeight = raw.get("fontWeight");
        if (fontWeight instanceof Number n && Double.isFinite(n.doubleValue())) {
            out.put("fontWeight", n);
        } else if (fontWeight instanceof String s) {
            String lower = s.trim().toLowerCase(Locale.ROOT);
            if ("bold".equals(lower)) {
                out.put("fontWeight", 700);
            } else if ("normal".equals(lower)) {
                out.put("fontWeight", 400);
            }
        }
        Object textAlign = raw.get("textAlign");
        if (textAlign instanceof String s && List.of("left", "center", "right", "justify").contains(s.trim())) {
            out.put("textAlign", s.trim());
        }
        // 20261227-chenweihua STOP-STUDIO-AI-22 R2：行高透传（预览还原段落行距）
        Object lineHeight = raw.get("lineHeight");
        if (lineHeight instanceof Number n && Double.isFinite(n.doubleValue())
                && n.doubleValue() >= 8d && n.doubleValue() <= 120d) {
            out.put("lineHeight", n);
        }
        // 20261227-chenweihua STOP-STUDIO-AI-22 R2：文字相对元素盒的真实偏移（内边距/图标占位）透传预览
        Object insetLeft = raw.get("textInsetLeft");
        if (insetLeft instanceof Number n && Double.isFinite(n.doubleValue())
                && n.doubleValue() >= 1d && n.doubleValue() <= 400d) {
            out.put("textInsetLeft", n);
        }
        Object insetTop = raw.get("textInsetTop");
        if (insetTop instanceof Number n && Double.isFinite(n.doubleValue())
                && n.doubleValue() >= 1d && n.doubleValue() <= 240d) {
            out.put("textInsetTop", n);
        }
        // 20261227-chenweihua STOP-STUDIO-AI-22 R2：fixed/sticky 浮层标记（预览最后绘制，保证层叠在上）
        if (Boolean.TRUE.equals(raw.get("overlay"))) {
            out.put("overlay", true);
        }
        // 20261227-chenweihua STOP-STUDIO-AI-22 R2：标记节点来自 DOM 抓取（预览据此使用捕获样式/去掉原型占位）
        if (child.getProps() != null && Boolean.TRUE.equals(child.getProps().get("domCapture"))) {
            out.put("domCapture", true);
        }
        return out;
    }

    private static boolean isSafeColor(String raw) {
        String v = raw == null ? "" : raw.trim();
        if (v.isEmpty() || v.length() > 64) {
            return false;
        }
        String lower = v.toLowerCase(Locale.ROOT);
        if (lower.startsWith("javascript:") || lower.startsWith("url(") || lower.contains("expression(")
                || lower.contains("<") || lower.contains(">")) {
            return false;
        }
        return lower.startsWith("#") || lower.startsWith("rgb") || lower.startsWith("hsl")
                || lower.matches("[a-z]+");
    }

    private Map<String, Object> buildProps(CatalogComponent component, SirDocument.Child child,
                                           String text, String rawType, String qualifier) {
        Map<String, Object> props = new LinkedHashMap<>();
        String type = component.type();
        SirDocument.Chart chart = child.getChart();
        Map<String, Object> childProps = child.getProps() == null ? Map.of() : child.getProps();
        String base = splitBaseQualifier(rawType)[0];
        switch (type) {
            case "text" -> putString(props, component, "text", text == null ? " " : text);
            case "button" -> {
                putString(props, component, "text", text == null ? "按钮" : text);
                putString(props, component, "size", "md");
                if (text != null && looksPrimary(text)) {
                    putString(props, component, "tone", "primary");
                }
            }
            case "input", "textarea", "date" -> {
                String placeholder = firstNonBlank(stringValue(childProps.get("placeholder")), text);
                String label = firstNonBlank(stringValue(childProps.get("label")), text);
                putString(props, component, "placeholder", placeholder);
                putString(props, component, "label", label);
            }
            case "select" -> {
                String placeholder = firstNonBlank(stringValue(childProps.get("placeholder")), text);
                String label = firstNonBlank(stringValue(childProps.get("label")), text);
                putString(props, component, "placeholder", placeholder);
                putString(props, component, "label", label);
            }
            case "card" -> putString(props, component, "title",
                    firstNonBlank(text, stringValue(childProps.get("title"))));
            case "pageHeader" -> {
                String title = firstNonBlank(text, stringValue(childProps.get("title")));
                boolean domCapture = Boolean.TRUE.equals(childProps.get("domCapture"));
                // 20261227-chenweihua STOP-STUDIO-AI-22 R2：DOM 抓取页头无文字时不写占位“页面标题”
                if (title == null && !domCapture) {
                    title = "页面标题";
                }
                putString(props, component, "title", title);
            }
            case "statistic" -> {
                putString(props, component, "label",
                        firstNonBlank(stringValue(childProps.get("label")), text));
                putString(props, component, "value",
                        firstNonBlank(stringValue(childProps.get("value")), text, "-"));
            }
            case "tag", "badge" -> putString(props, component, "text", text == null ? "" : text);
            case "divider" -> putString(props, component, "text", text);
            case "icon" -> putString(props, component, "icon", child.getIcon());
            case "image" -> {
                putString(props, component, "alt", text);
                putString(props, component, "fit", "cover");
            }
            case "avatar" -> putString(props, component, "text", text);
            case "alert" -> {
                putString(props, component, "title", text);
                putString(props, component, "type", "info");
            }
            case "table" -> {
                putBoolean(props, component, "header", true);
                putString(props, component, "title", firstNonBlank(text, stringValue(childProps.get("title"))));
            }
            case "flex" -> {
                boolean vertical = VERTICAL_HINTS.contains(base);
                if (HORIZONTAL_HINTS.contains(base)) {
                    vertical = false;
                }
                Object childVertical = childProps.get("vertical");
                if (childVertical instanceof Boolean b) {
                    vertical = b;
                }
                putBoolean(props, component, "vertical", vertical);
                if (childProps.get("gap") instanceof Number n && Double.isFinite(n.doubleValue())
                        && n.doubleValue() >= 0 && n.doubleValue() <= 200) {
                    putNumber(props, component, "gap", n.doubleValue());
                }
            }
            case "grid" -> {
                int columns = parseColumns(qualifier);
                if (columns <= 0) {
                    columns = parseColumns(rawType);
                }
                if (columns <= 0 && childProps.get("columns") instanceof Number n && n.doubleValue() >= 1) {
                    columns = Math.min(6, Math.round(n.floatValue()));
                }
                if (columns <= 0) {
                    columns = 2;
                }
                putNumber(props, component, "columns", columns);
            }
            case "chart" -> {
                boolean imageHint = chart != null && "image-hint".equals(chart.getSource());
                // 20261227-chenweihua STOP-STUDIO-AI-22 R2：DOM <img> 缩略图（image-hint）不写 chartType，
                // 不把类名/邻近标题猜测当作图表类型识别结果；真实解析来源（echarts/chartjs/svg）照常写入
                if (!imageHint) {
                    putString(props, component, "chartType", resolveChartType(chart, rawType, qualifier));
                }
                String title = chart != null && chart.getTitle() != null && !chart.getTitle().isBlank()
                        ? chart.getTitle() : text;
                // 20261227-chenweihua STOP-STUDIO-AI-22 R2：无真实标题时不写占位“图表”
                putString(props, component, "title", title);
                List<String> categories = chart == null ? List.of() : cleanStrings(chart.getCategories());
                if (!categories.isEmpty()) {
                    putArray(props, component, "categories", new ArrayList<Object>(categories));
                }
                List<String> series = chart == null ? List.of() : cleanStrings(chart.getSeries());
                List<Double> values = chart == null ? null : chart.getValues();
                if (values != null && !values.isEmpty()) {
                    // 真实数值数组：按 Catalog chart.series 的对象数组口径输出（name + data）
                    List<Object> seriesList = new ArrayList<>();
                    Map<String, Object> first = new LinkedHashMap<>();
                    first.put("name", series.isEmpty() ? "" : series.get(0));
                    first.put("data", new ArrayList<>(values));
                    seriesList.add(first);
                    for (int i = 1; i < series.size(); i++) {
                        Map<String, Object> extra = new LinkedHashMap<>();
                        extra.put("name", series.get(i));
                        extra.put("data", new ArrayList<>());
                        seriesList.add(extra);
                    }
                    putArray(props, component, "series", seriesList);
                } else if (!series.isEmpty()) {
                    putArray(props, component, "series", new ArrayList<Object>(series));
                }
                putBoolean(props, component, "showLegend", true);
                putBoolean(props, component, "showGrid", true);
            }
            case "codeBlock" -> {
                // 20261227-chenweihua STOP-STUDIO-AI-22 R2：代码块代码文本写入 schema 合法字段 code
                putString(props, component, "code", text);
                putString(props, component, "language", "text");
                if (Boolean.TRUE.equals(childProps.get("domCapture"))) {
                    putBoolean(props, component, "showHeader", false);
                }
            }
            case "menu" -> {
                // 20261227-chenweihua STOP-STUDIO-AI-22 R2：DOM 抓取菜单只画真实背景（items=[]），
                // 不叠加原型默认中文菜单项（真实导航文本已作为独立 text/link 节点渲染）
                if (Boolean.TRUE.equals(childProps.get("domCapture"))) {
                    putArray(props, component, "items", new ArrayList<Object>());
                }
            }
            case "breadcrumb" -> {
                if (text != null && !text.isBlank()) {
                    putArray(props, component, "items", new ArrayList<Object>(List.of(text.trim())));
                }
            }
            case "tabs" -> {
                if (text != null && !text.isBlank()) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("label", text);
                    putArray(props, component, "items", new ArrayList<Object>(List.of(item)));
                }
            }
            default -> {
                // 其它类型仅保留样式，不发明 props
            }
        }
        return filterProps(component, props);
    }

    private static Map<String, Object> filterProps(CatalogComponent component, Map<String, Object> props) {
        Map<String, Object> filtered = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : props.entrySet()) {
            CatalogPropSchema schema = component.propSchema(entry.getKey());
            if (schema == null || entry.getValue() == null) {
                continue;
            }
            if (matches(schema.type(), entry.getValue())) {
                filtered.put(entry.getKey(), entry.getValue());
            }
        }
        return filtered;
    }

    private static int parseColumns(String raw) {
        if (raw == null || raw.isBlank()) {
            return 0;
        }
        Matcher matcher = COL_QUALIFIER.matcher(raw.toLowerCase(Locale.ROOT));
        if (matcher.find()) {
            try {
                return Integer.parseInt(matcher.group(1));
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return 0;
    }

    private static String stringValue(Object value) {
        return value instanceof String s && !s.isBlank() ? s.trim() : null;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }

    private static boolean looksPrimary(String text) {
        String t = text.trim();
        return List.of("登录", "保存", "提交", "确定", "新建", "新增", "查询", "搜索", "确认", "导出", "创建",
                "Login", "Save", "Submit", "OK", "Create", "Search").contains(t);
    }

    private static String resolveChartType(SirDocument.Chart chart, String rawType, String qualifier) {
        String candidate = chart != null && chart.getType() != null ? chart.getType() : null;
        if ((candidate == null || candidate.isBlank()) && qualifier != null && !qualifier.isBlank()) {
            candidate = qualifier;
        }
        if (candidate == null || candidate.isBlank()) {
            String lower = rawType == null ? "" : rawType.toLowerCase(Locale.ROOT);
            if (lower.startsWith("chart-")) {
                candidate = lower.substring("chart-".length());
            } else if (lower.startsWith("chart:")) {
                candidate = lower.substring("chart:".length());
            } else if (lower.startsWith("chart(") && lower.endsWith(")")) {
                candidate = lower.substring("chart(".length(), lower.length() - 1);
            }
        }
        if (candidate != null) {
            String mapped = CHART_TYPES.get(candidate.trim().toLowerCase(Locale.ROOT));
            if (mapped == null) {
                mapped = CHART_TYPES.get(candidate.trim());
            }
            if (mapped != null) {
                return mapped;
            }
        }
        return "line";
    }

    private static List<String> cleanStrings(List<String> raw) {
        List<String> out = new ArrayList<>();
        if (raw == null) {
            return out;
        }
        for (String s : raw) {
            if (s != null && !s.isBlank()) {
                out.add(s.trim());
            }
        }
        return out;
    }

    private static void putString(Map<String, Object> props, CatalogComponent component, String key, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        CatalogPropSchema schema = component.propSchema(key);
        if (schema != null && matches(schema.type(), value)) {
            props.put(key, value);
        }
    }

    private static void putBoolean(Map<String, Object> props, CatalogComponent component, String key, boolean value) {
        CatalogPropSchema schema = component.propSchema(key);
        if (schema != null && matches(schema.type(), value)) {
            props.put(key, value);
        }
    }

    private static void putNumber(Map<String, Object> props, CatalogComponent component, String key, double value) {
        if (!Double.isFinite(value)) {
            return;
        }
        CatalogPropSchema schema = component.propSchema(key);
        if (schema != null && matches(schema.type(), value)) {
            props.put(key, value);
        }
    }

    private static void putArray(Map<String, Object> props, CatalogComponent component, String key, List<Object> value) {
        CatalogPropSchema schema = component.propSchema(key);
        if (schema != null && matches(schema.type(), value)) {
            props.put(key, value);
        }
    }

    private static boolean matches(String schemaType, Object value) {
        String type = schemaType == null ? "" : schemaType.trim().toLowerCase(Locale.ROOT);
        return switch (type) {
            case "string" -> value instanceof String;
            case "number" -> value instanceof Number n && Double.isFinite(n.doubleValue());
            case "boolean" -> value instanceof Boolean;
            case "array" -> value instanceof List<?>;
            case "object" -> value instanceof Map<?, ?>;
            default -> false;
        };
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static double round2(double v) {
        return Math.round(v * 100d) / 100d;
    }

    private static String safe(String message) {
        if (message == null) {
            return "unknown";
        }
        return message.length() > 120 ? message.substring(0, 120) : message;
    }

    private static Map<String, String> buildAliases() {
        Map<String, String> map = new LinkedHashMap<>();
        // 容器 / 布局
        for (String alias : List.of("page", "page-shell", "page-root", "root", "canvas", "container", "wrapper",
                "section", "body", "main", "hero", "footer", "page-container", "layout")) {
            map.put(alias, "frame");
        }
        for (String alias : List.of("row", "row-box", "hbox", "stack", "stack-box", "column", "vbox", "col",
                "flex-row", "flex-col", "flexbox", "toolbar", "form-row", "inline", "list-row",
                "stats-row", "statsrow", "legend", "图例")) {
            map.put(alias, "flex");
        }
        for (String alias : List.of("split", "split-panel", "two-column", "two-col", "two-pane", "columns-2",
                "left-right")) {
            map.put(alias, "split");
        }
        for (String alias : List.of("grid", "grid-2", "grid-3", "grid-4", "cards-grid", "grid-layout",
                "masonry")) {
            map.put(alias, "grid");
        }
        for (String alias : List.of("space", "spacer", "gap", "blank")) {
            map.put(alias, "space");
        }
        // 卡片 / 面板
        for (String alias : List.of("card", "panel", "box", "form", "tile", "widget", "stat-card", "dialog",
                "modal-panel", "block", "popover-panel", "filter-panel", "search-panel", "summary-card")) {
            map.put(alias, "card");
        }
        // 文本
        for (String alias : List.of("text", "heading", "title", "subtitle", "label", "paragraph", "p", "span",
                "caption", "link", "a", "h1", "h2", "h3", "h4", "h5", "h6", "strong", "muted", "description",
                "text-block", "subheading", "small", "value-text", "code")) {
            map.put(alias, "text");
        }
        // 按钮
        for (String alias : List.of("button", "btn", "primary-button", "secondary-button", "submit", "action",
                "cta", "link-button", "icon-button", "text-button")) {
            map.put(alias, "button");
        }
        // 表单控件
        for (String alias : List.of("input", "textbox", "text-field", "textfield", "search", "search-input",
                "number-input", "password", "password-input", "form-input", "text-input", "field", "form-item")) {
            map.put(alias, "input");
        }
        for (String alias : List.of("textarea", "text-area", "multiline-input")) {
            map.put(alias, "textarea");
        }
        for (String alias : List.of("select", "dropdown", "combobox", "picker", "filter-select", "cascader")) {
            map.put(alias, "select");
        }
        for (String alias : List.of("checkbox", "check-box", "multi-select", "checkbox-group")) {
            map.put(alias, "checkbox");
        }
        for (String alias : List.of("radio", "radio-group")) {
            map.put(alias, "radio");
        }
        for (String alias : List.of("switch", "toggle")) {
            map.put(alias, "switch");
        }
        for (String alias : List.of("date", "date-picker", "datepicker", "calendar-input", "daterange")) {
            map.put(alias, "date");
        }
        // 数据展示
        for (String alias : List.of("table", "data-table", "data-grid", "table-grid", "list-table", "grid-table",
                "datatable")) {
            map.put(alias, "table");
        }
        for (String alias : List.of("image", "img", "picture", "logo", "avatar-image", "banner", "illustration",
                "photo", "icon-image")) {
            map.put(alias, "image");
        }
        for (String alias : List.of("avatar", "user-avatar", "profile-avatar")) {
            map.put(alias, "avatar");
        }
        for (String alias : List.of("chart", "chart-line", "chart-bar", "chart-pie", "chart-area", "chart-radar",
                "chart-gauge", "chart-scatter", "graph", "echarts", "visualization", "chart-column",
                "chart-donut", "chart-funnel", "chart-heatmap", "chart-treemap", "chart-sankey", "widget:chart")) {
            map.put(alias, "chart");
        }
        for (String alias : List.of("tabs", "tab-bar", "tab", "tab-group")) {
            map.put(alias, "tabs");
        }
        for (String alias : List.of("tag", "chip", "status-tag", "tag-group")) {
            map.put(alias, "tag");
        }
        for (String alias : List.of("badge", "count-badge", "notification-badge")) {
            map.put(alias, "badge");
        }
        map.put("timeline", "timeline");
        for (String alias : List.of("tree", "tree-view", "tree-table")) {
            map.put(alias, "tree");
        }
        for (String alias : List.of("steps", "stepper", "steps-bar")) {
            map.put(alias, "steps");
        }
        for (String alias : List.of("divider", "separator", "hr", "line")) {
            map.put(alias, "divider");
        }
        for (String alias : List.of("progress", "progress-bar", "bar-progress")) {
            map.put(alias, "progress");
        }
        for (String alias : List.of("statistic", "kpi", "metric", "stat", "number-card", "statistic-card")) {
            map.put(alias, "statistic");
        }
        for (String alias : List.of("list", "list-view", "simple-list")) {
            map.put(alias, "list");
        }
        for (String alias : List.of("descriptions", "description-list", "info-list", "detail-list", "details")) {
            map.put(alias, "descriptions");
        }
        for (String alias : List.of("icon", "svg-icon")) {
            map.put(alias, "icon");
        }
        for (String alias : List.of("pageheader", "page-header", "header", "title-bar", "topbar", "navbar",
                "app-header", "breadcrumb-header")) {
            map.put(alias, "pageHeader");
        }
        for (String alias : List.of("menu", "nav", "sidebar", "navigation", "side-menu", "sider", "nav-menu",
                "sidebar/toc", "sidebar/nav", "toc")) {
            map.put(alias, "menu");
        }
        for (String alias : List.of("breadcrumb", "breadcrumbs")) {
            map.put(alias, "breadcrumb");
        }
        for (String alias : List.of("pagination", "pager")) {
            map.put(alias, "pagination");
        }
        for (String alias : List.of("alert", "notice", "banner-message", "callout", "info-box", "message")) {
            map.put(alias, "alert");
        }
        for (String alias : List.of("result", "success-state", "status-result")) {
            map.put(alias, "result");
        }
        for (String alias : List.of("empty", "empty-state", "no-data")) {
            map.put(alias, "empty");
        }
        for (String alias : List.of("collapse", "accordion")) {
            map.put(alias, "collapse");
        }
        map.put("slider", "slider");
        map.put("rate", "rate");
        for (String alias : List.of("upload", "file-upload", "uploader")) {
            map.put(alias, "upload");
        }
        for (String alias : List.of("modal", "dialog")) {
            map.put(alias, "modal");
        }
        for (String alias : List.of("drawer", "side-drawer")) {
            map.put(alias, "drawer");
        }
        map.put("tooltip", "tooltip");
        for (String alias : List.of("calendar", "biz-calendar", "biz-calendar/calendar", "widget:biz-calendar",
                "date-grid", "schedule", "calendar-grid")) {
            map.put(alias, "biz-calendar");
        }
        // 20261227-chenweihua STOP-STUDIO-AI-22 R1：DOM 抽取的代码块别名（Catalog 真实类型为 codeBlock）
        map.put("code-block", "codeBlock");
        return map;
    }
}
