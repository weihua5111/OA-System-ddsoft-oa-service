package org.flowengine.okr.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 报告实体的领域规则测试。
 *
 * <p>锁住类型/状态/信心度归一化、周期锚点折算（周报对齐周一、月报对齐 1 号、
 * 复盘记成文日期）、未来拦截与提交态规则。异常文案与搬迁前逐字一致。
 */
@Tag("dev")
class FeOkrReportTest {

    private FeOkrReport report() {
        return new FeOkrReport().setSourceType("objective").setSourceId(1L)
                .setReportType("week").setPeriodStart(LocalDate.of(2026, 12, 7))
                .setKeepText("完成").setProblemText("问题").setTryText("尝试")
                .setUnfinishedText("未完成").setPlanText("计划");
    }

    // ---------- 入参归一化 ----------

    @Test
    void 归属对象id必填() {
        assertEquals("报告归属对象 id 不能为空",
                assertThrows(ServiceException.class,
                        () -> report().setSourceId(null).requireSourceId()).getMessage());
        assertDoesNotThrow(() -> report().requireSourceId());
    }

    @Test
    void 源类型白名单并归一化小写() {
        assertEquals("objective", FeOkrReport.requireSourceType("Objective"));
        assertEquals("key_result", FeOkrReport.requireSourceType("KEY_RESULT"));
        assertEquals("报告归属类型不支持：task，仅支持 objective(目标) / key_result(关键结果)",
                assertThrows(ServiceException.class,
                        () -> FeOkrReport.requireSourceType("task")).getMessage());
    }

    @Test
    void 报告类型白名单并归一化小写() {
        assertEquals("week", FeOkrReport.requireReportType("WEEK"));
        assertEquals("review", FeOkrReport.requireReportType("review"));
        assertEquals("报告类型不支持：hour，仅支持 day(日报) / week(周报) / month(月报) / review(复盘)",
                assertThrows(ServiceException.class,
                        () -> FeOkrReport.requireReportType("hour")).getMessage());
    }

    @Test
    void 状态不传按草稿落非法拒绝() {
        assertEquals("draft", FeOkrReport.normalizeStatus(null));
        assertEquals("draft", FeOkrReport.normalizeStatus("  "));
        assertEquals("submitted", FeOkrReport.normalizeStatus("SUBMITTED"));
        assertEquals("报告状态不支持：published，仅支持 draft(草稿) / submitted(已提交)",
                assertThrows(ServiceException.class,
                        () -> FeOkrReport.normalizeStatus("published")).getMessage());
    }

    @Test
    void 信心度可空非空归一化小写() {
        assertNull(FeOkrReport.normalizeConfidence(null));
        assertNull(FeOkrReport.normalizeConfidence("  "));
        assertEquals("on_track", FeOkrReport.normalizeConfidence("ON_TRACK"));
        assertEquals("非法信心度：pretty_good",
                assertThrows(ServiceException.class,
                        () -> FeOkrReport.normalizeConfidence("pretty_good")).getMessage());
    }

    // ---------- resolvePeriod ----------

    @Test
    void 周报对齐周一月报对齐1号日报不变() {
        // 2026-12-10 是周四，该周周一是 12-07
        assertEquals(LocalDate.of(2026, 12, 7),
                FeOkrReport.resolvePeriod("week", LocalDate.of(2026, 12, 10)));
        assertEquals(LocalDate.of(2026, 12, 1),
                FeOkrReport.resolvePeriod("month", LocalDate.of(2026, 12, 10)));
        assertEquals(LocalDate.of(2026, 12, 10),
                FeOkrReport.resolvePeriod("day", LocalDate.of(2026, 12, 10)));
    }

    @Test
    void 周一当天与月初当天归一化不变() {
        assertEquals(LocalDate.of(2026, 12, 7),
                FeOkrReport.resolvePeriod("week", LocalDate.of(2026, 12, 7)));
        assertEquals(LocalDate.of(2026, 12, 1),
                FeOkrReport.resolvePeriod("month", LocalDate.of(2026, 12, 1)));
    }

    @Test
    void 复盘记成文日期不传就是今天() {
        assertEquals(LocalDate.now(), FeOkrReport.resolvePeriod("review", null));
        assertEquals(LocalDate.of(2026, 12, 1),
                FeOkrReport.resolvePeriod("review", LocalDate.of(2026, 12, 1)));
    }

    @Test
    void 非复盘缺周期拒绝() {
        assertEquals("报告周期不能为空",
                assertThrows(ServiceException.class,
                        () -> FeOkrReport.resolvePeriod("week", null)).getMessage());
    }

    @Test
    void 不许预写未来的报告() {
        LocalDate future = LocalDate.now().plusDays(10);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> FeOkrReport.resolvePeriod("week", future));
        assertEquals("不能预写未来的周报：" + future.with(java.time.temporal.TemporalAdjusters
                .previousOrSame(java.time.DayOfWeek.MONDAY)), ex.getMessage());
        assertThrows(ServiceException.class, () -> FeOkrReport.resolvePeriod("review", future));
    }

    // ---------- 提交与正文 ----------

    @Test
    void 已提交拒绝重复提交() {
        FeOkrReport r = report().setStatus("submitted");
        assertEquals("该报告已提交，无需重复提交",
                assertThrows(ServiceException.class, r::requireNotSubmitted).getMessage());
        assertDoesNotThrow(() -> report().setStatus("draft").requireNotSubmitted());
        FeOkrReport draft = report().setStatus("draft");
        draft.markSubmitted();
        assertEquals("submitted", draft.getStatus());
    }

    @Test
    void 正文五段整体覆盖传null即清空且不碰其它字段() {
        FeOkrReport exist = report().setConfidence("on_track").setStatus("submitted");
        FeOkrReport patch = new FeOkrReport().setKeepText("新完成").setProblemText(null);
        exist.applyContentFrom(patch);
        assertEquals("新完成", exist.getKeepText());
        assertNull(exist.getProblemText(), "传 null 就是清空这段");
        assertNull(exist.getTryText());
        assertEquals("on_track", exist.getConfidence(), "信心度有专用入口");
        assertEquals("submitted", exist.getStatus());
        assertEquals(LocalDate.of(2026, 12, 7), exist.getPeriodStart());
    }
}