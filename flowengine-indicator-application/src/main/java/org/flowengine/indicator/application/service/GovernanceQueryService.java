package org.flowengine.indicator.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.indicator.application.support.IndCacheSupport;
import org.flowengine.indicator.domain.calc.IndAnalytics;
import org.flowengine.indicator.domain.calc.IndCalculator;
import org.flowengine.indicator.domain.model.IndAlertInhibition;
import org.flowengine.indicator.domain.model.IndAlertMeta;
import org.flowengine.indicator.domain.model.IndAlertResult;
import org.flowengine.indicator.domain.model.IndAlertRoute;
import org.flowengine.indicator.domain.model.IndAlertRule;
import org.flowengine.indicator.domain.model.IndAlertSilence;
import org.flowengine.indicator.domain.model.IndAnomaly;
import org.flowengine.indicator.domain.model.IndIndicator;
import org.flowengine.indicator.domain.model.IndMonthSeries;
import org.flowengine.indicator.domain.model.IndPage;
import org.flowengine.indicator.domain.model.IndQualityIssue;
import org.flowengine.indicator.domain.model.IndQualityRow;
import org.flowengine.indicator.domain.model.IndQualityRule;
import org.flowengine.indicator.domain.model.IndQualitySummary;
import org.flowengine.indicator.domain.model.IndQuery;
import org.flowengine.indicator.domain.model.IndRuleTemplate;
import org.flowengine.indicator.domain.model.IndTrendSeries;
import org.flowengine.indicator.domain.repository.IndAlertRepository;
import org.flowengine.indicator.domain.repository.IndIndicatorRepository;
import org.flowengine.indicator.domain.repository.IndQualityRepository;
import org.flowengine.indicator.domain.repository.IndSeriesRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 20261115-chenweihua
 * 治理读应用服务（B3：告警治理 + 数据质量）。只注入 Repository 端口（规范 §5.4）。
 *
 * <p>关键口径：
 * <ul>
 *   <li>告警结果排序：先按灯色从差到好（LAMP_RANK 同前端 lamp.ts），再按用户 sort，最后分页；</li>
 *   <li>质量汇总 closeRate = closed/total*100（1 位），无问题时取 100；</li>
 *   <li>20261115-chenweihua newToday 取问题发现日等于「当日」的条数（当日＝真实系统日期，动态口径）。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GovernanceQueryService {

    private final IndAlertRepository alertRepository;
    private final IndQualityRepository qualityRepository;
    private final IndIndicatorRepository indicatorRepository;
    private final IndSeriesRepository seriesRepository;
    private final IndCacheSupport cacheSupport;

    /** 灯色排名：与前端 lamp.ts 的 LAMP_RANK 一致（warn 最差，none 未出数） */
    private static final Map<String, Integer> LAMP_RANK = Map.of(
        "warn", 4, "watch", 3, "normal", 2, "good", 1, "none", 0);

    /** 质量四性（与前端 constants.ts QUALITY_NATURES 一致） */
    private static final List<String> QUALITY_NATURES = List.of("及时性", "完整性", "合理性", "一致性");

    /** 质量灯色（与前端 constants.ts 一致，counts 里四色计数都要有键，缺色补 0） */
    private static final List<String> QUALITY_LAMPS = List.of("red", "yellow", "green", "gray");

    /** 闭环状态（与前端演示层 qualitySummary 的 closed 判定一致） */
    private static final String CLOSED_STATUS = "已闭环";

    /** 20261115-chenweihua 当日问题发现的判定基准日：取真实系统当日（接口态动态口径，不再固定演示日 2026-10-28） */
    private static String today() {
        return java.time.LocalDate.now().toString();
    }

    /** 预警规则（契约 alertRules：Paged<AlertRule>）。过滤在仓储，排序＋分页在这里（演示层口径） */
    public IndPage<IndAlertRule> alertRules(IndQuery query) {
        List<IndAlertRule> list = alertRepository.findRules(query).getList();
        list = IndPageSupport.sortByField(list, query.getSort(), "desc".equals(query.getOrder()));
        return IndPageSupport.page(list, query);
    }

    /** 规则模板（契约 ruleTemplates：RuleTemplate[]） */
    public List<IndRuleTemplate> ruleTemplates() {
        return alertRepository.findRuleTemplates();
    }

    /** 告警结果（契约 alertResults：Paged<AlertResult>）。先灯色从差到好，再用户 sort，最后分页 */
    public IndPage<IndAlertResult> alertResults(IndQuery query) {
        List<IndAlertResult> list = alertRepository.findResults(query).getList().stream()
            .sorted((a, b) -> Integer.compare(
                rank(b.getLevel()), rank(a.getLevel())))
            .toList();
        list = IndPageSupport.sortByField(list, query.getSort(), "desc".equals(query.getOrder()));
        return IndPageSupport.page(list, query);
    }

    /** 静默配置（契约 alertSilences） */
    public List<IndAlertSilence> alertSilences() {
        return alertRepository.findSilences();
    }

    /** 抑制配置（契约 alertInhibitions） */
    public List<IndAlertInhibition> alertInhibitions() {
        return alertRepository.findInhibitions();
    }

    /** 通知路由（契约 alertRoutes） */
    public List<IndAlertRoute> alertRoutes() {
        return alertRepository.findRoutes();
    }

    /** 质量问题（契约 qualityIssues：Paged<QualityIssue>）。过滤在仓储，排序＋分页在这里 */
    public IndPage<IndQualityIssue> qualityIssues(IndQuery query) {
        List<IndQualityIssue> list = qualityRepository.findIssues(query).getList();
        list = IndPageSupport.sortByField(list, query.getSort(), "desc".equals(query.getOrder()));
        return IndPageSupport.page(list, query);
    }

    /** 质量规则（契约 qualityRules） */
    public List<IndQualityRule> qualityRules() {
        return qualityRepository.findRules();
    }

    /**
     * 质量汇总（契约 qualitySummary）。
     * counts 按「四性×灯色」计数；closeRate = closed/total*100（1 位），无问题时取 100；
     * newToday 取 foundAt 等于当日的问题条数；matrix 返回全量质量矩阵行。
     */
    public IndQualitySummary qualitySummary() {
        IndQualitySummary cached = cacheSupport.get(IndCacheSupport.QUALITY_KEY, IndQualitySummary.class);
        if (cached != null) {
            return cached;
        }
        List<IndQualityRow> matrix = qualityRepository.findMatrix();
        List<IndQualityIssue> issues = qualityRepository.findAllIssues();

        Map<String, Map<String, Integer>> counts = new LinkedHashMap<>();
        for (String nature : QUALITY_NATURES) {
            Map<String, Integer> bucket = new LinkedHashMap<>();
            for (String lamp : QUALITY_LAMPS) {
                bucket.put(lamp, 0);
            }
            counts.put(nature, bucket);
        }
        for (IndQualityRow row : matrix) {
            if (row.getCells() == null) {
                continue;
            }
            row.getCells().forEach((nature, lamp) -> {
                Map<String, Integer> bucket = counts.computeIfAbsent(nature, k -> new LinkedHashMap<>());
                bucket.merge(lamp, 1, Integer::sum);
            });
        }

        int totalIssues = issues.size();
        int closed = (int) issues.stream()
            .filter(i -> CLOSED_STATUS.equals(i.getStatus()))
            .count();
        String today = today();
        int newToday = (int) issues.stream()
            .filter(i -> today.equals(i.getFoundAt()))
            .count();

        IndQualitySummary summary = new IndQualitySummary();
        summary.setCounts(counts);
        summary.setMatrix(matrix);
        summary.setTotalIssues(totalIssues);
        summary.setClosed(closed);
        summary.setCloseRate(totalIssues == 0 ? 100.0 : round1(closed * 100.0 / totalIssues));
        summary.setNewToday(newToday);
        cacheSupport.put(IndCacheSupport.QUALITY_KEY, summary);
        return summary;
    }

    private int rank(String level) {
        return LAMP_RANK.getOrDefault(level, 0);
    }

    /**
     * 元监控（契约 alertMeta）。口径与前端演示层 demoReaders.alertMeta 逐行对齐：
     * <ul>
     *   <li>评估单元 = 指标 × 月；告警等级 warn/watch 是人工确认的真异常（正样本），normal/good 是确认过的正常期；</li>
     *   <li>只在有标签的期上评估 —— 没有标签的期无法判定真假，不计入误报；</li>
     *   <li>全部监测期数 = 各指标「已出数月份数」之和；</li>
     *   <li>检出用季节基线异常检测（去年同期累计 × 同比因子）。</li>
     * </ul>
     */
    public IndAlertMeta alertMeta() {
        IndAlertMeta cached = cacheSupport.get(IndCacheSupport.ALERT_META_KEY, IndAlertMeta.class);
        if (cached != null) {
            return cached;
        }
        int detected = 0;
        int labeled = 0;
        int hit = 0;
        int total = 0;
        List<IndAlertResult> results = alertRepository.findAllResults();
        for (IndIndicator ind : indicatorRepository.findAll()) {
            IndMonthSeries series = seriesRepository.findLatest(ind.getId());
            if (series == null) {
                continue;
            }
            // 评估用累计序列（演示层 seriesData 的 cum），不是原始当月值；基线是去年同期累计 lastCum
            IndTrendSeries trend = IndCalculator.seriesData(ind, series);
            List<Double> cum = trend.getCum();
            if (cum == null || cum.isEmpty()) {
                continue;
            }
            total += (int) cum.stream().filter(java.util.Objects::nonNull).count();
            double growth = IndCalculator.growthOf(cum, trend.getLastCum());
            IndAnalytics.DetectOptions options = new IndAnalytics.DetectOptions();
            options.mode = "seasonal";
            options.growth = growth;
            options.lastYear = trend.getLastCum();
            Set<Integer> det = IndAnalytics.detectAnomalies(cum, monthLabels(cum.size()), options).stream()
                .map(IndAnomaly::getIndex)
                .collect(Collectors.toSet());
            // 同一指标同一月的多条告警按「或」合并为一个真/假标签
            Map<Integer, Boolean> truth = new HashMap<>();
            for (IndAlertResult r : results) {
                if (!ind.getId().equals(r.getIndicatorId())) {
                    continue;
                }
                int m = monthIndexOf(r.getCycle());
                if (m < 0) {
                    continue;
                }
                boolean bad = "warn".equals(r.getLevel()) || "watch".equals(r.getLevel());
                truth.merge(m, bad, (a, b) -> a || b);
            }
            for (Map.Entry<Integer, Boolean> entry : truth.entrySet()) {
                boolean bad = entry.getValue();
                if (bad) {
                    labeled += 1;
                }
                if (det.contains(entry.getKey())) {
                    detected += 1;
                    if (bad) {
                        hit += 1;
                    }
                }
            }
        }
        IndAlertMeta meta = IndAnalytics.detectMeta(detected, labeled, hit, Math.max(1, total));
        cacheSupport.put(IndCacheSupport.ALERT_META_KEY, meta);
        return meta;
    }

    /** 月份标签：1月…12月 */
    private List<String> monthLabels(int size) {
        List<String> labels = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            labels.add((i + 1) + "月");
        }
        return labels;
    }

    /** 从 cycle 串（如 '2026-03'）解析月份序号（0 起）；解析不出返回 -1 */
    private int monthIndexOf(String cycle) {
        if (cycle == null) {
            return -1;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
            .compile("(\\d{4})-(\\d{1,2})").matcher(cycle);
        if (!m.find()) {
            return -1;
        }
        int month = Integer.parseInt(m.group(2));
        return month < 1 || month > 12 ? -1 : month - 1;
    }

    /** 保留 1 位小数，与前端 round(x, 1) 一致 */
    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
