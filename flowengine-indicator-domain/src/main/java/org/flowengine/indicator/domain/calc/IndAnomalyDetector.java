package org.flowengine.indicator.domain.calc;

import org.flowengine.indicator.domain.model.IndAnomalyAlertRef;
import org.flowengine.indicator.domain.model.IndAnomalyDetectResult;
import org.flowengine.indicator.domain.model.IndAnomalyFinding;
import org.flowengine.indicator.domain.model.IndAnomalySourceRow;
import org.flowengine.indicator.domain.model.IndIndicator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 确定性指标异常检测与归因（对应 POST /api/analysis/anomaly）。
 *
 * <p>为什么是纯静态算法：只用 ind_series_value 的真实三值（本年/去年/计划）与阈值做可解释判定，
 * 不引入 ML、不读外部状态，输入相同必得相同输出（单测可直接对拍边界）。</p>
 *
 * <p>判定规则（偏差率均为百分比，绝对值 ≥ threshold 命中）：
 * <ol>
 *   <li>同比超阈值：(ty - ly) / |ly| × 100</li>
 *   <li>环比超阈值：(ty - 上月 ty) / |上月 ty| × 100</li>
 *   <li>计划偏差超阈值：(ty - plan) / |plan| × 100</li>
 *   <li>连续趋势异常：连续 ≥ 3 个月同向偏离计划（无计划时退回同比）超阈值</li>
 * </ol>
 * ind_alert_result 只作为归因旁证附在结论上，不参与判定（避免告警漏报掩盖真实偏离）。</p>
 */
public final class IndAnomalyDetector {

    /** 连续同向偏离多少期判为集体异常 */
    public static final int COLLECTIVE = 3;

    private IndAnomalyDetector() {
    }

    /**
     * 执行检测。
     *
     * @param rows        同一 statYear 的 ind_series_value 来源行
     * @param indicators  在用指标字典（按 id 索引，用于过滤已删除指标并补名称/单位）
     * @param alerts      同一年度的 ind_alert_result 行（归因旁证）
     * @param statYear    统计年度
     * @param monthNo     月份过滤；null 表示全部月份
     * @param threshold   偏差率阈值（%），必须大于 0
     */
    public static IndAnomalyDetectResult detect(List<IndAnomalySourceRow> rows,
                                                Map<String, IndIndicator> indicators,
                                                List<IndAnomalyAlertRef> alerts,
                                                int statYear,
                                                Integer monthNo,
                                                double threshold) {
        if (threshold <= 0 || Double.isNaN(threshold) || Double.isInfinite(threshold)) {
            throw new IllegalArgumentException("threshold 必须为正数");
        }
        if (monthNo != null && (monthNo < 1 || monthNo > 12)) {
            throw new IllegalArgumentException("monthNo 必须在 1~12 之间");
        }
        IndAnomalyDetectResult result = new IndAnomalyDetectResult();
        result.setStatYear(statYear);
        result.setMonthNo(monthNo);
        result.setThreshold(IndAnalytics.round2(threshold));
        if (rows == null || rows.isEmpty() || indicators == null || indicators.isEmpty()) {
            return result;
        }

        Map<String, List<IndAnomalySourceRow>> grouped = new LinkedHashMap<>();
        int totalRows = 0;
        for (IndAnomalySourceRow row : rows) {
            if (row == null || row.getTyValue() == null || row.getStatYear() != statYear) {
                continue;
            }
            if (!indicators.containsKey(row.getIndicatorId())) {
                continue;
            }
            totalRows += 1;
            String key = row.getIndicatorId() + "|" + row.getOrgId();
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(row);
        }
        result.setTotalRows(totalRows);

        List<IndAnomalyFinding> findings = new ArrayList<>();
        for (Map.Entry<String, List<IndAnomalySourceRow>> entry : grouped.entrySet()) {
            List<IndAnomalySourceRow> series = new ArrayList<>(entry.getValue());
            series.sort(Comparator.comparingInt(IndAnomalySourceRow::getMonthNo));
            for (int i = 0; i < series.size(); i += 1) {
                IndAnomalySourceRow row = series.get(i);
                if (monthNo != null && row.getMonthNo() != monthNo) {
                    continue;
                }
                IndAnomalySourceRow prev = i > 0 && series.get(i - 1).getMonthNo() == row.getMonthNo() - 1
                    ? series.get(i - 1) : null;
                IndAnomalySourceRow next = i + 1 < series.size() && series.get(i + 1).getMonthNo() == row.getMonthNo() + 1
                    ? series.get(i + 1) : null;
                IndIndicator ind = indicators.get(row.getIndicatorId());
                IndAnomalyFinding finding = evaluate(row, prev, next, series, i, ind, alerts, statYear, threshold);
                if (finding != null) {
                    findings.add(finding);
                }
            }
        }
        findings.sort(Comparator.comparing(IndAnomalyFinding::getIndicatorId)
            .thenComparing(IndAnomalyFinding::getOrgId)
            .thenComparingInt(IndAnomalyFinding::getMonthNo)
            .thenComparing(Comparator.comparingDouble(IndAnomalyFinding::getScore).reversed()));
        result.setItems(findings);
        result.setAnomalyCount(findings.size());
        return result;
    }

