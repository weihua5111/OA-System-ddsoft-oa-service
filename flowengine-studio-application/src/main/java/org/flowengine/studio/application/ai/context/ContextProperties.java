package org.flowengine.studio.application.ai.context;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Studio AI 上下文装配 / 检索 / 成本与预算控制配置。
 * <p>
 * 统一口径：类内字段均带开箱即用默认值（配置文件可不写）；Spring Boot 配置
 * （application*.yml 的 {@code flowengine.studio.ai.context.*}）与同名环境变量
 * （如 {@code FLOWENGINE_STUDIO_AI_CONTEXT_TOTAL_BUDGET_CHARS}）存在时按 Spring 属性优先级覆盖默认值，
 * 不强制任何配置项。
 * <p>
 * 价格表默认 0（不臆造模型单价）：成本估算为 0，需运营按实际计费在配置或环境变量中登记
 * {@code default-input-price-per-1k}/{@code default-output-price-per-1k}/{@code model-prices.*} 后才有成本意义；
 * 即便价格为 0，token 预算与调用次数预算仍然生效。
 * 20261227-chenweihua STUDIO-AI-13 WP1/WP2
 */
@Data
@Component
@ConfigurationProperties(prefix = "flowengine.studio.ai.context")
public class ContextProperties {

    /** 上下文总字符预算（硬上限，prompt 片段总长不超过该值；默认 12000 与既有 Catalog 裁剪预算一致）。 */
    private int totalBudgetChars = 12000;
    /** Catalog 紧凑索引字符预算（每类型一行）。 */
    private int catalogIndexBudgetChars = 3000;
    /** Catalog 命中详情字符预算（propsSchema + ai.examples 摘要）。 */
    private int catalogDetailBudgetChars = 3000;
    /** 设计系统 prompt 字符预算。 */
    private int designSystemBudgetChars = 2400;
    /** 页面摘要字符预算。 */
    private int pageSummaryBudgetChars = 1800;
    /** Block 模板摘要字符预算。 */
    private int blockSummaryBudgetChars = 1200;
    /** token 估算字符数（约每 token 字符数，用于预算内估算，不替代真实 token 计数）。 */
    private int estimatedCharsPerToken = 4;
    /** 检索命中的 Catalog 详情类型数量上限。 */
    private int catalogMaxDetailTypes = 8;
    /** 每个 Catalog 命中类型附带的 ai.examples 摘要数量上限。 */
    private int catalogMaxExamplesPerType = 1;
    /** Catalog 紧凑索引每类型列出的关键 props 名称数量上限。 */
    private int catalogMaxIndexPropsPerType = 8;
    /** 检索命中的 Block 摘要数量上限。 */
    private int blockMaxResults = 8;

    /** 视觉链路单 run 模型调用次数上限（含 Plan/Generate/Repair/Diff 视觉调用）。 */
    private int visualMaxModelCalls = 8;
    /** 视觉链路单 run token 上限（prompt + completion 累计）。 */
    private long visualMaxTokens = 60000L;
    /** 视觉链路单 run 估算成本上限（USD，价格表为 0 时成本恒为 0）。 */
    private double visualMaxCostUsd = 1.0d;
    /** 视觉链路默认 diff 迭代轮数上限（产品口径 ≤3，配置超过 3 时硬夹到 3）。 */
    private int visualMaxDiffRounds = 3;

    /** 默认输入价格（每 1K token，USD；默认 0=未配置）。 */
    private double defaultInputPricePer1k = 0.0d;
    /** 默认输出价格（每 1K token，USD；默认 0=未配置）。 */
    private double defaultOutputPricePer1k = 0.0d;
    /** 按模型 key（精确或前缀）覆盖的价格表；key 如 endpoint:model 或 model 名称。 */
    private Map<String, ModelPrice> modelPrices = new LinkedHashMap<>();

    /** 日累计 token 预算阈值（超过触发降级标记；<=0 表示关闭该阈值）。 */
    private long dailyTokenBudget = 5_000_000L;
    /** 日累计估算成本预算阈值（USD；<=0 表示关闭该阈值）。 */
    private double dailyCostBudgetUsd = 10.0d;
    /** 单 run token 预算阈值（超过触发降级标记；<=0 表示关闭）。 */
    private long runTokenBudget = 100_000L;
    /** 单 run 估算成本预算阈值（USD；<=0 表示关闭）。 */
    private double runCostBudgetUsd = 2.0d;
    /** 告警比例：达到预算该比例即 WARN（0~1）。 */
    private double budgetWarnRatio = 0.8d;

    /** 生成结果缓存开关（默认关闭；开启后按租户/项目隔离 + TTL 复用）。 */
    private boolean cacheEnabled = false;
    /** 生成缓存 TTL（秒；默认短 TTL 120 秒）。 */
    private long cacheTtlSeconds = 120L;
    /** 生成缓存最大条目数（超出按过期优先、最早到期优先淘汰）。 */
    private int cacheMaxEntries = 256;

    /** 提示词版本化根目录（仓库相对路径；版本子目录由 promptsVersion 决定）。 */
    private String promptsDir = "spec/prompts/studio-generation";
    /** 提示词版本（默认 v1）。 */
    private String promptsVersion = "v1";
    /** Block 快照路径显式覆盖（空=按 studio.ai.blocks-path / STUDIO_BLOCKS_PATH / 逐级向上查找）。 */
    private String blocksSnapshotPath = "";

    /** 单个模型的 token 单价（USD / 1K token）。 */
    @Data
    public static class ModelPrice {
        /** 每 1K 输入 token 价格（USD）。 */
        private double inputPer1k = 0.0d;
        /** 每 1K 输出 token 价格（USD）。 */
        private double outputPer1k = 0.0d;
    }
}
