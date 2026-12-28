package org.flowengine.studio.application.ai.context;

import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.ai.generation.StudioAiGenerationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 生成 token / 估算成本统计器（STUDIO-AI-13 WP2）。
 * <ul>
 *   <li>价格表可配置：{@code default-input-price-per-1k}/{@code default-output-price-per-1k}
 *       与 {@code model-prices.<key>.input-per-1k/output-per-1k}（精确 key 优先，其次最长前缀）；
 *       默认价格为 0（不臆造单价，需运营配置后成本才有意义）；</li>
 *   <li>数据来源一：领域仓储 {@link StudioAiGenerationRepository}（{@code studio_ai_generation} 行，
 *       租户隔离由持久化插件保证），按模型/状态/时间过滤聚合；</li>
 *   <li>数据来源二：进程内成本事件聚合接口 {@link #record(CostEvent)}，按租户/模型/时间统计，
 *       用于编排层在 run 结束时上报（有界内存，长期统计以仓储表为准）。</li>
 * </ul>
 * 同一输入聚合结果按模型/租户 key 排序，确定性可复现。
 * 20261227-chenweihua STUDIO-AI-13 WP2
 */
@Component
public class GenerationCostTracker {

    /** 进程内成本事件上限（超出丢弃最旧事件，防止无界增长）。 */
    public static final int MAX_EVENTS = 20_000;
    private static final int DEFAULT_QUERY_LIMIT = 200;

    /** 成本事件（租户维度 + 模型 + token + 状态 + 时间）。 */
    public record CostEvent(
            String tenantId,
            Long projectId,
            String runId,
            String modelKey,
            String status,
            int promptTokens,
            int completionTokens,
            Integer latencyMs,
            Instant occurredAt
    ) {
        public CostEvent {
            tenantId = tenantId == null ? "" : tenantId;
            modelKey = modelKey == null || modelKey.isBlank() ? "unknown" : modelKey;
            status = status == null ? "" : status;
            promptTokens = Math.max(0, promptTokens);
            completionTokens = Math.max(0, completionTokens);
            occurredAt = occurredAt == null ? Instant.EPOCH : occurredAt;
        }
    }

    /** 模型或租户维度的成本统计。 */
    public record ModelCostStat(
            String key,
            int runs,
            long promptTokens,
            long completionTokens,
            long totalTokens,
            double estimatedCostUsd
    ) {
    }

    /** 汇总报告：总 token/成本 + 按模型 + 按租户（无租户来源时为空映射）。 */
    public record CostReport(
            int runs,
            long promptTokens,
            long completionTokens,
            long totalTokens,
            double estimatedCostUsd,
            Map<String, ModelCostStat> byModel,
            Map<String, ModelCostStat> byTenant,
            Instant from,
            Instant to
    ) {
        public CostReport {
            byModel = byModel == null ? Map.of()
                    : Collections.unmodifiableMap(new LinkedHashMap<>(byModel));
            byTenant = byTenant == null ? Map.of()
                    : Collections.unmodifiableMap(new LinkedHashMap<>(byTenant));
        }

        public boolean empty() {
            return runs == 0;
        }
    }

    private final ContextProperties properties;
    private final Clock clock;
    private final List<CostEvent> events = new ArrayList<>();

    @Autowired
    public GenerationCostTracker(ContextProperties properties) {
        this(properties, Clock.systemUTC());
    }

    public GenerationCostTracker(ContextProperties properties, Clock clock) {
        this.properties = properties == null ? new ContextProperties() : properties;
        this.clock = clock == null ? Clock.systemUTC() : clock;
    }

    /** 解析模型价格 [输入每1K, 输出每1K]：精确 key → 最长前缀 → 默认价格。 */
    public double[] priceFor(String modelKey) {
        double input = finiteNonNegative(properties.getDefaultInputPricePer1k());
        double output = finiteNonNegative(properties.getDefaultOutputPricePer1k());
        Map<String, ContextProperties.ModelPrice> prices = properties.getModelPrices();
        if (prices == null || prices.isEmpty() || modelKey == null || modelKey.isBlank()) {
            return new double[]{input, output};
        }
        String key = modelKey.trim();
        String lowerKey = key.toLowerCase(java.util.Locale.ROOT);
        ContextProperties.ModelPrice exact = null;
        String bestPrefix = null;
        ContextProperties.ModelPrice prefixPrice = null;
        for (Map.Entry<String, ContextProperties.ModelPrice> entry : prices.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                continue;
            }
            String candidate = entry.getKey().trim();
            String lowerCandidate = candidate.toLowerCase(java.util.Locale.ROOT);
            if (lowerCandidate.equals(lowerKey)) {
                exact = entry.getValue();
                break;
            }
            if (!lowerCandidate.isEmpty() && lowerKey.startsWith(lowerCandidate)
                    && (bestPrefix == null || candidate.length() > bestPrefix.length())) {
                bestPrefix = candidate;
                prefixPrice = entry.getValue();
            }
        }
        ContextProperties.ModelPrice matched = exact != null ? exact : prefixPrice;
        if (matched != null) {
            input = finiteNonNegative(matched.getInputPer1k());
            output = finiteNonNegative(matched.getOutputPer1k());
        }
        return new double[]{input, output};
    }

    /** 估算成本（USD）：(promptTokens/1000)*输入单价 + (completionTokens/1000)*输出单价，保留 6 位小数。 */
    public double estimateCostUsd(String modelKey, int promptTokens, int completionTokens) {
        double[] price = priceFor(modelKey);
        long prompt = Math.max(0, promptTokens);
        long completion = Math.max(0, completionTokens);
        double cost = (prompt / 1000.0d) * price[0] + (completion / 1000.0d) * price[1];
        return ContextText.round6(cost);
    }

    /** 记录一条成本事件（进程内聚合；occurredAt 缺省用当前时钟）。 */
    public CostEvent record(String tenantId, Long projectId, String runId, String modelKey, String status,
                            int promptTokens, int completionTokens, Integer latencyMs) {
        CostEvent event = new CostEvent(tenantId, projectId, runId, modelKey, status,
                promptTokens, completionTokens, latencyMs, clock.instant());
        record(event);
        return event;
    }

    public void record(CostEvent event) {
        if (event == null) {
            return;
        }
        synchronized (events) {
            events.add(event);
            while (events.size() > MAX_EVENTS) {
                events.remove(0);
            }
        }
    }

    public List<CostEvent> events() {
        synchronized (events) {
            return List.copyOf(events);
        }
    }

    public void clearEvents() {
        synchronized (events) {
            events.clear();
        }
    }

    /** 从仓储读取当前租户最近 run 并聚合（from/to 为可空时间窗，tenantId 可空仅用于 byTenant 标注）。 */
    public CostReport summarizeRepository(StudioAiGenerationRepository repository, String tenantId,
                                          LocalDateTime from, LocalDateTime to, int limit) {
        if (repository == null) {
            return emptyReport(null, null);
        }
        int safeLimit = limit <= 0 ? DEFAULT_QUERY_LIMIT : Math.min(limit, 2000);
        List<StudioAiGeneration> rows = repository.selectListByCondition(null, null, null, safeLimit);
        return summarizeRows(rows, tenantId, from, to);
    }

    public CostReport summarizeRepository(StudioAiGenerationRepository repository, int limit) {
        return summarizeRepository(repository, null, null, null, limit);
    }

    /** 聚合 {@code studio_ai_generation} 行：按模型 + 时间窗 + 状态无关的 token/成本统计。 */
    public CostReport summarizeRows(List<StudioAiGeneration> rows, String tenantId,
                                    LocalDateTime from, LocalDateTime to) {
        ZoneId zone = ZoneId.systemDefault();
        Instant fromInstant = from == null ? null : from.atZone(zone).toInstant();
        Instant toInstant = to == null ? null : to.atZone(zone).toInstant();
        if (rows == null || rows.isEmpty()) {
            return emptyReport(fromInstant, toInstant);
        }
        Aggregator aggregator = new Aggregator();
        String tenantKey = tenantId == null || tenantId.isBlank() ? "unknown" : tenantId.trim();
        for (StudioAiGeneration row : rows) {
            if (row == null) {
                continue;
            }
            LocalDateTime created = row.getCreateTime();
            if (from != null && (created == null || created.isBefore(from))) {
                continue;
            }
            if (to != null && (created == null || created.isAfter(to))) {
                continue;
            }
            int prompt = row.getPromptTokens() == null ? 0 : Math.max(0, row.getPromptTokens());
            int completion = row.getCompletionTokens() == null ? 0 : Math.max(0, row.getCompletionTokens());
            String model = row.getModelKey() == null || row.getModelKey().isBlank() ? "unknown" : row.getModelKey();
            double cost = estimateCostUsd(model, prompt, completion);
            aggregator.add(tenantKey, model, prompt, completion, cost);
        }
        return aggregator.report(fromInstant, toInstant);
    }

    /** 聚合进程内成本事件：按租户（tenantId 非空时仅该租户）+ 时间窗。 */
    public CostReport summarizeEvents(String tenantId, Instant from, Instant to) {
        List<CostEvent> snapshot;
        synchronized (events) {
            snapshot = List.copyOf(events);
        }
        Aggregator aggregator = new Aggregator();
        for (CostEvent event : snapshot) {
            if (tenantId != null && !tenantId.isBlank() && !tenantId.trim().equals(event.tenantId())) {
                continue;
            }
            if (from != null && event.occurredAt().isBefore(from)) {
                continue;
            }
            if (to != null && event.occurredAt().isAfter(to)) {
                continue;
            }
            double cost = estimateCostUsd(event.modelKey(), event.promptTokens(), event.completionTokens());
            aggregator.add(event.tenantId().isBlank() ? "unknown" : event.tenantId(),
                    event.modelKey(), event.promptTokens(), event.completionTokens(), cost);
        }
        return aggregator.report(from, to);
    }

    private static CostReport emptyReport(Instant from, Instant to) {
        return new CostReport(0, 0L, 0L, 0L, 0.0d, Map.of(), Map.of(), from, to);
    }

    private static double finiteNonNegative(double value) {
        return Double.isFinite(value) && value > 0 ? value : 0.0d;
    }

    private static final class Aggregator {
        private int runs;
        private long promptTokens;
        private long completionTokens;
        private double cost;
        private final Map<String, MutableStat> models = new TreeMap<>();
        private final Map<String, MutableStat> tenants = new TreeMap<>();

        void add(String tenantKey, String modelKey, int prompt, int completion, double eventCost) {
            runs++;
            promptTokens += prompt;
            completionTokens += completion;
            cost += eventCost;
            models.computeIfAbsent(modelKey, MutableStat::new).add(prompt, completion, eventCost);
            tenants.computeIfAbsent(tenantKey, MutableStat::new).add(prompt, completion, eventCost);
        }

        CostReport report(Instant from, Instant to) {
            Map<String, ModelCostStat> byModel = new LinkedHashMap<>();
            models.forEach((key, stat) -> byModel.put(key, stat.toStat()));
            Map<String, ModelCostStat> byTenant = new LinkedHashMap<>();
            tenants.forEach((key, stat) -> byTenant.put(key, stat.toStat()));
            return new CostReport(runs, promptTokens, completionTokens, promptTokens + completionTokens,
                    ContextText.round6(cost), byModel, byTenant, from, to);
        }
    }

    private static final class MutableStat {
        private final String key;
        private int runs;
        private long promptTokens;
        private long completionTokens;
        private double cost;

        MutableStat(String key) {
            this.key = key;
        }

        void add(int prompt, int completion, double eventCost) {
            runs++;
            promptTokens += prompt;
            completionTokens += completion;
            cost += eventCost;
        }

        ModelCostStat toStat() {
            return new ModelCostStat(key, runs, promptTokens, completionTokens,
                    promptTokens + completionTokens, ContextText.round6(cost));
        }
    }
}
