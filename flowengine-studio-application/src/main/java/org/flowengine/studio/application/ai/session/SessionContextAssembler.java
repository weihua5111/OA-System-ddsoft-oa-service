package org.flowengine.studio.application.ai.session;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.application.ai.context.ContextAssemblyResult;
import org.flowengine.studio.application.ai.context.ContextBudget;
import org.flowengine.studio.application.ai.context.ContextProperties;
import org.flowengine.studio.application.ai.context.ContextText;
import org.flowengine.studio.application.ai.context.PageSummaryBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * STUDIO-AI-10 会话上下文装配器：
 * <ul>
 *   <li>页面摘要复用 AI-13 的 {@link PageSummaryBuilder}（白名单字段：结构树/节点 id 索引/选区摘要，
 *       不输出 style/events/dataSources/未授权 props 字段，防泄露）；</li>
 *   <li>token 预算复用 {@link ContextBudget} 与 {@link ContextProperties} 默认值（不在本类另立口径）；</li>
 *   <li>装配优先级：页面摘要（固定上限 pageSummaryBudgetChars）→ 历史轮次（剩余预算内，按新到旧装入，
 *       超预算时优先裁剪最旧历史轮次）；</li>
 *   <li>确定性输出：同输入必得同渲染文本（历史行不渲染时间戳）。</li>
 * </ul>
 * 20261227-chenweihua STUDIO-AI-10
 */
public final class SessionContextAssembler {

    /** 持久化历史最多保留轮次。 */
    public static final int MAX_HISTORY_TURNS = 20;
    private static final int MAX_INSTRUCTION_CHARS = 120;
    private static final String HISTORY_HEADER = "\n\n历史轮次（最近成功编辑）：\n";
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final PageSummaryBuilder PAGE_SUMMARY_BUILDER = new PageSummaryBuilder();

    private SessionContextAssembler() {
    }

    public record SessionContext(
            String pageSummary,
            String selectionSummary,
            String historySummary,
            String rendered,
            int chars,
            int estimatedTokens,
            boolean pageSummaryTruncated,
            int totalTurns,
            int includedTurns,
            int droppedTurns,
            List<String> trims
    ) {
        public SessionContext {
            pageSummary = pageSummary == null ? "" : pageSummary;
            selectionSummary = selectionSummary == null ? "" : selectionSummary;
            historySummary = historySummary == null ? "" : historySummary;
            rendered = rendered == null ? "" : rendered;
            trims = trims == null ? List.of() : List.copyOf(trims);
        }
    }

    public static SessionContext assemble(String pageContentJson, List<String> selectedNodeIds,
                                          String selectionJson, String historyJson) {
        return assemble(pageContentJson, selectedNodeIds, selectionJson, historyJson,
                new ContextBudget(new ContextProperties()));
    }

    /**
     * @param budget 上下文预算（为空时使用 ContextProperties 默认值；token 估算复用 ContextBudget.estimateTokens）
     */
    public static SessionContext assemble(String pageContentJson, List<String> selectedNodeIds,
                                          String selectionJson, String historyJson, ContextBudget budget) {
        ContextBudget safeBudget = budget == null ? new ContextBudget(new ContextProperties()) : budget;
        int totalBudget = safeBudget.totalBudgetChars();
        int pageBudget = safeBudget.sectionBudget(ContextAssemblyResult.Section.PAGE_SUMMARY);
        if (pageBudget <= 0) {
            pageBudget = Math.max(1, totalBudget / 2);
        }
        pageBudget = Math.min(pageBudget, totalBudget);
        List<String> trims = new ArrayList<>();
        PageSummaryBuilder.PageSummary summary =
                PAGE_SUMMARY_BUILDER.build(pageContentJson, selectedNodeIds, selectionJson, pageBudget);
        if (summary.truncated()) {
            trims.add("pageSummary:truncated");
        }
        List<String> historyLines = renderHistoryLines(historyJson, trims);
        int totalTurns = historyLines.size();
        int remaining = Math.max(0, totalBudget - summary.rendered().length() - HISTORY_HEADER.length());
        List<String> included = new ArrayList<>();
        int used = 0;
        for (int i = historyLines.size() - 1; i >= 0; i--) {
            String line = historyLines.get(i);
            int extra = line.length() + (included.isEmpty() ? 0 : 1);
            if (used + extra > remaining) {
                break;
            }
            included.add(0, line);
            used += extra;
        }
        if (included.isEmpty() && !historyLines.isEmpty() && remaining > 8) {
            String clipped = ContextText.clip(historyLines.get(historyLines.size() - 1), remaining);
            if (!clipped.isBlank()) {
                included.add(clipped);
                trims.add("history:clipped");
            }
        }
        int droppedTurns = totalTurns - included.size();
        if (droppedTurns > 0) {
            trims.add("history:dropped=" + droppedTurns);
        }
        String historySummary = included.isEmpty() ? "（无历史轮次）" : String.join("\n", included);
        String historyBlock = HISTORY_HEADER + historySummary;
        int availableForHistory = Math.max(0, totalBudget - summary.rendered().length());
        if (historyBlock.length() > availableForHistory) {
            historyBlock = ContextText.clip(historyBlock, availableForHistory);
        }
        String rendered = summary.rendered() + historyBlock;
        int chars = rendered.length();
        return new SessionContext(
                summary.rendered(),
                summary.selectionSummary(),
                historySummary,
                rendered,
                chars,
                safeBudget.estimateTokens(chars),
                summary.truncated(),
                totalTurns,
                included.size(),
                droppedTurns,
                trims);
    }

