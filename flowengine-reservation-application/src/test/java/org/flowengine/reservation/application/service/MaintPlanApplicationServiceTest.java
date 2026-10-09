package org.flowengine.reservation.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvMaintPlan;
import org.flowengine.reservation.domain.repository.FeRsvMaintPlanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 维保计划下次生成时间推算测试。
 * 20261007-chenweihua：日期推算是本类最容易出错的地方，且错了不抛异常——
 * 巡检计划悄悄不跑、或每天跑一次，都要等到现场没人巡检时才发现。
 */
@Tag("dev")
@DisplayName("维保计划下次生成时间推算")
class MaintPlanApplicationServiceTest {

    private MaintPlanApplicationService service;
    private List<FeRsvMaintPlan> plans;

    @BeforeEach
    void setUp() {
        plans = new ArrayList<>();
        service = new MaintPlanApplicationService(new StubRepository(), new ObjectMapper());
    }

    // ===== daily =====

    @Test
    @DisplayName("daily：次日同一时刻")
    void dailyNextDay() {
        LocalDateTime from = LocalDateTime.of(2026, 10, 7, 9, 0);
        assertEquals(LocalDateTime.of(2026, 10, 8, 9, 0),
                service.resolveNextGenerateTime(plan("daily", null, null), from));
    }

    // ===== weekly =====

    @Test
    @DisplayName("weekly：命中下一个生效周几")
    void weeklyNextConfiguredDay() {
        // 2026-10-07 是周三，从周三找下一个周五（weekDays=[5]）
        LocalDateTime from = LocalDateTime.of(2026, 10, 7, 9, 0);
        assertEquals(LocalDateTime.of(2026, 10, 9, 9, 0),
                service.resolveNextGenerateTime(plan("weekly", "[5]", null), from));
    }

    @Test
    @DisplayName("weekly：下周同一天（当前周几已在配置里）")
    void weeklyRollsToNextWeek() {
        // from 是周五（2026-10-09），weekDays=[5] → 严格更晚 → 下周五
        LocalDateTime from = LocalDateTime.of(2026, 10, 9, 9, 0);
        assertEquals(LocalDateTime.of(2026, 10, 16, 9, 0),
                service.resolveNextGenerateTime(plan("weekly", "[5]", null), from));
    }

    @Test
    @DisplayName("weekly：多天配置取最近的一天")
    void weeklyPicksNearest() {
        // 周三起算，配置 [1,3,5] → 周五最近（当天周三不算，必须严格更晚）
        LocalDateTime from = LocalDateTime.of(2026, 10, 7, 9, 0);
        assertEquals(LocalDateTime.of(2026, 10, 9, 9, 0),
                service.resolveNextGenerateTime(plan("weekly", "[1,3,5]", null), from));
    }

    @Test
    @DisplayName("weekly：未配置周几默认周一")
    void weeklyDefaultsToMonday() {
        // 周三起算，未配置 → 下周一 2026-10-12
        LocalDateTime from = LocalDateTime.of(2026, 10, 7, 9, 0);
        assertEquals(LocalDateTime.of(2026, 10, 12, 9, 0),
                service.resolveNextGenerateTime(plan("weekly", null, null), from));
    }

    @Test
    @DisplayName("weekly：周日（ISO 7）能正确命中")
    void weeklyHandlesSunday() {
        // 2026-10-11 是周日，从周四找下一个周日
        LocalDateTime from = LocalDateTime.of(2026, 10, 8, 9, 0);
        assertEquals(LocalDateTime.of(2026, 10, 11, 9, 0),
                service.resolveNextGenerateTime(plan("weekly", "[7]", null), from));
    }

    // ===== monthly =====

    @Test
    @DisplayName("monthly：本月还没到的日优先取本月")
    void monthlyTakesSameMonth() {
        // 10 月 7 日起算，配 15 号 → 本月 15 号
        LocalDateTime from = LocalDateTime.of(2026, 10, 7, 9, 0);
        assertEquals(LocalDateTime.of(2026, 10, 15, 9, 0),
                service.resolveNextGenerateTime(plan("monthly", null, "[15]"), from));
    }