    /** 单来源行判定；未命中任何规则返回 null */
    private static IndAnomalyFinding evaluate(IndAnomalySourceRow row,
                                              IndAnomalySourceRow prev,
                                              IndAnomalySourceRow next,
                                              List<IndAnomalySourceRow> series,
                                              int index,
                                              IndIndicator ind,
                                              List<IndAnomalyAlertRef> alerts,
                                              int statYear,
                                              double threshold) {
        double value = row.getTyValue();
        Double ly = row.getLyValue();
        Double plan = row.getPlanValue();
        Double prevVal = prev != null ? prev.getTyValue() : null;
        Double yoyDev = devOf(value, ly);
        Double momDev = devOf(value, prevVal);
        Double planDev = devOf(value, plan);

        List<String> rules = new ArrayList<>();
        if (yoyDev != null && Math.abs(yoyDev) >= threshold) {
            rules.add("同比超阈值");
        }
        if (momDev != null && Math.abs(momDev) >= threshold) {
            rules.add("环比超阈值");
        }
        if (planDev != null && Math.abs(planDev) >= threshold) {
            rules.add("计划偏差超阈值");
        }
        int streak = consecutiveStreak(series, index, threshold);
        if (streak >= COLLECTIVE) {
            rules.add("连续趋势异常");
        }
        if (rules.isEmpty()) {
            return null;
        }

        double score = 0;
        double dominant = 0;
        for (Double dev : new Double[]{yoyDev, momDev, planDev}) {
            if (dev != null && Math.abs(dev) > score) {
                score = Math.abs(dev);
                dominant = dev;
            }
        }

        IndAnomalyFinding finding = new IndAnomalyFinding();
        finding.setId(row.getIndicatorId() + "-" + row.getOrgId() + "-" + statYear + "-" + row.getMonthNo());
        finding.setIndicatorId(row.getIndicatorId());
        finding.setIndicatorName(ind.getName());
        finding.setUnit(ind.getUnit());
        finding.setOrgId(row.getOrgId());
        finding.setStatYear(statYear);
        finding.setMonthNo(row.getMonthNo());
        finding.setCycle(String.format("%04d-%02d", statYear, row.getMonthNo()));
        finding.setValue(IndAnalytics.round2(value));
        finding.setLastYearValue(ly);
        finding.setPrevValue(prevVal);
        finding.setPlanValue(plan);
        finding.setYoyDev(yoyDev);
        finding.setMomDev(momDev);
        finding.setPlanDev(planDev);
        finding.setScore(IndAnalytics.round2(score));
        finding.setDir(dominant >= 0 ? 1 : -1);
        finding.setKind(kindOf(streak, series, index, threshold));
        finding.setRule(String.join(";", rules));
        finding.setStreak(streak);
        finding.setSource(row);
        finding.setPrevSource(prev);
        finding.setAlerts(alertsOf(alerts, row.getIndicatorId(), finding.getCycle()));
        finding.setReason(buildReason(finding, rules, prev));
        return finding;
    }

    /** 偏差率（%）：分母为 0 或缺失时返回 null，杜绝 Infinity/NaN */
    private static Double devOf(Double value, Double base) {
        if (value == null || base == null || base == 0) {
            return null;
        }
        return IndAnalytics.round2((value - base) / Math.abs(base) * 100);
    }

