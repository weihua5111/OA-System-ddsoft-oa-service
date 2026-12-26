package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.stat.HeatmapCell;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 内控看板指标计算规则（纯计算，无数据库/框架依赖，可单测）。
 *
 * <p>口径约定：
 * <ul>
 *   <li>比率统一保留 1 位小数；分母为 0 时 KPI 比率（通过率/整改率/完成率/认证率）返回 0.0，
 *       覆盖率在「纳入范围风险为 0」时返回 100.0（空范围视为全覆盖，与 RcmRule 一致）。</li>
 *   <li>已失效（INVALID）控制不计入控制类分母与分子；已取消（CANCELLED）风险不计入风险类统计。</li>
 * </ul>
 */
public final class DashboardMetricRule {

    /** 5×5 矩阵维度取值 1~5 */
    public static final int MATRIX_MIN = 1;

    public static final int MATRIX_MAX = 5;

    private DashboardMetricRule() {
    }

    /**
     * KPI 比率：part/total，百分比保留 1 位小数；分母为 0（或负）返回 0.0，不抛除零异常。
     */
    public static double percent(long part, long total) {
        if (total <= 0) {
            return 0.0;
        }
        return Math.round(part * 1000.0 / total) / 10.0;
    }

    /**
     * 覆盖率：covered/total；纳入范围总数为 0 时返回 100.0（空范围全覆盖）。
     */
    public static double coveragePercent(long covered, long total) {
        if (total <= 0) {
            return 100.0;
        }
        return Math.round(covered * 1000.0 / total) / 10.0;
    }

    /** 无覆盖数 = 总数 - 已覆盖数，下限为 0（防御脏数据）。 */
    public static long uncovered(long total, long covered) {
        return Math.max(0L, total - covered);
    }

    /**
     * 控制是否有效在册：INVALID（失效）不计入控制类统计；状态为空视同在册（与 SQL `status <> 'INVALID'` 口径一致）。
     */
    public static boolean isActiveControl(String status) {
        return status == null || !"INVALID".equals(status);
    }

    /**
     * 风险是否有效在册：CANCELLED（已取消）不计入风险类统计；状态为空视同在册。
     */
    public static boolean isActiveRisk(String status) {
        return status == null || !"CANCELLED".equals(status);
    }

    /**
     * 补齐 5×5 热力图缺格：返回 25 个单元格（likelihood 1~5 × impact 1~5），
     * 数据库聚合未命中的格子计数补 0；非法（NULL/越界）取值不落到矩阵格内。
     *
     * @param aggregated 数据库 GROUP BY 聚合结果
     * @return 固定 25 格、按 likelihood、impact 升序的完整列表
     */
    public static List<HeatmapCell> fillHeatmap(List<HeatmapCell> aggregated) {
        Map<String, Long> index = new HashMap<>();
        if (aggregated != null) {
            for (HeatmapCell cell : aggregated) {
                if (cell == null || cell.getLikelihood() == null || cell.getImpact() == null) {
                    continue;
                }
                if (cell.getLikelihood() < MATRIX_MIN || cell.getLikelihood() > MATRIX_MAX
                        || cell.getImpact() < MATRIX_MIN || cell.getImpact() > MATRIX_MAX) {
                    continue;
                }
                index.put(cell.getLikelihood() + "|" + cell.getImpact(), cell.count());
            }
        }
        List<HeatmapCell> cells = new ArrayList<>();
        for (int likelihood = MATRIX_MIN; likelihood <= MATRIX_MAX; likelihood++) {
            for (int impact = MATRIX_MIN; impact <= MATRIX_MAX; impact++) {
                HeatmapCell cell = new HeatmapCell();
                cell.setLikelihood(likelihood);
                cell.setImpact(impact);
                cell.setCnt(index.getOrDefault(likelihood + "|" + impact, 0L));
                cells.add(cell);
            }
        }
        return cells;
    }
}