    @Test
    @DisplayName("monthly：本月已过则顺延到下月")
    void monthlyRollsToNextMonth() {
        // 10 月 20 日起算，配 15 号 → 已过 → 下月 15 号
        LocalDateTime from = LocalDateTime.of(2026, 10, 20, 9, 0);
        assertEquals(LocalDateTime.of(2026, 11, 15, 9, 0),
                service.resolveNextGenerateTime(plan("monthly", null, "[15]"), from));
    }

    @Test
    @DisplayName("monthly：31 号落在 30 天的月份收口到 30 号")
    void monthlyClosesToShortMonth() {
        // 11 月只有 30 天，配 31 号 → 收口到 11 月 30 号，不抛异常
        LocalDateTime from = LocalDateTime.of(2026, 11, 1, 9, 0);
        assertEquals(LocalDateTime.of(2026, 11, 30, 9, 0),
                service.resolveNextGenerateTime(plan("monthly", null, "[31]"), from));
    }

    @Test
    @DisplayName("monthly：31 号落在 2 月收口到 28 号（平年）")
    void monthlyClosesToFeb28() {
        // 2026 是平年，2 月 28 天
        LocalDateTime from = LocalDateTime.of(2026, 2, 1, 9, 0);
        assertEquals(LocalDateTime.of(2026, 2, 28, 9, 0),
                service.resolveNextGenerateTime(plan("monthly", null, "[31]"), from));
    }

    @Test
    @DisplayName("monthly：多日配置取最近的")
    void monthlyPicksNearest() {
        // 从 10 月 7 日起算，配 [1,15,25] → 本月 15 号最近
        LocalDateTime from = LocalDateTime.of(2026, 10, 7, 9, 0);
        assertEquals(LocalDateTime.of(2026, 10, 15, 9, 0),
                service.resolveNextGenerateTime(plan("monthly", null, "[1,15,25]"), from));
    }

    @Test
    @DisplayName("monthly：未配置日号默认每月 1 号")
    void monthlyDefaultsToFirst() {
        LocalDateTime from = LocalDateTime.of(2026, 10, 7, 9, 0);
        assertEquals(LocalDateTime.of(2026, 11, 1, 9, 0),
                service.resolveNextGenerateTime(plan("monthly", null, null), from));
    }

    // ===== quarterly =====

    @Test
    @DisplayName("quarterly：三个月后的同一日")
    void quarterlyThreeMonthsLater() {
        // 10 月 7 日起算，配 15 号 → 下一个季度月（1 月）的 15 号
        LocalDateTime from = LocalDateTime.of(2026, 10, 7, 9, 0);
        assertEquals(LocalDateTime.of(2027, 1, 15, 9, 0),
                service.resolveNextGenerateTime(plan("quarterly", null, "[15]"), from));
    }

    // ===== yearly =====

    @Test
    @DisplayName("yearly：无上次生成记录时退回 1 月 1 日")
    void yearlyDefaultsToNewYear() {
        // 未生成过时锚点是 1 月 1 日。若当年元旦已过（from 是 10 月），顺延到次年元旦
        LocalDateTime from = LocalDateTime.of(2026, 10, 7, 9, 0);
        assertEquals(LocalDateTime.of(2027, 1, 1, 9, 0),
                service.resolveNextGenerateTime(plan("yearly", null, null), from));
    }

    @Test
    @DisplayName("yearly：与上次同月同日，次年才跑")
    void yearlySameMonthDayNextYear() {
        FeRsvMaintPlan p = plan("yearly", null, null);
        // 上次生成是 3 月 10 日，本次从 4 月起算 → 下次是次年 3 月 10 日
        p.setLastGenerateTime(LocalDateTime.of(2026, 3, 10, 9, 0));
        LocalDateTime from = LocalDateTime.of(2026, 4, 1, 9, 0);
        assertEquals(LocalDateTime.of(2027, 3, 10, 9, 0), service.resolveNextGenerateTime(p, from));
    }

