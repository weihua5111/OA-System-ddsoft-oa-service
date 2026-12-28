package org.flowengine.studio.application.ai.context;

import java.util.Objects;

/**
 * 上下文预算视图：由 {@link ContextProperties} 归一化得到，提供各段字符预算与估算 token 口径。
 * 20261227-chenweihua STUDIO-AI-13 WP1
 */
public final class ContextBudget {

    private final int totalBudgetChars;
    private final int catalogIndexBudgetChars;
    private final int catalogDetailBudgetChars;
    private final int designSystemBudgetChars;
    private final int pageSummaryBudgetChars;
    private final int blockSummaryBudgetChars;
    private final int estimatedCharsPerToken;

    public ContextBudget(ContextProperties properties) {
        Objects.requireNonNull(properties, "properties");
        if (properties.getTotalBudgetChars() <= 0) {
            throw new IllegalArgumentException("上下文总预算必须大于 0: " + properties.getTotalBudgetChars());
        }
        this.totalBudgetChars = properties.getTotalBudgetChars();
        this.catalogIndexBudgetChars = Math.max(0, properties.getCatalogIndexBudgetChars());
        this.catalogDetailBudgetChars = Math.max(0, properties.getCatalogDetailBudgetChars());
        this.designSystemBudgetChars = Math.max(0, properties.getDesignSystemBudgetChars());
        this.pageSummaryBudgetChars = Math.max(0, properties.getPageSummaryBudgetChars());
        this.blockSummaryBudgetChars = Math.max(0, properties.getBlockSummaryBudgetChars());
        this.estimatedCharsPerToken = Math.max(1, properties.getEstimatedCharsPerToken());
    }

    public int totalBudgetChars() {
        return totalBudgetChars;
    }

    public int estimatedCharsPerToken() {
        return estimatedCharsPerToken;
    }

    public int sectionBudget(ContextAssemblyResult.Section section) {
        return switch (section) {
            case CATALOG_INDEX -> catalogIndexBudgetChars;
            case CATALOG_DETAIL -> catalogDetailBudgetChars;
            case DESIGN_SYSTEM -> designSystemBudgetChars;
            case PAGE_SUMMARY -> pageSummaryBudgetChars;
            case BLOCK_SUMMARY -> blockSummaryBudgetChars;
        };
    }

    /** 估算 token：向上取整 chars / estimatedCharsPerToken（仅供预算与观测，不以估算替代真实 usage）。 */
    public int estimateTokens(int chars) {
        if (chars <= 0) {
            return 0;
        }
        return (chars + estimatedCharsPerToken - 1) / estimatedCharsPerToken;
    }
}
