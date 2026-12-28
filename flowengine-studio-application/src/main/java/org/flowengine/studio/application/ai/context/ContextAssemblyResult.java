package org.flowengine.studio.application.ai.context;

import java.util.List;

/**
 * 上下文装配结果：各段 prompt 片段 + 合并后的 promptFragment + 各段统计 + 裁剪记录。
 * 不变量：{@code totalChars <= totalBudgetChars}；{@code estimatedTokens} 为按配置字符/token 比的估算值。
 * 20261227-chenweihua STUDIO-AI-13 WP1
 */
public record ContextAssemblyResult(
        String catalogIndex,
        String catalogDetail,
        String designSystem,
        String pageSummary,
        String blockSummary,
        String promptFragment,
        List<SectionStat> sections,
        List<TrimRecord> trims,
        int totalChars,
        int estimatedTokens,
        int totalBudgetChars
) {

    /** 段枚举，声明顺序即全局预算分配优先级（Catalog 索引 → Catalog 详情 → 设计系统 → 页面摘要 → Block 摘要）。 */
    public enum Section {
        CATALOG_INDEX,
        CATALOG_DETAIL,
        DESIGN_SYSTEM,
        PAGE_SUMMARY,
        BLOCK_SUMMARY
    }

    /** 单段统计：预算上限/未裁剪原文长度/实际纳入长度/估算 token/是否裁剪/备注。 */
    public record SectionStat(
            Section section,
            int budgetChars,
            int rawChars,
            int includedChars,
            int estimatedTokens,
            boolean trimmed,
            String note
    ) {
        public SectionStat {
            note = note == null ? "" : note;
        }
    }

    /** 裁剪记录：段、裁剪前长度、纳入长度、原因（SECTION_BUDGET_CAP / TOTAL_BUDGET_LIMIT / TOTAL_BUDGET_EXHAUSTED）。 */
    public record TrimRecord(Section section, int rawChars, int includedChars, String reason) {
    }

    public ContextAssemblyResult {
        catalogIndex = catalogIndex == null ? "" : catalogIndex;
        catalogDetail = catalogDetail == null ? "" : catalogDetail;
        designSystem = designSystem == null ? "" : designSystem;
        pageSummary = pageSummary == null ? "" : pageSummary;
        blockSummary = blockSummary == null ? "" : blockSummary;
        promptFragment = promptFragment == null ? "" : promptFragment;
        sections = sections == null ? List.of() : List.copyOf(sections);
        trims = trims == null ? List.of() : List.copyOf(trims);
    }

    public boolean withinBudget() {
        return totalChars <= totalBudgetChars;
    }

    public SectionStat stat(Section section) {
        for (SectionStat stat : sections) {
            if (stat.section() == section) {
                return stat;
            }
        }
        return null;
    }

    public String sectionText(Section section) {
        return switch (section) {
            case CATALOG_INDEX -> catalogIndex;
            case CATALOG_DETAIL -> catalogDetail;
            case DESIGN_SYSTEM -> designSystem;
            case PAGE_SUMMARY -> pageSummary;
            case BLOCK_SUMMARY -> blockSummary;
        };
    }
}