    @Test
    @DisplayName("yearly：今年同月同日还没到则今年跑")
    void yearlySameYearIfNotPassed() {
        FeRsvMaintPlan p = plan("yearly", null, null);
        p.setLastGenerateTime(LocalDateTime.of(2025, 3, 10, 9, 0));
        LocalDateTime from = LocalDateTime.of(2026, 4, 1, 9, 0);
        // 锚点月日 3/10，今年 3/10 已过（from 是 4 月）→ 次年
        assertEquals(LocalDateTime.of(2027, 3, 10, 9, 0), service.resolveNextGenerateTime(p, from));
    }

    @Test
    @DisplayName("yearly：2 月 29 日锚点在平年收口到 2 月 28 日")
    void yearlyLeapDayClosesToFeb28() {
        FeRsvMaintPlan p = plan("yearly", null, null);
        p.setLastGenerateTime(LocalDateTime.of(2024, 2, 29, 9, 0));
        LocalDateTime from = LocalDateTime.of(2026, 3, 1, 9, 0);
        // 2026 平年 → 2 月只有 28 日，收口不抛异常
        assertEquals(LocalDateTime.of(2027, 2, 28, 9, 0), service.resolveNextGenerateTime(p, from));
    }

    // ===== 异常输入 =====

    @Test
    @DisplayName("未知频次返回 null（不生成），不退回 daily")
    void unknownFreqReturnsNull() {
        // 若退回 daily，季度巡检会变成每天生成，工单量一大就没人看了，
        // 配置写错的后果比不生成严重得多
        assertNull(service.resolveNextGenerateTime(plan("hourly", null, null),
                LocalDateTime.of(2026, 10, 7, 9, 0)));
    }

    @Test
    @DisplayName("非法 JSON 的周几按默认值处理，不抛异常")
    void malformedWeekDaysFallsBack() {
        assertNotNull(service.resolveNextGenerateTime(plan("weekly", "{不是数组", null),
                LocalDateTime.of(2026, 10, 7, 9, 0)));
    }

    @Test
    @DisplayName("非法 JSON 的日号按默认值处理")
    void malformedMonthDaysFallsBack() {
        assertNotNull(service.resolveNextGenerateTime(plan("monthly", null, "not-json"),
                LocalDateTime.of(2026, 10, 7, 9, 0)));
    }

    @Test
    @DisplayName("越界日号被夹到合法区间，不参与匹配")
    void outOfRangeMonthDayIgnored() {
        // 32 号与 0 号都非法 → 集合空 → 退回每月 1 号
        LocalDateTime from = LocalDateTime.of(2026, 10, 7, 9, 0);
        assertEquals(LocalDateTime.of(2026, 11, 1, 9, 0),
                service.resolveNextGenerateTime(plan("monthly", null, "[0,32]"), from));
    }

    @Test
    @DisplayName("非数组 JSON 当作未配置")
    void nonArrayJsonTreatedAsEmpty() {
        assertNotNull(service.resolveNextGenerateTime(plan("weekly", "{\"a\":1}", null),
                LocalDateTime.of(2026, 10, 7, 9, 0)));
    }

    @Test
    @DisplayName("plan 为 null 返回 null")
    void nullPlanReturnsNull() {
        assertNull(service.resolveNextGenerateTime(null, LocalDateTime.now()));
    }

    // ===== 生成一轮 =====

    @Test
    @DisplayName("runOnce 推进所有到期计划")
    void runOnceAdvancesDuePlans() {
        plans.add(duePlan(1L));
        plans.add(duePlan(2L));
        assertEquals(2, service.runOnce(LocalDateTime.now()));
    }

    @Test
    @DisplayName("runOnce 无到期计划返回 0")
    void runOnceNoDuePlans() {
        assertEquals(0, service.runOnce(LocalDateTime.now()));
    }

    @Test
    @DisplayName("被他人抢先推进的计划本轮放弃（影响行数 0）")
    void advanceOneReturnsFalseWhenStolen() {
        // 模拟多实例竞争：库里的 next_generate_time 已被另一个实例推到未来，
        // 本实例带来的期望值与之不符 → 条件更新影响 0 行 → 必须放弃，
        // 否则同一周期会生成两批工单
        FeRsvMaintPlan plan = duePlan(1L);
        plan.setFreq("daily");
        LocalDateTime stolenNext = LocalDateTime.now().plusDays(1);
        // 库中已是他人推进后的值
        FeRsvMaintPlan inRepo = duePlan(1L);
        inRepo.setFreq("daily");
        inRepo.setNextGenerateTime(stolenNext);
        plans.add(inRepo);
        // 本实例读到的是旧值（模拟读到后被他人抢先）
        plan.setNextGenerateTime(LocalDateTime.now().minusDays(1));

        assertFalse(service.advanceOne(plan));
        // 库中的值未被本实例覆盖
        assertEquals(stolenNext, inRepo.getNextGenerateTime());
    }

