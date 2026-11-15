package org.flowengine.partner.application.support;

import org.flowengine.partner.application.dto.PartnerSampleMetricsDTO;
import org.flowengine.partner.application.dto.PartnerSampleRankDTO;
import org.flowengine.partner.application.dto.PartnerSampleStatsDTO;
import org.flowengine.partner.domain.entity.FePartnerSampleCheck;
import org.flowengine.partner.domain.enums.PartnerSampleStatusEnum;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 样品验证域派生口径（契约 02 卷 §2.5，真源 demo/sample.ts 的 isPendingOverdue /
 * latestSampleOf / partnerSampleStats / sampleMetrics / samplePartnerRank）。
 *
 * <p>合格率、超期判定、排名等口径<b>只允许出现在这里，页面与服务不得自算</b>。
 * 合格率=合格/(合格+不合格)，只统计已出结论的记录，0–1 保留 4 位（HALF_UP），
 * 无结论为 null（前端适配层负责 null 展示）；avgScore 为有评分记录均值保留 2 位。
 * 日期差用 LocalDate（yyyy-MM-dd 无时分，与 demo 的 Math.round(ms/86400000) 等价）；
 * today 由调用方注入便于单测。</p>
 *
 * @author flowengine
 */
public final class SampleCalc {

    /** 待验收超期阈值（天）：送检后超过该天数仍未启动验收计入超期（demo SAMPLE_PENDING_DAYS） */
    public static final int SAMPLE_PENDING_DAYS = 5;

    private SampleCalc() {
    }

    // ==================== 单条口径 ====================

    /** 待验收是否超期：仅 submitted 且送检至今超过阈值天数（demo isPendingOverdue） */
    public static boolean isPendingOverdue(FePartnerSampleCheck s, LocalDate today) {
        if (!PartnerSampleStatusEnum.SUBMITTED.getCode().equals(s.getStatus())) {
            return false;
        }
        return daysBetween(s.getSubmittedAt(), today.toString()) > SAMPLE_PENDING_DAYS;
    }

    /** 合格率=合格/(合格+不合格)，0–1 保留 4 位；无已出结论记录返回 null（demo 口径） */
    public static BigDecimal passRate(int passed, int failed) {
        int concluded = passed + failed;
        return concluded == 0 ? null : round4((double) passed / concluded);
    }

    /** 有评分记录的平均分（0–100）保留 2 位；无评分返回 null（demo partnerSampleStats.avgScore） */
    public static BigDecimal avgScore(List<FePartnerSampleCheck> list) {
        double sum = 0;
        int count = 0;
        for (FePartnerSampleCheck s : list) {
            if (s.getScore() != null) {
                sum += s.getScore().doubleValue();
                count++;
            }
        }
        return count == 0 ? null : round2(sum / count);
    }

