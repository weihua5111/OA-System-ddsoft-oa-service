package org.flowengine.studio.application.ai.context;

import org.flowengine.studio.application.ai.catalog.CatalogComponent;
import org.flowengine.studio.application.ai.catalog.StudioCatalog;
import org.flowengine.studio.application.ai.catalog.StudioCatalogLoader;
import org.flowengine.studio.application.ai.design.StudioDesignSystem;
import org.flowengine.studio.application.ai.design.StudioDesignSystemLoader;
import org.flowengine.studio.application.ai.design.StudioDesignSystemPromptBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Studio AI 上下文装配器（纯计算、确定性）：按固定优先级与配置预算组装 prompt 片段。
 * <p>
 * 装配顺序（也是全局预算分配优先级）：
 * <ol>
 *   <li>Catalog 紧凑索引（每类型一行，段预算 catalogIndexBudgetChars）；</li>
 *   <li>Catalog 命中详情（关键词/分组检索命中类型的 propsSchema + ai.examples 摘要，段预算 catalogDetailBudgetChars）；</li>
 *   <li>设计系统（复用既有 {@link StudioDesignSystemPromptBuilder}，段预算 designSystemBudgetChars）；</li>
 *   <li>页面摘要（{@link PageSummaryBuilder}，段预算 pageSummaryBudgetChars）；</li>
 *   <li>Block 模板摘要（{@link BlockRetriever} 检索命中，段预算 blockSummaryBudgetChars）。</li>
 * </ol>
 * 每段先受自身段预算约束，再受总预算剩余额度约束；总字符数永不超过 {@code totalBudgetChars}，
 * 裁剪原因写入 {@link ContextAssemblyResult#trims()}，各段原始/纳入字符数写入 sections 便于观测。
 * 同一输入两次装配逐字符一致。
 * 20261227-chenweihua STUDIO-AI-13 WP1
 */
@Component
public class StudioContextAssembler {

    /** 计算「未裁剪原文」时使用的足够大预算（仅用于统计 rawChars，不进入 prompt）。 */
    private static final int FULL_BUDGET_CHARS = 1_000_000;
    private static final String SECTION_SEPARATOR = "\n\n";

    private final ContextProperties properties;
    private final ContextBudget budget;
    private final StudioDesignSystem designSystem;
    private final StudioDesignSystemPromptBuilder designPromptBuilder;
    private final CatalogRetriever catalogRetriever;
    private final BlockRetriever blockRetriever;
    private final PageSummaryBuilder pageSummaryBuilder;
    private final int maxDetailTypes;
    private final int maxBlockResults;

    @Autowired
    public StudioContextAssembler(ContextProperties properties) {
        this(properties,
                StudioCatalogLoader.shared(),
                StudioDesignSystemLoader.shared(),
                BlockRetriever.loadDefault(properties),
                CatalogExamples.loadDefault(),
                new StudioDesignSystemPromptBuilder(),
                new PageSummaryBuilder());
    }

    public StudioContextAssembler(ContextProperties properties,
                                  StudioCatalog catalog,
                                  StudioDesignSystem designSystem,
                                  BlockRetriever blockRetriever,
                                  CatalogExamples examples,
                                  StudioDesignSystemPromptBuilder designPromptBuilder,
                                  PageSummaryBuilder pageSummaryBuilder) {
        this.properties = Objects.requireNonNull(properties, "properties");
        this.budget = new ContextBudget(properties);
        Objects.requireNonNull(catalog, "catalog");
        this.designSystem = Objects.requireNonNull(designSystem, "designSystem");
        this.blockRetriever = blockRetriever == null ? BlockRetriever.empty() : blockRetriever;
        this.designPromptBuilder = designPromptBuilder == null
                ? new StudioDesignSystemPromptBuilder() : designPromptBuilder;
        this.pageSummaryBuilder = pageSummaryBuilder == null ? new PageSummaryBuilder() : pageSummaryBuilder;
        this.catalogRetriever = new CatalogRetriever(catalog,
                examples == null ? CatalogExamples.empty() : examples,
                properties.getCatalogMaxExamplesPerType(),
                properties.getCatalogMaxIndexPropsPerType());
        this.maxDetailTypes = Math.max(1, properties.getCatalogMaxDetailTypes());
        this.maxBlockResults = Math.max(1, properties.getBlockMaxResults());
    }

    public ContextAssemblyResult assemble(ContextAssemblyRequest request) {
        ContextAssemblyRequest normalized = request == null
                ? new ContextAssemblyRequest("", List.of(), "", "", List.of(), "") : request;

        // 1) 计算各段「未裁剪原文」（用于 rawChars 统计与裁剪记录），以及各段预算内渲染器所需输入。
        String rawCatalogIndex = catalogRetriever.compactIndex(FULL_BUDGET_CHARS);
        List<CatalogComponent> catalogHits = catalogRetriever.retrieve(
                normalized.query(), normalized.catalogGroups(), maxDetailTypes);
        String rawCatalogDetail = catalogHits.isEmpty() ? "" : catalogRetriever.details(catalogHits, FULL_BUDGET_CHARS);
        String rawDesignSystem = designPromptBuilder.trim(designSystem, FULL_BUDGET_CHARS);
        PageSummaryBuilder.PageSummary pageSummary = pageSummaryBuilder.build(
                normalized.pageContentJson(), normalized.selectedNodeIds(), normalized.selectionContextJson(),
                FULL_BUDGET_CHARS);
        String rawPageSummary = pageSummary.rendered();
        List<BlockSummary> blockHits = blockRetriever.retrieve(
                normalized.query(), blockCategoryList(normalized.blockCategory()), maxBlockResults);
        String rawBlockSummary = blockHits.isEmpty() ? "" : blockRetriever.render(blockHits, FULL_BUDGET_CHARS);

        String[] raws = new String[]{
                rawCatalogIndex, rawCatalogDetail, rawDesignSystem, rawPageSummary, rawBlockSummary
        };

        int totalBudgetChars = budget.totalBudgetChars();
        int remaining = totalBudgetChars;
        StringBuilder fragment = new StringBuilder();
        List<ContextAssemblyResult.SectionStat> stats = new ArrayList<>();
        List<ContextAssemblyResult.TrimRecord> trims = new ArrayList<>();
        String[] includedTexts = new String[ContextAssemblyResult.Section.values().length];

        ContextAssemblyResult.Section[] order = ContextAssemblyResult.Section.values();
        for (int i = 0; i < order.length; i++) {
            ContextAssemblyResult.Section section = order[i];
            String raw = raws[i];
            int sectionCap = budget.sectionBudget(section);
            boolean hasSeparator = fragment.length() > 0;
            int separatorCost = hasSeparator ? SECTION_SEPARATOR.length() : 0;
            int allowance = Math.max(0, Math.min(sectionCap, remaining - separatorCost));
            String included;
            if (allowance <= 0) {
                included = "";
            } else {
                included = renderSection(section, allowance, catalogHits, blockHits, normalized);
            }
            if (!included.isEmpty()) {
                if (hasSeparator) {
                    fragment.append(SECTION_SEPARATOR);
                    remaining -= SECTION_SEPARATOR.length();
                }
                fragment.append(included);
                remaining -= included.length();
            }
            includedTexts[i] = included;
            int rawChars = raw.length();
            int includedChars = included.length();
            boolean trimmed = includedChars < rawChars;
            String note = "within-budget";
            if (trimmed) {
                String reason;
                if (allowance <= 0) {
                    reason = "TOTAL_BUDGET_EXHAUSTED";
                } else if (rawChars > sectionCap) {
                    reason = "SECTION_BUDGET_CAP";
                } else {
                    reason = "TOTAL_BUDGET_LIMIT";
                }
                note = reason;
                trims.add(new ContextAssemblyResult.TrimRecord(section, rawChars, includedChars, reason));
            }
            stats.add(new ContextAssemblyResult.SectionStat(
                    section, allowance, rawChars, includedChars,
                    budget.estimateTokens(includedChars), trimmed, note));
        }

        String promptFragment = fragment.toString();
        // 防御性硬保证：总长永不超过总预算
        if (promptFragment.length() > totalBudgetChars) {
            promptFragment = ContextText.clip(promptFragment, totalBudgetChars);
        }
        return new ContextAssemblyResult(
                includedTexts[0], includedTexts[1], includedTexts[2], includedTexts[3], includedTexts[4],
                promptFragment,
                stats,
                trims,
                promptFragment.length(),
                budget.estimateTokens(promptFragment.length()),
                totalBudgetChars);
    }

    private String renderSection(ContextAssemblyResult.Section section,
                                 int allowance,
                                 List<CatalogComponent> catalogHits,
                                 List<BlockSummary> blockHits,
                                 ContextAssemblyRequest request) {
        return switch (section) {
            case CATALOG_INDEX -> catalogRetriever.compactIndex(allowance);
            case CATALOG_DETAIL -> catalogHits.isEmpty() ? "" : catalogRetriever.details(catalogHits, allowance);
            case DESIGN_SYSTEM -> designPromptBuilder.trim(designSystem, allowance);
            case PAGE_SUMMARY -> pageSummaryBuilder.build(
                    request.pageContentJson(), request.selectedNodeIds(), request.selectionContextJson(),
                    allowance).rendered();
            case BLOCK_SUMMARY -> blockHits.isEmpty() ? "" : blockRetriever.render(blockHits, allowance);
        };
    }

    private static List<String> blockCategoryList(String blockCategory) {
        if (blockCategory == null || blockCategory.isBlank()) {
            return List.of();
        }
        return List.of(blockCategory.trim());
    }

    /** 暴露配置视图（只读），便于集成方观测预算参数。 */
    public ContextBudget budget() {
        return budget;
    }

    /** 暴露已加载的 Block 检索器状态（用于集成/测试观测快照是否可用）。 */
    public BlockRetriever blockRetriever() {
        return blockRetriever;
    }

    public ContextProperties properties() {
        return properties;
    }
}