    @Test
    @DisplayName("配置非法算不出下次时间的计划不推进，但不抛异常")
    void uncomputablePlanSkipped() {
        FeRsvMaintPlan bad = duePlan(1L);
        bad.setFreq("hourly");
        plans.add(bad);
        // 脏配置不能让整轮生成挂掉
        assertEquals(0, service.runOnce(LocalDateTime.now()));
    }

    @Test
    @DisplayName("推进成功后下次生成时间被更新")
    void advanceOneUpdatesNextTime() {
        FeRsvMaintPlan plan = duePlan(1L);
        plan.setFreq("daily");
        plan.setNextGenerateTime(LocalDateTime.now().minusDays(1));
        // 必须先入替身库：条件推进靠「当前值仍等于期望值」判定，
        // 列表里没有这条计划时影响行数恒为 0
        plans.add(plan);
        assertTrue(service.advanceOne(plan));
        assertNotNull(plan.getNextGenerateTime());
        // 推进后应指向未来，而不是仍停在过去
        assertTrue(plan.getNextGenerateTime().isAfter(LocalDateTime.now()));
    }

    private FeRsvMaintPlan duePlan(long id) {
        FeRsvMaintPlan plan = new FeRsvMaintPlan();
        plan.setId(id);
        plan.setFreq("daily");
        plan.setNextGenerateTime(LocalDateTime.now().minusHours(1));
        plan.setStatus("0");
        plan.setDelFlag("0");
        return plan;
    }

    private FeRsvMaintPlan plan(String freq, String weekDays, String monthDays) {
        FeRsvMaintPlan plan = new FeRsvMaintPlan();
        plan.setId(1L);
        plan.setFreq(freq);
        plan.setWeekDays(weekDays);
        plan.setMonthDays(monthDays);
        plan.setStatus("0");
        plan.setDelFlag("0");
        return plan;
    }

    /** 仓储替身：内存列表 + 条件推进语义 */
    private class StubRepository implements FeRsvMaintPlanRepository {

        @Override
        public FeRsvMaintPlan selectById(Long id) {
            return plans.stream().filter(p -> p.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public List<FeRsvMaintPlan> listDuePlans(LocalDateTime dueBefore, int limit) {
            return plans.stream()
                    .filter(p -> p.getNextGenerateTime() == null || !p.getNextGenerateTime().isAfter(dueBefore))
                    .limit(limit)
                    .toList();
        }

        @Override
        public List<FeRsvMaintPlan> listByServiceId(Long serviceId) {
            return new ArrayList<>(plans);
        }

        @Override
        public Long insert(FeRsvMaintPlan plan) {
            plans.add(plan);
            return plan.getId();
        }

        @Override
        public int update(FeRsvMaintPlan plan) {
            return 1;
        }

        @Override
        public int advanceNextGenerateTime(Long id, LocalDateTime expect, LocalDateTime next) {
            // 模拟条件更新：只有当前值仍等于期望值才推进成功
            for (FeRsvMaintPlan p : plans) {
                if (p.getId().equals(id)
                        && (p.getNextGenerateTime() == null || p.getNextGenerateTime().isEqual(expect))) {
                    p.setNextGenerateTime(next);
                    return 1;
                }
            }
            return 0;
        }

        @Override
        public int deleteById(Long id) {
            return plans.removeIf(p -> p.getId().equals(id)) ? 1 : 0;
        }

        /** 本类用例只测周期推进语义，分页检索不在覆盖面内，返回空页即可 */
        @Override
        public PageResult<FeRsvMaintPlan> selectPage(
                int pageNum, int pageSize,
                String status, String keyword) {
            return PageResult.empty(pageNum, pageSize);
        }
    }
}
