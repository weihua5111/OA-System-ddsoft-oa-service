package org.flowengine.partner.application.support;

import org.flowengine.partner.application.dto.PartnerSampleMetricsDTO;
import org.flowengine.partner.application.dto.PartnerSampleRankDTO;
import org.flowengine.partner.application.dto.PartnerSampleStatsDTO;
import org.flowengine.partner.domain.entity.FePartnerSampleCheck;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 样品验证派生口径测试（契约 02 卷 §2.5，真源 demo/sample.ts 的
 * isPendingOverdue / latestSampleOf / partnerSampleStats / sampleMetrics / samplePartnerRank）。
 * 钉住：超期阈值「>5 天」、合格率只算已出结论、latest 四级 tie-break、排名升序+总数降序。
 */
@Tag("dev")
@Tag("local")
class SampleCalcTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 16);
    private static final Long P1 = 9001L;
    private static final Long P2 = 9002L;
    private static final Long P3 = 9003L;
    private static final Long P4 = 9004L;
    private static final Long P5 = 9005L;

    // ==================== 超期判定 ====================

    @Test
    void 待验收超期_仅submitted且严格大于5天() {
        assertTrue(SampleCalc.isPendingOverdue(s(1L, P1, "submitted", 1, daysAgo(6)), TODAY));
        assertFalse(SampleCalc.isPendingOverdue(s(2L, P1, "submitted", 1, daysAgo(5)), TODAY), "恰好 5 天不算超期（demo >5）");
        assertFalse(SampleCalc.isPendingOverdue(s(3L, P1, "submitted", 1, daysAgo(0)), TODAY));
        assertFalse(SampleCalc.isPendingOverdue(s(4L, P1, "testing", 1, daysAgo(30)), TODAY), "非 submitted 一律不超期");
        assertFalse(SampleCalc.isPendingOverdue(s(5L, P1, "passed", 1, daysAgo(30)), TODAY));
        assertFalse(SampleCalc.isPendingOverdue(s(6L, P1, "submitted", 1, null), TODAY), "送检日期缺失按不超期");
    }

    // ==================== 合格率 / 平均分 ====================

    @Test
    void 合格率_无结论为null_四位小数() {
        assertNull(SampleCalc.passRate(0, 0));
        assertEquals(new BigDecimal("0.5000"), SampleCalc.passRate(1, 1));
        assertEquals(new BigDecimal("0.6667"), SampleCalc.passRate(2, 1));
        assertEquals(new BigDecimal("1.0000"), SampleCalc.passRate(1, 0));
        assertEquals(new BigDecimal("0.0000"), SampleCalc.passRate(0, 1));
    }

    @Test
    void 平均分_只统计有评分记录_两位小数() {
        assertNull(SampleCalc.avgScore(Collections.emptyList()));
        assertNull(SampleCalc.avgScore(Arrays.asList(s(1L, P1, "passed", 1, daysAgo(1)), s(2L, P1, "failed", 1, daysAgo(2)))));
        FePartnerSampleCheck a = s(1L, P1, "passed", 1, daysAgo(3));
        a.setScore(new BigDecimal("80"));
        FePartnerSampleCheck b = s(2L, P1, "passed", 1, daysAgo(2));
        b.setScore(new BigDecimal("85"));
        FePartnerSampleCheck c = s(3L, P1, "failed", 1, daysAgo(1));
        c.setScore(new BigDecimal("86"));
        assertEquals(new BigDecimal("83.67"), SampleCalc.avgScore(Arrays.asList(a, b, c)));
        FePartnerSampleCheck noScore = s(4L, P1, "submitted", 1, daysAgo(0));
        assertEquals(new BigDecimal("90.00"), SampleCalc.avgScore(Arrays.asList(scored(5L, "90"), noScore)),
                "无评分记录不参与均值");
    }

    // ==================== 最新一轮 ====================

    @Test
    void 最新一轮_空列表返回null() {
        assertNull(SampleCalc.latest(Collections.emptyList()));
    }

    @Test
    void 最新一轮_轮次优先于日期() {
        FePartnerSampleCheck older = s(1L, P1, "failed", 1, daysAgo(1));
        FePartnerSampleCheck newerRound = s(2L, P1, "submitted", 2, daysAgo(10));
        assertSame(newerRound, SampleCalc.latest(Arrays.asList(older, newerRound)));
    }

    @Test
    void 最新一轮_同轮取送检日期最新() {
        FePartnerSampleCheck early = s(1L, P1, "failed", 1, daysAgo(5));
        FePartnerSampleCheck late = s(2L, P1, "submitted", 1, daysAgo(1));
        assertSame(late, SampleCalc.latest(Arrays.asList(early, late)));
    }

    @Test
    void 最新一轮_同轮同日按状态序小者胜() {
        FePartnerSampleCheck passed = s(1L, P1, "passed", 1, daysAgo(1));
        FePartnerSampleCheck submitted = s(2L, P1, "submitted", 1, daysAgo(1));
        assertSame(submitted, SampleCalc.latest(Arrays.asList(passed, submitted)), "submitted 状态序 0 优先");
        FePartnerSampleCheck cancelled = s(3L, P1, "cancelled", 1, daysAgo(1));
        FePartnerSampleCheck failed = s(4L, P1, "failed", 1, daysAgo(1));
        assertSame(failed, SampleCalc.latest(Arrays.asList(cancelled, failed)), "failed(2) 优先于 cancelled(4)");
    }

    @Test
    void 最新一轮_null日期不压过真实日期() {
        FePartnerSampleCheck noDate = s(1L, P1, "submitted", 1, null);
        FePartnerSampleCheck dated = s(2L, P1, "failed", 1, daysAgo(3));
        assertSame(dated, SampleCalc.latest(Arrays.asList(noDate, dated)), "缺送检日期视为最旧");
    }

    @Test
    void 最新一轮_全同键按id小者保证确定性() {
        FePartnerSampleCheck big = s(9L, P1, "submitted", 1, daysAgo(1));
        FePartnerSampleCheck small = s(5L, P1, "submitted", 1, daysAgo(1));
        assertSame(small, SampleCalc.latest(Arrays.asList(big, small)));
    }

    // ==================== 伙伴统计 ====================

    @Test
    void 伙伴统计_计数与派生口径() {
        FePartnerSampleCheck passed = scored(1L, "80");
        passed.setPartnerId(P1);
        passed.setStatus("passed");
        passed.setRound(1);
        passed.setSubmittedAt(daysAgo(4));
        FePartnerSampleCheck failed = s(2L, P1, "failed", 2, daysAgo(2));
        FePartnerSampleCheck pending = s(3L, P1, "submitted", 1, daysAgo(1));
        FePartnerSampleCheck cancelled = s(4L, P1, "cancelled", 1, daysAgo(3));
        PartnerSampleStatsDTO dto = SampleCalc.stats(Arrays.asList(passed, failed, pending, cancelled));
        assertEquals(4, dto.getTotal());
        assertEquals(2, dto.getConcluded());
        assertEquals(1, dto.getPassed());
        assertEquals(1, dto.getFailed());
        assertEquals(new BigDecimal("0.5000"), dto.getPassRate());
        assertEquals(new BigDecimal("80.00"), dto.getAvgScore());
        assertSame(failed, dto.getLatest(), "latest 取轮次最大的第 2 轮");
    }

    @Test
    void 伙伴统计_空列表全零且派生为null() {
        PartnerSampleStatsDTO dto = SampleCalc.stats(Collections.emptyList());
        assertEquals(0, dto.getTotal());
        assertEquals(0, dto.getConcluded());
        assertNull(dto.getPassRate());
        assertNull(dto.getAvgScore());
        assertNull(dto.getLatest());
    }

    // ==================== 指标卡 ====================

    @Test
    void 指标卡_状态计数与超期数() {
        List<FePartnerSampleCheck> list = Arrays.asList(
                s(1L, P1, "submitted", 1, daysAgo(6)),
                s(2L, P1, "submitted", 1, daysAgo(0)),
                s(3L, P2, "testing", 1, daysAgo(10)),
                scored(4L, "80"),
                s(5L, P2, "failed", 1, daysAgo(8)),
                s(6L, P3, "cancelled", 1, daysAgo(7)));
        list.get(3).setStatus("passed");
        PartnerSampleMetricsDTO dto = SampleCalc.metrics(list, TODAY);
        assertEquals(6, dto.getTotal());
        assertEquals(2, dto.getPending());
        assertEquals(1, dto.getTesting());
        assertEquals(1, dto.getPassed());
        assertEquals(1, dto.getFailed());
        assertEquals(1, dto.getCancelled());
        assertEquals(new BigDecimal("0.5000"), dto.getPassRate());
        assertEquals(1, dto.getPendingOverdue(), "只有送检 6 天仍待验收的那条超期");
    }

    @Test
    void 指标卡_无结论合格率为null() {
        PartnerSampleMetricsDTO dto = SampleCalc.metrics(
                Arrays.asList(s(1L, P1, "submitted", 1, daysAgo(1)), s(2L, P1, "testing", 1, daysAgo(0))), TODAY);
        assertNull(dto.getPassRate());
        assertEquals(0, dto.getPendingOverdue());
    }

    // ==================== 排名 ====================

    @Test
    void 排名_合格率升序_null按1_同率总数降序() {
        List<FePartnerSampleCheck> list = new ArrayList<>();
        // P1：合格率 0.5，总数 2
        list.add(concluded(1L, P1, "passed"));
        list.add(concluded(2L, P1, "failed"));
        // P2：合格率 1，总数 1
        list.add(concluded(3L, P2, "passed"));
        // P3：无结论（按 1），总数 3
        list.add(s(4L, P3, "submitted", 1, daysAgo(1)));
        list.add(s(5L, P3, "testing", 1, daysAgo(1)));
        list.add(s(6L, P3, "cancelled", 1, daysAgo(1)));
        // P4：合格率 0，总数 1
        list.add(concluded(7L, P4, "failed"));
        // P5：合格率 0.5，总数 3（同率比 P1 多 → 排在 P1 前）
        list.add(concluded(8L, P5, "passed"));
        list.add(concluded(9L, P5, "failed"));
        list.add(s(10L, P5, "submitted", 1, daysAgo(0)));
        List<PartnerSampleRankDTO> rows = SampleCalc.rank(list);
        assertEquals(Arrays.asList(String.valueOf(P4), String.valueOf(P5), String.valueOf(P1),
                String.valueOf(P3), String.valueOf(P2)), partnerIds(rows));
        assertEquals(new BigDecimal("0.0000"), rows.get(0).getStats().getPassRate());
        assertNull(rows.get(3).getStats().getPassRate(), "P3 无结论，passRate 保持 null（排序时按 1）");
    }

    @Test
    void 排名_空列表返回空() {
        assertTrue(SampleCalc.rank(Collections.emptyList()).isEmpty());
    }

    // ==================== 测试辅助 ====================

    private static String daysAgo(int days) {
        return TODAY.minusDays(days).toString();
    }

    private static FePartnerSampleCheck s(Long id, Long partnerId, String status, Integer round, String submittedAt) {
        FePartnerSampleCheck e = new FePartnerSampleCheck();
        e.setId(id);
        e.setPartnerId(partnerId);
        e.setStatus(status);
        e.setRound(round);
        e.setSubmittedAt(submittedAt);
        return e;
    }

    private static FePartnerSampleCheck scored(Long id, String score) {
        FePartnerSampleCheck e = s(id, P1, "passed", 1, daysAgo(1));
        e.setScore(new BigDecimal(score));
        return e;
    }

    private static FePartnerSampleCheck concluded(Long id, Long partnerId, String status) {
        return s(id, partnerId, status, 1, daysAgo(1));
    }

    private static List<String> partnerIds(List<PartnerSampleRankDTO> rows) {
        List<String> ids = new ArrayList<>();
        for (PartnerSampleRankDTO row : rows) {
            ids.add(row.getPartnerId());
        }
        return ids;
    }
}