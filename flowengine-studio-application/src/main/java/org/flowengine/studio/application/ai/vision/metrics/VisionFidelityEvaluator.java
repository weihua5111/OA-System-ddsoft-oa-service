package org.flowengine.studio.application.ai.vision.metrics;

import org.flowengine.studio.application.ai.vision.mapping.SirCatalogMapper;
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
 * 20261227-chenweihua STUDIO-AI-21：保真度指标（严格对齐 AI-24 夹具口径，R1 整改）。
 * <ul>
 *   <li><b>componentMappingCoverage</b>（夹具口径）：生成的 UI Document 命中参考样本期望组件清单的组件数 /
 *       期望组件总数；期望组件先按 {@link SirCatalogMapper} 别名表归一为 Catalog 类型（chart 附带图表类型限定）；</li>
 *   <li><b>sirMappingCoverage</b>（诊断字段）：SIR 元素成功映射到 Catalog 可生成类型的比例，不替代夹具口径；</li>
 *   <li><b>textAccuracy</b>：期望文本召回率（期望文本归一化去空白后出现在生成文本池中）；</li>
 *   <li><b>chartRecognition</b>：期望图表类型与识别图表类型的 F1；</li>
 *   <li><b>blockStructureConsistency</b>：布局区块结构/顺序一致率 —— 参考区块签名 = 夹具 expectedComponents
 *       （参考 DSL 前序遍历 Object.keys(counts) 的产物）中「布局区块级」组件归一并按首次出现去重后的序列；
 *       生成区块签名 = 生成 UI Document 树（parentId 层级，子节点按 top,left 排序）DFS 前序中「布局区块级」节点
 *       归一并按首次出现去重后的序列；取两者 LCS / 参考区块序列长度（参考区块按顺序被生成页面保留的比例）。</li>
 * </ul>
 * 另提供分样本阈值判定（prototype/chart 与 url 两档，阈值不放宽）。
 */
@Component
public class VisionFidelityEvaluator {

    private static final Pattern COL_QUALIFIER = Pattern.compile("(\\d+)\\s*(?:col|column|列)");
    private static final String BLOCK_ALGORITHM = "tree-preorder-block-signature-lcs/v1";

    /**
     * 布局区块级词表（区块结构一致率只比较这些结构/内容区块）：
     * page-shell、header、stats-row、legend、grid(Ncol)、two-column(split)、card、chart(type)、table、tabs、
     * timeline、tree、steps、widget:biz-calendar；通用 row/stack/flex 容器与叶子组件不计入区块签名
     * （它们在 componentMappingCoverage 中单独度量）。
     */
    private static final Set<String> BLOCK_LEVEL_TYPES = Set.of(
            "page-shell", "header", "stats-row", "legend", "grid", "split", "card", "chart", "table",
            "tabs", "timeline", "tree", "steps", "widget:biz-calendar");

    public record ExpectedSpec(
            String sampleId,
            String kind,
            List<String> expectedComponents,
            List<String> expectedTexts,
            List<String> expectedChartTypes
    ) {
    }

    public record Thresholds(
            double componentMappingCoverage,
            double textAccuracy,
            double chartRecognition,
            double blockStructureConsistency,
            double ssim,
            double diffConvergence
    ) {
        public static Thresholds forKind(String kind) {
            if ("url".equalsIgnoreCase(kind)) {
                return new Thresholds(0.90, 0.98, 0.90, 0.92, 0.85, 0.90);
            }
            return new Thresholds(0.85, 0.95, 0.90, 0.90, 0.80, 0.85);
        }
    }

    public record FidelityReport(
            String sampleId,
            String kind,
            double componentMappingCoverage,
            double sirMappingCoverage,
            int totalElements,
            int mappedElements,
            int expectedComponentCount,
            int expectedComponentMatched,
            List<String> missingExpectedComponents,
            double textAccuracy,
            int expectedTextCount,
            int matchedTextCount,
            List<String> missingExpectedTexts,
            double chartRecognition,
            List<String> expectedChartTypes,
            List<String> actualChartTypes,
            double blockStructureConsistency,
            Double ssim,
            Double pixelDiffRatio,
            Integer diffRounds,
            Boolean converged,
            String stopReason,
            boolean renderPlaywrightUsed,
            String renderMethod,
            Map<String, Object> details
    ) {
    }

