package org.flowengine.reservation.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.reservation.domain.entity.FeRsvRecurringTemplate;
import org.flowengine.reservation.domain.repository.FeRsvRecurringTemplateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 周期预约模板测试。
 * 20261007-chenweihua：重点验两处——「已生成期数精确计数」与
 * 「repeat_count 扣减后再封顶」。这两处一旦偏差，表现是模板提前停
 * 或超量建单，都不抛异常，只能靠这里钉住。
 */
@Tag("dev")
@DisplayName("周期预约模板与每日补齐")
class RecurringTemplateApplicationServiceTest {

    private RecurringTemplateApplicationService service;
    private List<FeRsvRecurringTemplate> templates;

    @BeforeEach
    void setUp() {
        templates = new ArrayList<>();
        service = new RecurringTemplateApplicationService(new StubRepository(), new ObjectMapper());
    }

    // ---------- 频次匹配 ----------

    @Test
    @DisplayName("daily 每天都命中")
    void dailyMatchesEveryDay() {
        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-01");
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 10, 1)));
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 10, 7)));
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 10, 31)));
    }

    @Test
    @DisplayName("weekly 只命中配置的星期")
    void weeklyMatchesConfiguredDays() {
        // 2026-10-05 是周一
        FeRsvRecurringTemplate template = template(1L, "weekly", "[1,3,5]", null, "2026-10-01");
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 10, 5)));
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 10, 7)));
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 10, 9)));
        assertFalse(service.matchesOn(template, LocalDate.of(2026, 10, 6)));
    }

    @Test
    @DisplayName("weekly 未配星期时退化成每周一而非每天")
    void weeklyWithoutDaysFallsBackToMonday() {
        FeRsvRecurringTemplate template = template(1L, "weekly", null, null, "2026-10-01");
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 10, 5)));
        // 关键：不能变成每天，否则会凭空多出 6 倍预约单
        assertFalse(service.matchesOn(template, LocalDate.of(2026, 10, 6)));
    }

    @Test
    @DisplayName("monthly 只命中配置的日期")
    void monthlyMatchesConfiguredDays() {
        FeRsvRecurringTemplate template = template(1L, "monthly", null, "[1,15]", "2026-10-01");
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 10, 1)));
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 10, 15)));
        assertFalse(service.matchesOn(template, LocalDate.of(2026, 10, 2)));
    }

    @Test
    @DisplayName("monthly 配 31 号时短月收口到最后一天")
    void monthlyThirtyFirstFallsBackToMonthEnd() {
        FeRsvRecurringTemplate template = template(1L, "monthly", null, "[31]", "2026-01-01");
        // 2026-02-28 是 2 月最后一天，应命中
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 2, 28)));
        // 2026-04-30 同理
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 4, 30)));
        // 12 月有 31 号，精确命中
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 12, 31)));
        // 11 月只有 30 天，31 号收口到 30 日 —— 与 2 月收口到 28 日是同一条规则
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 11, 30)));
        // 30 号不是 11 月最后一天之外的普通日，也不该命中（11-29 不是最后一天）
        assertFalse(service.matchesOn(template, LocalDate.of(2026, 11, 29)));
    }

    @Test
    @DisplayName("monthly 配 30 号时 2 月收口到最后一天")
    void monthlyThirtiethFallsBackInShortMonth() {
        FeRsvRecurringTemplate template = template(1L, "monthly", null, "[30]", "2026-01-01");
        // 收口口径统一为「配置日号超出当月天数就落到月末」，
        // [31] 与 [30] 用同一条规则，不能一个收口一个不收口
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 2, 28)));
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 3, 30)));
    }

    @Test
    @DisplayName("monthly 未配日期时退化成每月 1 号")
    void monthlyWithoutDaysFallsBackToFirst() {
        FeRsvRecurringTemplate template = template(1L, "monthly", null, null, "2026-10-01");
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 10, 1)));
        assertFalse(service.matchesOn(template, LocalDate.of(2026, 10, 2)));
    }

    @Test
    @DisplayName("非法 JSON 按默认值处理而不是抛异常")
    void illegalJsonFallsBack() {
        FeRsvRecurringTemplate template = template(1L, "weekly", "not-json", null, "2026-10-01");
        // 运营随手配坏了不该让整轮生成停摆
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 10, 5)));
    }

    @Test
    @DisplayName("JSON 里的越界值被丢弃")
    void outOfRangeValuesDropped() {
        // 0 和 8 都不是合法 ISO 星期
        FeRsvRecurringTemplate template = template(1L, "weekly", "[0,1,8]", null, "2026-10-01");
        assertEquals(1, service.countMatched(template, LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 5)));
    }

    @Test
    @DisplayName("未知频次不生成")
    void unknownFreqNeverMatches() {
        FeRsvRecurringTemplate template = template(1L, "yearly", null, null, "2026-10-01");
        assertFalse(service.matchesOn(template, LocalDate.of(2026, 10, 1)));
    }

    @Test
    @DisplayName("生效日之前不命中")
    void beforeStartDateNeverMatches() {
        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-10");
        assertFalse(service.matchesOn(template, LocalDate.of(2026, 10, 9)));
        assertTrue(service.matchesOn(template, LocalDate.of(2026, 10, 10)));
    }

    // ---------- 期数精确计数 ----------

    @Test
    @DisplayName("daily 计数等于区间天数")
    void dailyCountEqualsDays() {
        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-01");
        // 10-01 到 10-31 共 31 天
        assertEquals(31, service.countMatched(template, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31)));
    }

    @Test
    @DisplayName("weekly 单日计数为 1")
    void weeklySingleDay() {
        FeRsvRecurringTemplate template = template(1L, "weekly", "[1]", null, "2026-10-01");
        assertEquals(1, service.countMatched(template, LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 5)));
    }

    @Test
    @DisplayName("weekly 跨 31 天恰好 5 期（区间起止非周一）")
    void weeklyThirtyOneDays() {
        FeRsvRecurringTemplate template = template(1L, "weekly", "[1]", null, "2026-10-01");
        // 2026-10-01 周四 → 10-31 周六，其中的周一：5/12/19/26 共 4 个，
        // 再加 11-02 不在区间内。精确计数不能靠「天数/7」估算
        assertEquals(4, service.countMatched(template, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31)));
    }

    @Test
    @DisplayName("weekly 配 7 天等于区间天数")
    void weeklyAllDaysEqualsDaily() {
        FeRsvRecurringTemplate template = template(1L, "weekly", "[1,2,3,4,5,6,7]", null, "2026-10-01");
        assertEquals(31, service.countMatched(template, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31)));
    }

    @Test
    @DisplayName("weekly 起始日为周一时首日即命中")
    void weeklyStartsOnMonday() {
        FeRsvRecurringTemplate template = template(1L, "weekly", "[1]", null, "2026-10-05");
        // 10-05 是周一，从这天起的 29 天（10-05..11-02）含 5 个周一
        assertEquals(5, service.countMatched(template, LocalDate.of(2026, 10, 5), LocalDate.of(2026, 11, 2)));
    }

    @Test
    @DisplayName("monthly 配 31 号时一年 12 期")
    void monthlyThirtyFirstWholeYear() {
        FeRsvRecurringTemplate template = template(1L, "monthly", null, "[31]", "2026-01-01");
        // 2026 是平年，2/4/6/9/11 月无 31 号，全部收口到当月最后一天 → 仍是 12 期
        assertEquals(12, service.countMatched(template, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)));
    }

    @Test
    @DisplayName("monthly 配 1 号与 15 号时一年 24 期")
    void monthlyTwoDaysWholeYear() {
        FeRsvRecurringTemplate template = template(1L, "monthly", null, "[1,15]", "2026-01-01");
        assertEquals(24, service.countMatched(template, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)));
    }

    @Test
    @DisplayName("monthly 配 30 号时短月收口后仍是每月一期")
    void monthlyThirtiethFallsBackInShortMonthCount() {
        FeRsvRecurringTemplate template = template(1L, "monthly", null, "[30]", "2026-01-01");
        // 收口到月末后每个自然月仍产出一期，一年 12 期；
        // 若不收口，2 月/4 月等会静默跳过，用户会以为漏跑了
        assertEquals(12, service.countMatched(template, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)));
    }

    @Test
    @DisplayName("monthly 多个日号收口到同一天时只计一期")
    void monthlyCollapsedDaysCountOnce() {
        FeRsvRecurringTemplate template = template(1L, "monthly", null, "[28,30,31]", "2026-01-01");
        // 2 月只有 28 天，28/30/31 三个日号全部收口到 28 号。
        // 挨个累加会把 2 月算成 3 期，与 matchesOn 每天只判一次命中自相矛盾，
        // 高估的期数会让 reachedEnd 提前认定repeat_count 已用尽
        assertEquals(1, service.countMatched(template, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28)));
    }

    @Test
    @DisplayName("monthly 收口去重后计数与逐日命中数一致")
    void monthlyCountMatchesDailyHits() {
        FeRsvRecurringTemplate template = template(1L, "monthly", null, "[28,30,31]", "2026-01-01");
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 12, 31);
        // 逐日命中数作为基准：计数口径必须与它相等，否则 repeat_count 会被误判
        long hitDays = from.datesUntil(to.plusDays(1))
                .filter(date -> service.matchesOn(template, date))
                .count();
        assertEquals((int) hitDays, service.countMatched(template, from, to));
    }

    @Test
    @DisplayName("monthly 收口重复不会让 repeat_count 提前用尽")
    void monthlyCollapseDoesNotExhaustCountEarly() {
        // 只配「每月最后一天」这一个语义：[30,31] 在 31 天的月份是 30 与31 两天，
        // 收口只在短月发生（2/4/6/9/11 月都落到月末）。这里取 2 月到 4 月这段：
        // 2 月(28 天) 收口成 1 期、3 月两期、4 月(30 天) 收口成 1 期，累计 4 期。
        // 若2 月被误算成 2 期（30 与 31 各计一次），到 3 月中旬就已用满 4 次，
        // 3 月 31 号那期会被 reachedEnd 拒掉
        FeRsvRecurringTemplate template = template(1L, "monthly", null, "[30,31]", "2026-02-01");
        template.setRepeatCount(4);
        assertEquals(1, service.countMatched(template, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28)));
        assertEquals(2, service.countMatched(template, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31)));
        assertEquals(1, service.countMatched(template, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30)));
        // 走到 4 月 30 日（第 4 期当天）仍应允许生成
        assertFalse(service.reachedEnd(template, LocalDate.of(2026, 4, 30)));
    }

    @Test
    @DisplayName("计数区间非法时返回 0")
    void countMatchedInvalidRange() {        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-01");
        assertEquals(0, service.countMatched(template, LocalDate.of(2026, 10, 10), LocalDate.of(2026, 10, 1)));
    }

    @Test
    @DisplayName("计数区间早于生效日时从生效日起算")
    void countMatchedClampsToStart() {
        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-10");
        assertEquals(2, service.countMatched(template, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 11)));
    }

    // ---------- 结束判定 ----------

    @Test
    @DisplayName("次数用尽后不再生成")
    void reachedEndByCount() {
        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-01");
        template.setRepeatCount(5);
        // 已生成 4 期，10-05 是第 5 期，还可生成
        assertFalse(service.reachedEnd(template, LocalDate.of(2026, 10, 5)));
        // 10-06 已是第 6 期
        assertTrue(service.reachedEnd(template, LocalDate.of(2026, 10, 6)));
    }

    @Test
    @DisplayName("repeat_count=0 表示不限次数")
    void zeroCountMeansUnlimited() {
        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-01");
        template.setRepeatCount(0);
        assertFalse(service.reachedEnd(template, LocalDate.of(2030, 1, 1)));
    }

    @Test
    @DisplayName("越过截止日即结束")
    void reachedEndByDate() {
        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-01");
        template.setEndDate(LocalDateTime.of(2026, 10, 5, 0, 0));
        assertFalse(service.reachedEnd(template, LocalDate.of(2026, 10, 5)));
        assertTrue(service.reachedEnd(template, LocalDate.of(2026, 10, 6)));
    }

    @Test
    @DisplayName("次数与截止日取先到者：次数先到则按次数停")
    void countWinsOverDate() {
        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-01");
        template.setRepeatCount(3);
        // 截止日给到月底，但次数只用 3 期就该停
        template.setEndDate(LocalDateTime.of(2026, 10, 31, 0, 0));
        assertTrue(service.reachedEnd(template, LocalDate.of(2026, 10, 4)));
    }

    @Test
    @DisplayName("次数与截止日取先到者：截止日先到则按日期停")
    void dateWinsOverCount() {
        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-01");
        template.setRepeatCount(100);
        template.setEndDate(LocalDateTime.of(2026, 10, 3, 0, 0));
        assertFalse(service.reachedEnd(template, LocalDate.of(2026, 10, 3)));
        assertTrue(service.reachedEnd(template, LocalDate.of(2026, 10, 4)));
    }

    // ---------- 展开 ----------

    @Test
    @DisplayName("weekly 展开 60 期不被循环天数上限截断")
    void weeklyExpandsSixtyPeriods() {
        // 这是本服务的核心修正点：repeat_count 是结果条数上限而非循环天数上限。
        // 「每周一重复 60 次」需要跨 420 天，按循环 60 天只能拿到 8 期
        FeRsvRecurringTemplate template = template(1L, "weekly", "[1]", null, "2026-10-05");
        template.setRepeatCount(60);
        List<LocalDate> dates = service.expand(template, LocalDate.of(2026, 10, 5), LocalDate.of(2028, 12, 31));
        assertEquals(60, dates.size());
        assertEquals(LocalDate.of(2026, 10, 5), dates.get(0));
        // 60 期跨 59 周：起始 2026-10-05 是周一，末日为 59 周后的周一
        assertEquals(LocalDate.of(2026, 10, 5).plusWeeks(59), dates.get(59));
        // 每一期都必须还是周一，防止频次判定被 period 累加过程带偏
        for (LocalDate date : dates) {
            assertEquals(1, date.getDayOfWeek().getValue());
        }
    }

    @Test
    @DisplayName("展开扣减已生成期数")
    void expandSubtractsGenerated() {
        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-01");
        template.setRepeatCount(5);
        // 从 10-03 起展开时，10-01 与 10-02 已占掉 2 期，只剩 3 期
        List<LocalDate> dates = service.expand(template, LocalDate.of(2026, 10, 3), LocalDate.of(2026, 10, 31));
        assertEquals(3, dates.size());
        assertEquals(LocalDate.of(2026, 10, 3), dates.get(0));
    }

    @Test
    @DisplayName("次数已用尽时展开为空")
    void expandEmptyWhenCountUsedUp() {
        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-01");
        template.setRepeatCount(2);
        assertTrue(service.expand(template, LocalDate.of(2026, 10, 10), LocalDate.of(2026, 10, 31)).isEmpty());
    }

    @Test
    @DisplayName("展开不越过截止日")
    void expandRespectsEndDate() {
        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-01");
        template.setEndDate(LocalDateTime.of(2026, 10, 5, 0, 0));
        List<LocalDate> dates = service.expand(template, null, null);
        assertEquals(5, dates.size());
        assertEquals(LocalDate.of(2026, 10, 5), dates.get(4));
    }

    @Test
    @DisplayName("展开的期数与 countMatched 口径一致")
    void expandAgreesWithCountMatched() {
        // expand 逐日判定、countMatched 按月直算，两条独立路径必须得出同一个数。
        // 收口去重前的 bug 正是两者不一致：2 月被countMatched 算成 3 期
        for (String monthDays : new String[]{"[1]", "[15]", "[31]", "[28,30,31]", "[1,15,31]"}) {
            FeRsvRecurringTemplate template = template(1L, "monthly", null, monthDays, "2026-01-01");
            template.setEndDate(LocalDateTime.of(2026, 12, 31, 0, 0));
            List<LocalDate> dates = service.expand(template, null, null);
            assertEquals(service.countMatched(template, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)),
                    dates.size(), "monthDays=" + monthDays);
        }
    }

    @Test
    @DisplayName("monthly 配 31 号展开时短月收口")
    void expandMonthlyShortMonth() {
        FeRsvRecurringTemplate template = template(1L, "monthly", null, "[31]", "2026-01-01");
        template.setEndDate(LocalDateTime.of(2026, 4, 30, 0, 0));
        List<LocalDate> dates = service.expand(template, null, null);
        assertEquals(4, dates.size());
        assertEquals(LocalDate.of(2026, 1, 31), dates.get(0));
        assertEquals(LocalDate.of(2026, 2, 28), dates.get(1));
        assertEquals(LocalDate.of(2026, 3, 31), dates.get(2));
        assertEquals(LocalDate.of(2026, 4, 30), dates.get(3));
    }

    @Test
    @DisplayName("展开起始早于生效日时从生效日算起")
    void expandClampsToStartDate() {
        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-10");
        List<LocalDate> dates = service.expand(template, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 12));
        assertEquals(3, dates.size());
        assertEquals(LocalDate.of(2026, 10, 10), dates.get(0));
    }

    @Test
    @DisplayName("配了非法月日的模板不会死循环")
    void illegalMonthDayTerminates() {
        // month_days 配 [99] 会被 parseIntList 的范围校验丢弃 → 退化成每月 1 号。
        // 若真按 99 号逐日推进就会死循环把定时任务线程挂死
        FeRsvRecurringTemplate template = template(1L, "monthly", null, "[99]", "2026-01-01");
        template.setEndDate(LocalDateTime.of(2026, 12, 31, 0, 0));
        List<LocalDate> dates = service.expand(template, null, null);
        assertEquals(12, dates.size());
        assertEquals(LocalDate.of(2026, 1, 1), dates.get(0));
    }

    @Test
    @DisplayName("起止日期相同且命中时展开出 1 期")
    void expandSingleDay() {
        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-05");
        List<LocalDate> dates = service.expand(template, LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 5));
        assertEquals(1, dates.size());
    }

    @Test
    @DisplayName("模板缺 startDate 时展开为空")
    void expandWithoutStartDate() {
        FeRsvRecurringTemplate template = new FeRsvRecurringTemplate();
        template.setId(1L);
        template.setFreq("daily");
        assertTrue(service.expand(template, null, null).isEmpty());
    }

    // ---------- 每日补齐 ----------

    @Test
    @DisplayName("命中频次时推进 last_generate_date")
    void dailyFillAdvancesCursor() {
        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-01");
        templates.add(template);
        int generated = service.runDailyFill(LocalDate.of(2026, 10, 7), 100);
        assertEquals(1, generated);
        assertEquals(LocalDate.of(2026, 10, 7), template.getLastGenerateDate());
    }

    @Test
    @DisplayName("非命中日期不消耗补齐权")
    void dailyFillSkipsNonMatchingDay() {
        // weekly 只配周一，10-07 是周三
        FeRsvRecurringTemplate template = template(1L, "weekly", "[1]", null, "2026-10-01");
        templates.add(template);
        assertEquals(0, service.runDailyFill(LocalDate.of(2026, 10, 7), 100));
        // 关键：cursor 必须保持不动，留给下周一
        assertEquals(null, template.getLastGenerateDate());
    }

    @Test
    @DisplayName("条件更新影响行数为 0 时放弃生成")
    void dailyFillGivesUpWhenStolen() {
        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-01");
        // 库里 last_generate_date 已是今天，说明别的实例先抢到了
        template.setLastGenerateDate(LocalDate.of(2026, 10, 7));
        templates.add(template);
        assertEquals(0, service.runDailyFill(LocalDate.of(2026, 10, 7), 100));
    }

    @Test
    @DisplayName("次数用尽的模板不再补齐")
    void dailyFillSkipsExhaustedTemplate() {
        FeRsvRecurringTemplate template = template(1L, "daily", null, null, "2026-10-01");
        template.setRepeatCount(3);
        templates.add(template);
        // 10-07 已是第 7 期，远超 3 期
        assertEquals(0, service.runDailyFill(LocalDate.of(2026, 10, 7), 100));
        assertEquals(null, template.getLastGenerateDate());
    }

    @Test
    @DisplayName("补齐 today 为空时直接返回 0")
    void dailyFillNullToday() {
        assertEquals(0, service.runDailyFill(null, 100));
    }

    @Test
    @DisplayName("空模板列表不报错")
    void dailyFillEmptyList() {
        assertEquals(0, service.runDailyFill(LocalDate.of(2026, 10, 7), 100));
    }

    // ---------- 替身 ----------

    private FeRsvRecurringTemplate template(Long id, String freq, String weekDays, String monthDays, String startDate) {
        FeRsvRecurringTemplate template = new FeRsvRecurringTemplate();
        template.setId(id);
        template.setFreq(freq);
        template.setWeekDays(weekDays);
        template.setMonthDays(monthDays);
        template.setStartDate(LocalDateTime.parse(startDate + "T00:00:00"));
        template.setStatus("0");
        template.setDelFlag("0");
        return template;
    }

    /**
     * 仓储替身。
     *
     * <p>如实模拟条件更新语义：last_generate_date 已是目标日期时返回 0，
     * 不能无脑返回 1——否则「多实例抢协调权」这条判据根本验证不到。
     */
    private class StubRepository implements FeRsvRecurringTemplateRepository {

        @Override
        public FeRsvRecurringTemplate selectById(Long id) {
            return templates.stream().filter(t -> t.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public List<FeRsvRecurringTemplate> listForDailyFill(LocalDate today, int limit) {
            return new ArrayList<>(templates);
        }

        @Override
        public List<FeRsvRecurringTemplate> listByServiceId(Long serviceId) {
            return new ArrayList<>(templates);
        }

        @Override
        public Long insert(FeRsvRecurringTemplate template) {
            templates.add(template);
            return template.getId();
        }

        @Override
        public int update(FeRsvRecurringTemplate template) {
            return 1;
        }

        @Override
        public int advanceLastGenerateDate(Long id, LocalDate today) {
            for (FeRsvRecurringTemplate t : templates) {
                if (!t.getId().equals(id)) {
                    continue;
                }
                // IS DISTINCT FROM 的语义：相等（含都为 null）时谓词不成立
                if (today.equals(t.getLastGenerateDate())) {
                    return 0;
                }
                t.setLastGenerateDate(today);
                return 1;
            }
            return 0;
        }

        @Override
        public int deleteById(Long id) {
            templates.removeIf(t -> t.getId().equals(id));
            return 1;
        }
    }
}