    /**
     * 最新一轮送检（demo latestSampleOf）：轮次最大，其次送检日期最新；
     * 同轮同日按状态序（submitted/testing/failed/passed/cancelled，小者在前，与 demo
     * 稳定排序保留 compareSamples 顺序一致），再按 id 小者保证确定性。空列表返回 null。
     *
     * <p>实现用 {@code Stream.max}，比较器方向按「max 取最大」校准：
     * 日期用自然序（最大即最新，null 视为最旧不压过真实日期）；
     * 状态序取负、id 取反序使小者胜（null id 视为最末）。</p>
     */
    public static FePartnerSampleCheck latest(List<FePartnerSampleCheck> list) {
        return list.stream()
            .max(Comparator
                .comparingInt((FePartnerSampleCheck s) -> s.getRound() == null ? 0 : s.getRound())
                .thenComparing(FePartnerSampleCheck::getSubmittedAt,
                    Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparingInt(s -> -statusOrder(s.getStatus()))
                .thenComparing(FePartnerSampleCheck::getId,
                    Comparator.nullsFirst(Comparator.reverseOrder())))
            .orElse(null);
    }

    // ==================== 统计 ====================

    /** 伙伴样品统计（demo partnerSampleStats）：total/concluded/passed/failed/passRate/avgScore/latest */
    public static PartnerSampleStatsDTO stats(List<FePartnerSampleCheck> list) {
        int passed = 0;
        int failed = 0;
        for (FePartnerSampleCheck s : list) {
            if (PartnerSampleStatusEnum.PASSED.getCode().equals(s.getStatus())) {
                passed++;
            } else if (PartnerSampleStatusEnum.FAILED.getCode().equals(s.getStatus())) {
                failed++;
            }
        }
        PartnerSampleStatsDTO dto = new PartnerSampleStatsDTO();
        dto.setTotal(list.size());
        dto.setConcluded(passed + failed);
        dto.setPassed(passed);
        dto.setFailed(failed);
        dto.setPassRate(passRate(passed, failed));
        dto.setAvgScore(avgScore(list));
        dto.setLatest(latest(list));
        return dto;
    }

    /** 样品域指标卡（demo sampleMetrics）：各状态计数 + 合格率 + 待验收超期数 */
    public static PartnerSampleMetricsDTO metrics(List<FePartnerSampleCheck> list, LocalDate today) {
        int pending = 0;
        int testing = 0;
        int passed = 0;
        int failed = 0;
        int cancelled = 0;
        int pendingOverdue = 0;
        for (FePartnerSampleCheck s : list) {
            String status = s.getStatus();
            if (PartnerSampleStatusEnum.SUBMITTED.getCode().equals(status)) {
                pending++;
            } else if (PartnerSampleStatusEnum.TESTING.getCode().equals(status)) {
                testing++;
            } else if (PartnerSampleStatusEnum.PASSED.getCode().equals(status)) {
                passed++;
            } else if (PartnerSampleStatusEnum.FAILED.getCode().equals(status)) {
                failed++;
            } else if (PartnerSampleStatusEnum.CANCELLED.getCode().equals(status)) {
                cancelled++;
            }
            if (isPendingOverdue(s, today)) {
                pendingOverdue++;
            }
        }
        PartnerSampleMetricsDTO dto = new PartnerSampleMetricsDTO();
        dto.setTotal(list.size());
        dto.setPending(pending);
        dto.setTesting(testing);
        dto.setPassed(passed);
        dto.setFailed(failed);
        dto.setCancelled(cancelled);
        dto.setPassRate(passRate(passed, failed));
        dto.setPendingOverdue(pendingOverdue);
        return dto;
    }

    /**
     * 有样品记录的伙伴排名（demo samplePartnerRank）：按合格率升序（差的在前，
     * 无结论按 1 处理），其次样品总数降序；同键保持首次出现顺序（稳定排序）。
     */
    public static List<PartnerSampleRankDTO> rank(List<FePartnerSampleCheck> list) {
        Map<Long, List<FePartnerSampleCheck>> byPartner = new LinkedHashMap<>();
        for (FePartnerSampleCheck s : list) {
            byPartner.computeIfAbsent(s.getPartnerId(), k -> new ArrayList<>()).add(s);
        }
        List<PartnerSampleRankDTO> rows = new ArrayList<>();
        for (Map.Entry<Long, List<FePartnerSampleCheck>> entry : byPartner.entrySet()) {
            PartnerSampleRankDTO row = new PartnerSampleRankDTO();
            row.setPartnerId(entry.getKey() == null ? null : String.valueOf(entry.getKey()));
            row.setStats(stats(entry.getValue()));
            rows.add(row);
        }
        rows.sort(Comparator
            .comparing((PartnerSampleRankDTO r) -> r.getStats().getPassRate() == null
                ? BigDecimal.ONE : r.getStats().getPassRate())
            .thenComparing(Comparator.comparingInt((PartnerSampleRankDTO r) -> r.getStats().getTotal())
                .reversed()));
        return rows;
    }

    // ==================== 内部工具 ====================

    /** 比率保留四位（与 SettlementCalc 同口径） */
    public static BigDecimal round4(double value) {
        return BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_UP);
    }

    /** 评分均值保留两位 */
    public static BigDecimal round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    /** 状态序（demo statusOrder）：submitted0/testing1/failed2/passed3/cancelled4，未知按末尾 */
    private static int statusOrder(String status) {
        if (PartnerSampleStatusEnum.SUBMITTED.getCode().equals(status)) {
            return 0;
        }
        if (PartnerSampleStatusEnum.TESTING.getCode().equals(status)) {
            return 1;
        }
        if (PartnerSampleStatusEnum.FAILED.getCode().equals(status)) {
            return 2;
        }
        if (PartnerSampleStatusEnum.PASSED.getCode().equals(status)) {
            return 3;
        }
        if (PartnerSampleStatusEnum.CANCELLED.getCode().equals(status)) {
            return 4;
        }
        return 5;
    }

    private static int daysBetween(String from, String to) {
        LocalDate start = parseDate(from);
        LocalDate end = parseDate(to);
        if (start == null || end == null) {
            return 0;
        }
        return (int) ChronoUnit.DAYS.between(start, end);
    }

    private static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception e) {
            return null;
        }
    }
}