    public FidelityReport evaluate(ExpectedSpec expected, SirDocument sir, SirCatalogMapper mapper,
                                   SirCatalogMapper.MappingOutcome mapping,
                                   VisionImageMetrics.SsimResult ssimResult,
                                   Integer diffRounds, Boolean converged, String stopReason,
                                   String renderMethod, boolean playwrightUsed) {
        ExpectedSpec spec = expected == null
                ? new ExpectedSpec("unknown", "prototype", List.of(), List.of(), List.of())
                : expected;
        List<AiGeneratedNode> nodes = mapping == null ? List.of() : mapping.nodes();
        int total = mapping == null ? 0 : mapping.totalElements();
        int mapped = mapping == null ? 0 : mapping.mappedElements();
        double sirMappingCoverage = mapping == null ? 0d : mapping.mappingCoverage();

        // 1) 夹具口径：期望组件命中率（生成的 UI Document 命中期望组件清单数 / 期望组件总数）
        Set<String> actualTypes = new LinkedHashSet<>();
        Set<String> actualChartTypes = new LinkedHashSet<>();
        for (AiGeneratedNode node : nodes) {
            actualTypes.add(node.type().toLowerCase(Locale.ROOT));
            if ("chart".equals(node.type())) {
                Object ct = node.props().get("chartType");
                if (ct instanceof String s && !s.isBlank()) {
                    actualChartTypes.add(SirCatalogMapper.canonicalChartType(s));
                }
            }
        }
        List<ExpectedComponent> expectedComponents = normalizeExpectedComponents(spec.expectedComponents(), mapper);
        int compMatched = 0;
        List<String> missingComponents = new ArrayList<>();
        for (ExpectedComponent item : expectedComponents) {
            if (isSatisfied(item, actualTypes, actualChartTypes)) {
                compMatched++;
            } else {
                missingComponents.add(item.raw);
            }
        }
        double componentMappingCoverage = expectedComponents.isEmpty() ? 1d
                : (double) compMatched / expectedComponents.size();

        // 2) 文本准确率（期望文本召回）
        String textPool = normalizeText(buildTextPool(sir, nodes));
        List<String> expectedTexts = spec.expectedTexts() == null ? List.of() : spec.expectedTexts();
        int matchedTexts = 0;
        List<String> missingTexts = new ArrayList<>();
        for (String expectedText : expectedTexts) {
            String normalized = normalizeText(expectedText);
            if (normalized.isEmpty() || textPool.contains(normalized)) {
                matchedTexts++;
            } else {
                missingTexts.add(expectedText);
            }
        }
        double textAccuracy = expectedTexts.isEmpty() ? 1d : (double) matchedTexts / expectedTexts.size();

        // 3) 图表识别 F1
        Set<String> expectedCharts = new LinkedHashSet<>();
        if (spec.expectedChartTypes() != null) {
            for (String ct : spec.expectedChartTypes()) {
                String canonical = SirCatalogMapper.canonicalChartType(ct);
                if (canonical != null && !canonical.isBlank()) {
                    expectedCharts.add(canonical);
                }
            }
        }
        int chartHit = 0;
        for (String ct : expectedCharts) {
            if (actualChartTypes.contains(ct)) {
                chartHit++;
            }
        }
        double chartRecall = expectedCharts.isEmpty() ? (actualChartTypes.isEmpty() ? 1d : 0d)
                : (double) chartHit / expectedCharts.size();
        double chartPrecision = actualChartTypes.isEmpty() ? (expectedCharts.isEmpty() ? 1d : 0d)
                : (double) chartHit / actualChartTypes.size();
        double chartRecognition;
        if (expectedCharts.isEmpty() && actualChartTypes.isEmpty()) {
            chartRecognition = 1d;
        } else if (chartRecall + chartPrecision == 0d) {
            chartRecognition = 0d;
        } else {
            chartRecognition = 2 * chartRecall * chartPrecision / (chartRecall + chartPrecision);
        }

        // 4) 布局区块结构/顺序一致率（页面/区块/容器层级结构签名对比）
        List<String> expectedBlocks = expectedBlockSequence(expectedComponents);
        List<String> actualBlocks = actualBlockSequence(nodes);
        double blockConsistency;
        if (expectedBlocks.isEmpty()) {
            blockConsistency = actualBlocks.isEmpty() ? 1d : 0d;
        } else {
            int lcs = lcsLength(expectedBlocks, actualBlocks);
            blockConsistency = (double) lcs / expectedBlocks.size();
        }

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("expectedComponentCount", expectedComponents.size());
        details.put("expectedComponentMatched", compMatched);
        details.put("sirMappingCoverage", round4(sirMappingCoverage));
        details.put("actualTypeCounts", mapping == null ? Map.of() : mapping.typeCounts());
        details.put("unmappedCount", mapping == null ? 0 : mapping.unmapped().size());
        details.put("chartRecall", round4(chartRecall));
        details.put("chartPrecision", round4(chartPrecision));
        details.put("blockStructureAlgorithm", BLOCK_ALGORITHM);
        details.put("blockLevelVocabulary", new ArrayList<>(BLOCK_LEVEL_TYPES));
        details.put("expectedBlockSequence", expectedBlocks);
        details.put("actualBlockSequence", actualBlocks);
        if (ssimResult != null) {
            details.put("ssimWidth", ssimResult.width());
            details.put("ssimHeight", ssimResult.height());
            details.put("ssimScaled", ssimResult.scaled());
            details.put("ssimScaleFactor", round4(ssimResult.scaleFactor()));
            details.put("meanAbsLumaDiff", round4(ssimResult.meanAbsLumaDiff()));
        }

        return new FidelityReport(
                spec.sampleId(),
                spec.kind(),
                round4(componentMappingCoverage),
                round4(sirMappingCoverage),
                total,
                mapped,
                expectedComponents.size(),
                compMatched,
                List.copyOf(missingComponents),
                round4(textAccuracy),
                expectedTexts.size(),
                matchedTexts,
                List.copyOf(missingTexts),
                round4(chartRecognition),
                List.copyOf(expectedCharts),
                List.copyOf(actualChartTypes),
                round4(blockConsistency),
                ssimResult == null ? null : round4(ssimResult.ssim()),
                ssimResult == null ? null : round4(ssimResult.pixelDiffRatio()),
                diffRounds,
                converged,
                stopReason,
                playwrightUsed,
                renderMethod,
                details
        );
    }