    /** 渲染历史轮次行（只读白名单字段；畸形历史安全忽略并记录 trims）。 */
    public static List<String> renderHistoryLines(String historyJson, List<String> trims) {
        if (historyJson == null || historyJson.isBlank()) {
            return List.of();
        }
        List<String> lines = new ArrayList<>();
        try {
            JsonNode root = MAPPER.readTree(historyJson);
            if (root == null || !root.isArray()) {
                if (trims != null) {
                    trims.add("history:invalid");
                }
                return List.of();
            }
            for (JsonNode item : root) {
                if (item == null || !item.isObject()) {
                    continue;
                }
                lines.add(renderTurnLine(item));
            }
        } catch (Exception e) {
            if (trims != null) {
                trims.add("history:invalid");
            }
            return List.of();
        }
        if (lines.size() > MAX_HISTORY_TURNS) {
            return Collections.unmodifiableList(new ArrayList<>(
                    lines.subList(lines.size() - MAX_HISTORY_TURNS, lines.size())));
        }
        return lines;
    }

    private static String renderTurnLine(JsonNode item) {
        int turn = item.path("turn").asInt(0);
        String instruction = ContextText.compact(item.path("instruction").asText(""));
        instruction = ContextText.clip(instruction, MAX_INSTRUCTION_CHARS);
        StringBuilder line = new StringBuilder();
        line.append("- 第").append(turn <= 0 ? "?" : String.valueOf(turn)).append("轮：")
                .append(instruction.isEmpty() ? "（无指令摘要）" : instruction);
        List<String> bits = new ArrayList<>();
        List<String> ops = textList(item.get("ops"));
        if (!ops.isEmpty()) {
            bits.add("ops=" + String.join("/", ops));
        }
        List<String> added = textList(item.get("added"));
        if (!added.isEmpty()) {
            bits.add("added=[" + String.join(",", added) + "]");
        }
        List<String> updated = textList(item.get("updated"));
        if (!updated.isEmpty()) {
            bits.add("updated=[" + String.join(",", updated) + "]");
        }
        List<String> removed = textList(item.get("removed"));
        if (!removed.isEmpty()) {
            bits.add("removed=[" + String.join(",", removed) + "]");
        }
        long draftId = item.path("draftId").asLong(0L);
        if (draftId > 0) {
            bits.add("draft=#" + draftId);
        }
        if (!bits.isEmpty()) {
            line.append("（").append(String.join("；", bits)).append("）");
        }
        return line.toString();
    }

    private static List<String> textList(JsonNode array) {
        List<String> out = new ArrayList<>();
        if (array != null && array.isArray()) {
            for (JsonNode node : array) {
                if (node != null && !node.isNull() && !node.asText("").isBlank()) {
                    out.add(ContextText.clip(node.asText(), 64));
                }
            }
        }
        return out;
    }

    /** 便捷方法：供其他服务读取历史数组（不在模型提示词中输出原始 JSON）。 */
    public static List<Map<String, Object>> historyEntries(String historyJson) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (historyJson == null || historyJson.isBlank()) {
            return out;
        }
        try {
            JsonNode root = MAPPER.readTree(historyJson);
            if (root != null && root.isArray()) {
                for (JsonNode item : root) {
                    if (item != null && item.isObject()) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> map = MAPPER.convertValue(item, java.util.LinkedHashMap.class);
                        out.add(map);
                    }
                }
            }
        } catch (Exception ignored) {
            // 畸形历史安全忽略
        }
        return out;
    }
}
