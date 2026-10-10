package org.flowengine.okr.domain.service;

import org.flowengine.okr.domain.enums.ConfidenceEnum;
import org.flowengine.okr.domain.enums.HealthCheckEnum;

import java.util.ArrayList;
import java.util.List;

/**
 * 20261010-chenweihua
 * 第 6 周健康检查器（纯静态，不依赖 Spring / 数据库）。
 *
 * <p><b>依赖</b>：ConfidenceEnum、HealthCheckEnum
 * <b>被依赖</b>：MidTermInterventionService（中期干预扫描）
 *
 * <p><b>核心口径：健康度是「进度 vs 时间」的偏差，不是进度绝对值。</b>
 * 第 6 周时进度 45% 看着不高，其实超前于时间进度（6/13≈46%）；
 * 第 13 周时进度 60% 看着过半，却已严重落后。按绝对值判会同时产生
 * 「误报风险」与「漏报风险」两种错误，而这两种错误会互相强化，
 * 让使用者彻底不信这个面板。
 *
 * <p><b>信心度为什么能单独把健康度拉到 ATTENTION</b>：方案 §4 M4 明确
 * 「信心度不惩罚」，正因为它不被考核，才成为最可信的风险信号。
 * 「数值在涨但负责人已经报 off_track」是最该提前干预的场景，
 * 若因进度数字好看而忽略它，这个信号就白采集了。
 *
 * <p><b>本类不给 ATTENTION 升级到 CRITICAL</b>：只有<br>
 * 「进度落后达到 CRITICAL_GAP（15）个百分点」或「明显落后 + 信心度偏低」才算危险。
 * 把关注级别的也判危险，强制决策会泛滥成形式主义。
 */
public final class HealthChecker {

    /**
     * 落后多少个百分点算「明显落后」。
     * 20261010-chenweihua：15 个点取的是「约两周的进度」——一个季度 13 周，
     * 每周时间进度约 7.7%，落后两周是肉眼可见且已需动作的量级；
     * 定得比这更小会把正常波动判成危险，定得更大则第 6 周往往已经来不及补。
     */
    private static final int CRITICAL_GAP = 15;

    /**
     * 落后多少个百分点以内视为「正常波动」。
     * 20261010-chenweihua：没有这条容差，周期第 1 周必然误报——
     * 第 1/13 周期望进度 8%，此时进度 0 完全正常（周期刚启动，谁都不可能第一天就有产出），
     * 但 gap=8 会被判成「落后」从而报关注。同理第 2 周（期望 15%）进度 10% 也不该报警。
     * 取 10 个点（约一周半的时间进度）作为容差，只把「真的掉队」浮出来。
     */
    private static final int TOLERANCE_GAP = 10;

    private HealthChecker() {
    }

    /**
     * 判定健康度。
     *
     * @param progress    KR 进度百分比（0-100）
     * @param confidence  信心度
     * @param cycleWeek   当前第几周（从 1 开始）
     * @param totalWeeks  周期总周数
     * @return 健康度；进度缺失或总周数非正时返回 {@code null}（数据不足，不给结论）
     */
    public static HealthCheckEnum check(Integer progress, ConfidenceEnum confidence,
                                        int cycleWeek, int totalWeeks) {
        if (progress == null || totalWeeks <= 0) {
            return null;
        }
        int progressPct = clampPercent(progress);
        int expectedPct = expectedPercent(cycleWeek, totalWeeks);
        int gap = expectedPct - progressPct;
        ConfidenceEnum conf = confidence == null ? ConfidenceEnum.ON_TRACK : confidence;

        // 一、明显落后 → 危险（不论信心度如何，事实已经摆在那里）
        if (gap >= CRITICAL_GAP) {
            return HealthCheckEnum.CRITICAL;
        }
        // 二、有落后且信心度也偏低 → 危险：落后本身可控，落后叠加自我判断不良则需强制干预
        if (gap > TOLERANCE_GAP && conf == ConfidenceEnum.OFF_TRACK) {
            return HealthCheckEnum.CRITICAL;
        }
        // 三、超出容差的落后，或进度尚可但信心度有风险 → 关注
        if (gap > TOLERANCE_GAP || conf != ConfidenceEnum.ON_TRACK) {
            return HealthCheckEnum.ATTENTION;
        }
        return HealthCheckEnum.HEALTHY;
    }

    /**
     * 给出可读的风险原因（供风险看板直接展示）。
     *
     * <p>20261010-chenweihua：只回枚举不够——看板要回答「为什么红」，
     * 否则使用者只能点进去逐个看，面板就退化成一份列表。
     * 原因里同时含「实到什么程度」与「差多少」，避免「落后」三字无信息量。
     *
     * @return 原因列表；健康或数据不足时返回空列表
     */
    public static List<String> reasons(Integer progress, ConfidenceEnum confidence,
                                       int cycleWeek, int totalWeeks) {
        List<String> reasons = new ArrayList<>();
        HealthCheckEnum level = check(progress, confidence, cycleWeek, totalWeeks);
        if (level == null || level == HealthCheckEnum.HEALTHY) {
            return reasons;
        }
        int progressPct = clampPercent(progress);
        int expectedPct = expectedPercent(cycleWeek, totalWeeks);
        int gap = expectedPct - progressPct;

        if (gap > TOLERANCE_GAP) {
            reasons.add("进度落后：第 " + cycleWeek + "/" + totalWeeks + " 周应达约 "
                    + expectedPct + "%，实际 " + progressPct + "%，落后 " + gap + " 个百分点");
        }
        ConfidenceEnum conf = confidence == null ? ConfidenceEnum.ON_TRACK : confidence;
        if (conf == ConfidenceEnum.AT_RISK) {
            reasons.add("负责人信心度：有风险（进度尚可，但预计难以按期达成）");
        } else if (conf == ConfidenceEnum.OFF_TRACK) {
            reasons.add("负责人信心度：已偏航（进度数字与自我判断不一致，需重点核实）");
        }
        return reasons;
    }

    /**
     * 时间进度（百分比）。
     * 20261010-chenweihua：周次超出总周数时按 100% 封顶——
     * 逾期周次若继续线性外推会算出 >100% 的期望值，把一个已完成的 KR 判成危险。
     */
    public static int expectedPercent(int cycleWeek, int totalWeeks) {
        if (totalWeeks <= 0) {
            return 0;
        }
        int week = Math.max(1, Math.min(cycleWeek, totalWeeks));
        return (int) Math.round(week * 100.0 / totalWeeks);
    }

    /** 进度夹到 [0,100]：脏数据不该产生 >100 的时间余量或负进度 */
    private static int clampPercent(Integer progress) {
        if (progress == null) {
            return 0;
        }
        return Math.max(0, Math.min(100, progress));
    }
}