    /** 阈值判定（不修改指标，只给 pass/实际值/阈值）。 */
    public Map<String, Object> judge(FidelityReport report, Thresholds thresholds) {
        Thresholds t = thresholds == null ? Thresholds.forKind(report.kind()) : thresholds;
        Map<String, Object> checks = new LinkedHashMap<>();
        boolean allPass = true;
        allPass &= addCheck(checks, "componentMappingCoverage", report.componentMappingCoverage(),
                t.componentMappingCoverage());
        allPass &= addCheck(checks, "textAccuracy", report.textAccuracy(), t.textAccuracy());
        allPass &= addCheck(checks, "chartRecognition", report.chartRecognition(), t.chartRecognition());
        allPass &= addCheck(checks, "blockStructureConsistency", report.blockStructureConsistency(),
                t.blockStructureConsistency());
        if (report.ssim() == null) {
            checks.put("ssim", mapOf("pass", false, "actual", null, "threshold", t.ssim()));
            allPass = false;
        } else {
            allPass &= addCheck(checks, "ssim", report.ssim(), t.ssim());
        }
        boolean converged = Boolean.TRUE.equals(report.converged());
        checks.put("diffConvergence", mapOf("pass", converged, "actual", converged, "threshold",
                t.diffConvergence() + " (目标：收敛样本占比 ≥ " + t.diffConvergence() + ")"));
        allPass &= converged;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("kind", report.kind());
        out.put("sampleId", report.sampleId());
        out.put("allPass", allPass);
        out.put("checks", checks);
        return out;
    }