    /** 从当前月向前数连续同向偏离（按计划偏差优先、无计划用同比）的月数 */
    private static int consecutiveStreak(List<IndAnomalySourceRow> series, int index, double threshold) {
        Double baseDev = referenceDev(series.get(index));
        if (baseDev == null || Math.abs(baseDev) < threshold) {
            return 0;
        }
        int dir = baseDev >= 0 ? 1 : -1;
        int streak = 0;
        for (int i = index; i >= 0; i -= 1) {
            if (i < index && series.get(i).getMonthNo() != series.get(i + 1).getMonthNo() - 1) {
                break;
            }
            Double dev = referenceDev(series.get(i));
            if (dev == null || Math.abs(dev) < threshold || (dev >= 0 ? 1 : -1) != dir) {
                break;
            }
            streak += 1;
        }
        return streak;
    }

    private static Double referenceDev(IndAnomalySourceRow row) {
        Double planDev = devOf(row.getTyValue(), row.getPlanValue());
        return planDev != null ? planDev : devOf(row.getTyValue(), row.getLyValue());
    }

    private static String kindOf(int streak, List<IndAnomalySourceRow> series, int index, double threshold) {
        if (streak >= COLLECTIVE) {
            return "集体异常";
        }
        Double nextDev = index + 1 < series.size() ? referenceDev(series.get(index + 1)) : null;
        if (nextDev == null || Math.abs(nextDev) < threshold) {
            return "点异常";
        }
        return "上下文异常";
    }

    /** 取指标+月份的告警结果，warn/watch 优先，最多 3 条 */
    private static List<IndAnomalyAlertRef> alertsOf(List<IndAnomalyAlertRef> alerts, String indicatorId, String cycle) {
        if (alerts == null || alerts.isEmpty()) {
            return List.of();
        }
        List<IndAnomalyAlertRef> matched = new ArrayList<>();
        for (IndAnomalyAlertRef alert : alerts) {
            if (alert != null && indicatorId.equals(alert.getIndicatorId()) && cycle.equals(alert.getCycle())) {
                matched.add(alert);
            }
        }
        matched.sort(Comparator.comparingInt((IndAnomalyAlertRef a) -> severityRank(a.getLevel()))
            .thenComparing(IndAnomalyAlertRef::getId));
        return matched.size() > 3 ? new ArrayList<>(matched.subList(0, 3)) : matched;
    }

    private static int severityRank(String level) {
        if ("warn".equals(level)) return 0;
        if ("watch".equals(level)) return 1;
        if ("normal".equals(level)) return 2;
        return 3;
    }

    /** 逐条列出触发依据与来源行，不做黑盒推断 */
    private static String buildReason(IndAnomalyFinding f,
                                      List<String> rules,
                                      IndAnomalySourceRow prev) {
        StringBuilder sb = new StringBuilder();
        sb.append(f.getCycle()).append(" ").append(f.getIndicatorName()).append("（").append(f.getOrgId()).append("）")
            .append("当期 ").append(fmt(f.getValue())).append(" ").append(f.getUnit());
        if (f.getYoyDev() != null) {
            sb.append("，同比 ").append(signed(f.getYoyDev())).append("%（去年同期 ").append(fmt(f.getLastYearValue())).append("）");
        }
        if (f.getMomDev() != null) {
            sb.append("，环比 ").append(signed(f.getMomDev())).append("%（上月 ").append(fmt(f.getPrevValue())).append("）");
        }
        if (f.getPlanDev() != null) {
            sb.append("，对计划 ").append(signed(f.getPlanDev())).append("%（计划 ").append(fmt(f.getPlanValue())).append("）");
        }
        sb.append("；命中规则：").append(String.join("、", rules));
        if (f.getStreak() >= COLLECTIVE) {
            sb.append("（连续 ").append(f.getStreak()).append(" 个月同向偏离）");
        }
        if (prev != null) {
            sb.append("；环比来源行 id=").append(prev.getId());
        }
        if (!f.getAlerts().isEmpty()) {
            IndAnomalyAlertRef top = f.getAlerts().get(0);
            sb.append("；告警结果 ").append(top.getId()).append(" 标记 ").append(top.getLevel());
            if (top.getDev() != null) {
                sb.append("（偏差 ").append(signed(top.getDev())).append("%）");
            }
        }
        sb.append("；来源行 ind_series_value.id=").append(f.getSource().getId());
        return sb.toString();
    }

    private static String fmt(Double v) {
        return v == null ? "-" : String.valueOf(IndAnalytics.round2(v));
    }

    private static String signed(Double v) {
        return v == null ? "-" : (v >= 0 ? "+" : "") + IndAnalytics.round2(v);
    }
}