    private static boolean addCheck(Map<String, Object> checks, String name, double actual, double threshold) {
        boolean pass = actual + 1e-9 >= threshold;
        checks.put(name, mapOf("pass", pass, "actual", round4(actual), "threshold", threshold));
        return pass;
    }

    private static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            map.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return map;
    }

    private record ExpectedComponent(String raw, String canonical, String qualifier) {
    }

    private static List<ExpectedComponent> normalizeExpectedComponents(List<String> rawList, SirCatalogMapper mapper) {
        Map<String, ExpectedComponent> unique = new LinkedHashMap<>();
        if (rawList == null) {
            return List.of();
        }
        for (String raw : rawList) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String trimmed = raw.trim();
            String key = trimmed.toLowerCase(Locale.ROOT);
            String base = trimmed;
            String qualifier = "";
            int open = trimmed.indexOf('(');
            int close = trimmed.lastIndexOf(')');
            if (open > 0 && close > open) {
                base = trimmed.substring(0, open).trim();
                qualifier = trimmed.substring(open + 1, close).trim();
            }
            String canonical = mapper.canonicalType(base);
            if (canonical == null && !qualifier.isBlank()) {
                canonical = mapper.canonicalType(qualifier);
            }
            if (canonical == null) {
                canonical = base.toLowerCase(Locale.ROOT);
            }
            unique.putIfAbsent(key, new ExpectedComponent(trimmed, canonical.toLowerCase(Locale.ROOT),
                    qualifier.toLowerCase(Locale.ROOT)));
        }
        return new ArrayList<>(unique.values());
    }

    private static boolean isSatisfied(ExpectedComponent item, Set<String> actualTypes,
                                       Set<String> actualChartTypes) {
        if ("chart".equals(item.canonical)) {
            String chartQualifier = item.qualifier;
            if (chartQualifier.isBlank()) {
                return actualTypes.contains("chart");
            }
            // 20261227-chenweihua STOP-STUDIO-AI-22 R1：chart(canvas)/chart(canvas/svg) 的 qualifier 是渲染载体，
            // 不是图表类型 → 按泛 chart 命中；真实图表类型（line/bar/pie...）仍要求精确命中（AI-21 口径不变）
            if (!SirCatalogMapper.isKnownChartType(chartQualifier)) {
                return actualTypes.contains("chart");
            }
            String normalizedChart = SirCatalogMapper.canonicalChartType(chartQualifier);
            if (normalizedChart != null && actualChartTypes.contains(normalizedChart)) {
                return true;
            }
            return actualTypes.contains("chart") && actualChartTypes.isEmpty();
        }
        return actualTypes.contains(item.canonical);
    }

    private static String buildTextPool(SirDocument sir, List<AiGeneratedNode> nodes) {
        StringBuilder pool = new StringBuilder();
        if (sir != null) {
            for (SirDocument.Child child : sir.allChildren()) {
                if (child == null) {
                    continue;
                }
                appendText(pool, child.getText());
                if (child.getChart() != null) {
                    appendText(pool, child.getChart().getTitle());
                    appendTextValues(pool, child.getChart().getSeries());
                    appendTextValues(pool, child.getChart().getCategories());
                }
            }
        }
        for (AiGeneratedNode node : nodes) {
            appendText(pool, node.name());
            if (node.props() != null) {
                for (Map.Entry<String, Object> entry : node.props().entrySet()) {
                    Object value = entry.getValue();
                    if (value instanceof String s) {
                        appendText(pool, s);
                    } else if (value instanceof List<?> list) {
                        for (Object item : list) {
                            if (item instanceof String s) {
                                appendText(pool, s);
                            } else if (item instanceof Map<?, ?> map) {
                                for (Object nested : map.values()) {
                                    if (nested instanceof String s) {
                                        appendText(pool, s);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return pool.toString();
    }

    private static void appendTextValues(StringBuilder pool, List<String> values) {
        if (values == null) {
            return;
        }
        for (String value : values) {
            appendText(pool, value);
        }
    }

    private static void appendText(StringBuilder pool, String value) {
        if (value != null && !value.isBlank()) {
            pool.append(value).append('\u0001');
        }
    }

    /** 归一化文本：小写、去空白与常见分隔标点，便于跨换行/空格匹配。 */
    public static String normalizeText(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(raw.length());
        String lower = raw.toLowerCase(Locale.ROOT);
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (Character.isWhitespace(c) || c == '\u00a0' || c == '\u3000') {
                continue;
            }
            out.append(c);
        }
        return out.toString();
    }

    /* ------------------------------------------------------------------ */
    /* 布局区块结构签名                                                      */
    /* ------------------------------------------------------------------ */

    private static List<String> expectedBlockSequence(List<ExpectedComponent> expectedComponents) {
        Set<String> tokens = new LinkedHashSet<>();
        for (ExpectedComponent item : expectedComponents) {
            String token = expectedBlockToken(item.raw());
            if (token != null) {
                tokens.add(token);
            }
        }
        return new ArrayList<>(tokens);
    }

    private static String expectedBlockToken(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        String base = lower;
        String qualifier = "";
        int open = lower.indexOf('(');
        int close = lower.lastIndexOf(')');
        if (open > 0 && close > open) {
            base = lower.substring(0, open).trim();
            qualifier = lower.substring(open + 1, close).trim();
        }
        return switch (base) {
            case "page-shell", "page", "page-root", "page-container" -> "page-shell";
            case "header", "pageheader", "page-header" -> "header";
            case "stats-row", "statsrow" -> "stats-row";
            case "legend", "图例" -> "legend";
            case "grid" -> gridToken(normalizeColQualifier(qualifier));
            case "two-column", "split" -> "two-column(split)";
            case "card" -> "card";
            case "chart" -> {
                if (!SirCatalogMapper.isKnownChartType(qualifier)) {
                    yield "chart";
                }
                String ct = SirCatalogMapper.canonicalChartType(qualifier);
                yield ct == null || ct.isBlank() ? "chart" : "chart(" + ct + ")";
            }
            case "table", "data-table" -> "table";
            case "tabs" -> "tabs";
            case "timeline" -> "timeline";
            case "tree" -> "tree";
            case "steps" -> "steps";
            case "widget:biz-calendar", "biz-calendar", "biz-calendar/calendar", "calendar" -> "widget:biz-calendar";
            default -> null;
        };
    }

    private static String normalizeColQualifier(String qualifier) {
        if (qualifier == null || qualifier.isBlank()) {
            return "";
        }
        Matcher matcher = COL_QUALIFIER.matcher(qualifier.toLowerCase(Locale.ROOT));
        if (matcher.find()) {
            return matcher.group(1) + "col";
        }
        return qualifier.trim();
    }

    private static String gridToken(String colQualifier) {
        return colQualifier == null || colQualifier.isBlank() ? "grid" : "grid(" + colQualifier + ")";
    }

    private static List<String> actualBlockSequence(List<AiGeneratedNode> nodes) {
        Set<String> tokens = new LinkedHashSet<>();
        if (nodes == null || nodes.isEmpty()) {
            return new ArrayList<>();
        }
        Map<String, AiGeneratedNode> byId = new LinkedHashMap<>();
        for (AiGeneratedNode node : nodes) {
            if (node != null && node.id() != null) {
                byId.put(node.id(), node);
            }
        }
        Map<String, List<AiGeneratedNode>> children = new LinkedHashMap<>();
        List<AiGeneratedNode> roots = new ArrayList<>();
        for (AiGeneratedNode node : nodes) {
            if (node == null) {
                continue;
            }
            String parentId = node.parentId();
            if (parentId == null || parentId.isBlank() || !byId.containsKey(parentId)) {
                roots.add(node);
            } else {
                children.computeIfAbsent(parentId, k -> new ArrayList<>()).add(node);
            }
        }
        Comparator<AiGeneratedNode> order = Comparator
                .comparingDouble(AiGeneratedNode::top)
                .thenComparingDouble(AiGeneratedNode::left)
                .thenComparing(n -> n.id() == null ? "" : n.id());
        roots.sort(order);
        for (List<AiGeneratedNode> list : children.values()) {
            list.sort(order);
        }
        for (AiGeneratedNode root : roots) {
            walkBlocks(root, children, tokens, new LinkedHashSet<>());
        }
        return new ArrayList<>(tokens);
    }

    private static void walkBlocks(AiGeneratedNode node, Map<String, List<AiGeneratedNode>> children,
                                   Set<String> tokens, Set<String> visited) {
        if (node == null || node.id() == null || !visited.add(node.id())) {
            return;
        }
        String token = actualBlockToken(node);
        if (token != null) {
            tokens.add(token);
        }
        List<AiGeneratedNode> nested = children.get(node.id());
        if (nested != null) {
            for (AiGeneratedNode child : nested) {
                walkBlocks(child, children, tokens, visited);
            }
        }
    }

    private static String actualBlockToken(AiGeneratedNode node) {
        String type = node.type() == null ? "" : node.type().toLowerCase(Locale.ROOT);
        String name = node.name() == null ? "" : node.name().toLowerCase(Locale.ROOT);
        Map<String, Object> props = node.props() == null ? Map.of() : node.props();
        return switch (type) {
            case "frame" -> "page-shell";
            case "pageheader" -> "header";
            case "grid" -> {
                int columns = 0;
                Object cols = props.get("columns");
                if (cols instanceof Number n && n.doubleValue() >= 1) {
                    columns = (int) Math.round(n.doubleValue());
                }
                if (columns <= 0) {
                    Matcher matcher = Pattern.compile("grid\\((\\d+)col\\)").matcher(name);
                    if (matcher.find()) {
                        columns = Integer.parseInt(matcher.group(1));
                    }
                }
                if (columns <= 0) {
                    columns = 3;
                }
                yield gridToken(columns + "col");
            }
            case "split" -> "two-column(split)";
            case "card" -> "card";
            case "chart" -> {
                Object ct = props.get("chartType");
                String chartType = ct instanceof String s && !s.isBlank()
                        ? SirCatalogMapper.canonicalChartType(s) : "line";
                yield chartType == null || chartType.isBlank() ? "chart" : "chart(" + chartType + ")";
            }
            case "table" -> "table";
            case "tabs" -> "tabs";
            case "timeline" -> "timeline";
            case "tree" -> "tree";
            case "steps" -> "steps";
            case "biz-calendar" -> "widget:biz-calendar";
            case "flex" -> {
                if (name.contains("stats-row") || name.contains("statsrow") || name.contains("统计")) {
                    yield "stats-row";
                }
                if (name.contains("legend") || name.contains("图例")) {
                    yield "legend";
                }
                yield null;
            }
            default -> null;
        };
    }

    private static int lcsLength(List<String> a, List<String> b) {
        int n = a.size();
        int m = b.size();
        int[][] dp = new int[n + 1][m + 1];
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                if (blockTokenMatches(a.get(i - 1), b.get(j - 1))) {
                    dp[i][j] = dp[i - 1][j - 1] + 1;
                } else {
                    dp[i][j] = Math.max(dp[i - 1][j], dp[i][j - 1]);
                }
            }
        }
        return dp[n][m];
    }

    /**
     * 20261227-chenweihua STOP-STUDIO-AI-22 R1：区块 token 匹配。泛 chart 期望（如 chart(canvas)、chart(canvas/svg)
     * 归一后的 "chart"）匹配任意具体图表类型 token（chart(line) 等）；其余仍精确匹配。
     */
    private static boolean blockTokenMatches(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        if (expected.equals(actual)) {
            return true;
        }
        return "chart".equals(expected) && actual.startsWith("chart(");
    }

    private static double round4(double v) {
        return Math.round(v * 10000d) / 10000d;
    }
}
