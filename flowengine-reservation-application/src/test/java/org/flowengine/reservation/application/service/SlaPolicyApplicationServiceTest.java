package org.flowengine.reservation.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.reservation.domain.entity.FeRsvSlaPolicy;
import org.flowengine.reservation.domain.repository.FeRsvSlaPolicyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SLA 策略与双时钟判定测试。
 * 20261007-chenweihua：工作日口径的顺延最容易写错，且错了不抛异常——
 * 周五下午报的修会在周六上午被判违约，现场却查不出配置问题。
 */
@Tag("dev")
@DisplayName("SLA 策略与双时钟判定")
class SlaPolicyApplicationServiceTest {

    private SlaPolicyApplicationService service;
    private FeRsvSlaPolicy stored;

    @BeforeEach
    void setUp() {
        stored = null;
        service = new SlaPolicyApplicationService(new StubRepository(), new ObjectMapper());
    }

    // ===== 截止时间计算 =====

    @Test
    @DisplayName("自然时间口径：截止时间 = 起点 + 时限")
    void naturalClockDeadline() {
        FeRsvSlaPolicy policy = policy(60, 240, "0");
        LocalDateTime start = LocalDateTime.of(2026, 10, 7, 10, 0);
        SlaPolicyApplicationService.SlaDeadline deadline = service.resolveDeadline(1L, start, policy);
        assertEquals(LocalDateTime.of(2026, 10, 7, 11, 0), deadline.firstResponseDue());
        assertEquals(LocalDateTime.of(2026, 10, 7, 14, 0), deadline.resolveDue());
    }

    @Test
    @DisplayName("工作时间口径：下班后起算顺延到次日上班")
    void businessHourAfterWorkEnds() {
        // 2026-10-07 是周三，18:00 之后起算 4 小时 → 次日 13:00（9 点起 4 小时）
        FeRsvSlaPolicy policy = policy(0, 240, "1");
        LocalDateTime start = LocalDateTime.of(2026, 10, 7, 19, 0);
        SlaPolicyApplicationService.SlaDeadline deadline = service.resolveDeadline(1L, start, policy);
        assertEquals(LocalDateTime.of(2026, 10, 8, 13, 0), deadline.resolveDue());
    }

    @Test
    @DisplayName("工作时间口径：上班前起算提前到 9 点")
    void businessHourBeforeWorkStarts() {
        // 7:00 起算 2 小时 → 9:00 起算 2 小时 = 11:00
        FeRsvSlaPolicy policy = policy(0, 120, "1");
        LocalDateTime start = LocalDateTime.of(2026, 10, 7, 7, 0);
        SlaPolicyApplicationService.SlaDeadline deadline = service.resolveDeadline(1L, start, policy);
        assertEquals(LocalDateTime.of(2026, 10, 7, 11, 0), deadline.resolveDue());
    }

    @Test
    @DisplayName("工作时间口径：周五下午报的修跨过周末顺延到周一")
    void businessHourCrossesWeekend() {
        // 2026-10-09 是周五，16:00 起算 4 小时：
        // 16:00-18:00 剩 2 小时，周六周日不计时，周一 9:00 起补 2 小时 = 11:00
        FeRsvSlaPolicy policy = policy(0, 240, "1");
        LocalDateTime start = LocalDateTime.of(2026, 10, 9, 16, 0);
        SlaPolicyApplicationService.SlaDeadline deadline = service.resolveDeadline(1L, start, policy);
        assertEquals(LocalDateTime.of(2026, 10, 12, 11, 0), deadline.resolveDue());
    }

    @Test
    @DisplayName("工作时间口径：周六起算顺延到周一 9 点")
    void businessHourStartingOnSaturday() {
        FeRsvSlaPolicy policy = policy(0, 60, "1");
        LocalDateTime start = LocalDateTime.of(2026, 10, 10, 10, 0);
        SlaPolicyApplicationService.SlaDeadline deadline = service.resolveDeadline(1L, start, policy);
        // 周六 10:00 → 下一个工作日周一 9:00，再加 1 小时 = 10:00
        assertEquals(LocalDateTime.of(2026, 10, 12, 10, 0), deadline.resolveDue());
    }

    @Test
    @DisplayName("两个时钟都为 0 时视为未配置，返回 null")
    void bothClocksZeroReturnsNull() {
        assertNull(service.resolveDeadline(1L, LocalDateTime.now(), policy(0, 0, "0")));
    }

    @Test
    @DisplayName("只配一个时钟时另一个返回 null，不互相顶替")
    void onlyOneClockConfigured() {
        SlaPolicyApplicationService.SlaDeadline deadline =
                service.resolveDeadline(1L, LocalDateTime.now(), policy(60, 0, "0"));
        assertNotNull(deadline.firstResponseDue());
        assertNull(deadline.resolveDue());
    }

    // ===== 超时与预警判定 =====

    @Test
    @DisplayName("未到截止时间不算超时")
    void notBreachedBeforeDue() {
        SlaPolicyApplicationService.SlaDeadline deadline = service.resolveDeadline(1L,
                LocalDateTime.of(2026, 10, 7, 10, 0), policy(60, 240, "0"));
        SlaPolicyApplicationService.SlaStatus status = service.evaluate(
                deadline, LocalDateTime.of(2026, 10, 7, 10, 30), 0);
        assertFalse(status.breached());
        assertTrue(status.monitored());
        assertEquals(30 * 60, status.firstResponse().remainingSeconds());
    }

    @Test
    @DisplayName("过截止时间即超时")
    void breachedAfterDue() {
        SlaPolicyApplicationService.SlaDeadline deadline = service.resolveDeadline(1L,
                LocalDateTime.of(2026, 10, 7, 10, 0), policy(60, 240, "0"));
        SlaPolicyApplicationService.SlaStatus status = service.evaluate(
                deadline, LocalDateTime.of(2026, 10, 7, 11, 1), 0);
        assertTrue(status.breached());
        assertTrue(status.firstResponse().breached());
    }

    @Test
    @DisplayName("挂起时长顺延余量，不改写已落库的截止时间")
    void suspendExtendsRemaining() {
        SlaPolicyApplicationService.SlaDeadline deadline = service.resolveDeadline(1L,
                LocalDateTime.of(2026, 10, 7, 10, 0), policy(60, 240, "0"));
        // 恰好到截止时刻不算超时（还有 0 秒可用），这一点单独钉住
        assertFalse(service.evaluate(deadline, LocalDateTime.of(2026, 10, 7, 11, 0), 0).breached());
        // 晚一分钟才超时
        LocalDateTime now = LocalDateTime.of(2026, 10, 7, 11, 1);
        assertTrue(service.evaluate(deadline, now, 0).breached());
        // 挂起 30 分钟：余量 +1800 秒，还剩 29 分钟，不算超时
        SlaPolicyApplicationService.SlaStatus status = service.evaluate(deadline, now, 30);
        assertFalse(status.breached());
        assertEquals(29 * 60, status.firstResponse().remainingSeconds());
        // 截止时间本身未被改写，历史可复盘
        assertEquals(LocalDateTime.of(2026, 10, 7, 11, 0), deadline.firstResponseDue());
    }

    @Test
    @DisplayName("预警阈值：已过 80% 时长触发")
    void warnAtRatioBoundary() {
        FeRsvSlaPolicy policy = policy(0, 100, "0");
        policy.setWarnRatio(80);
        SlaPolicyApplicationService.SlaDeadline deadline =
                service.resolveDeadline(1L, LocalDateTime.of(2026, 10, 7, 10, 0), policy);
        // 100 分钟时限，已过 85 分钟 → 剩余 15 分钟 < 20%（= 100%-80%）→ 该预警
        assertTrue(service.evaluate(deadline, LocalDateTime.of(2026, 10, 7, 11, 25), 0).shouldWarn());
        // 已过 50 分钟 → 剩余 50 分钟 > 20%，未到阈值
        assertFalse(service.evaluate(deadline, LocalDateTime.of(2026, 10, 7, 10, 50), 0).shouldWarn());
    }

    @Test
    @DisplayName("阈值越界退回默认 80，不被当成 0 或 100")
    void abnormalWarnRatioFallsBack() {
        FeRsvSlaPolicy policy = policy(0, 100, "0");
        policy.setWarnRatio(0);
        SlaPolicyApplicationService.SlaDeadline deadline =
                service.resolveDeadline(1L, LocalDateTime.of(2026, 10, 7, 10, 0), policy);
        SlaPolicyApplicationService.SlaStatus status =
                service.evaluate(deadline, LocalDateTime.of(2026, 10, 7, 10, 50), 0);
        // 按 80% 算，已过 50 分钟（50% < 80%）不该预警。
        // 若阈值被当成 0，则刚开始就预警，等于阈值完全失效
        assertEquals(80, status.warnRatio());
        assertFalse(status.shouldWarn());
    }

    @Test
    @DisplayName("deadline 为 null 时判定为未纳入考核")
    void nullDeadlineUnmonitored() {
        SlaPolicyApplicationService.SlaStatus status = service.evaluate(null, LocalDateTime.now(), 0);
        assertFalse(status.monitored());
        assertFalse(status.breached());
        assertFalse(status.shouldWarn());
    }

    @Test
    @DisplayName("shouldWarn 与 warnAt 语义一致：同一时刻判定结果相符")
    void shouldWarnMatchesWarnAtMoment() {
        FeRsvSlaPolicy policy = policy(0, 100, "0");
        policy.setWarnRatio(80);
        LocalDateTime start = LocalDateTime.of(2026, 10, 7, 10, 0);
        SlaPolicyApplicationService.SlaDeadline deadline = service.resolveDeadline(1L, start, policy);
        LocalDateTime warnAt = service.warnAt(policy, 100, start);
        // 触发时刻当刻恰好压线，判定为该预警
        assertTrue(service.evaluate(deadline, warnAt, 0).shouldWarn());
        // 触发时刻前一分钟尚未压线（已过 79% < 80%）
        assertFalse(service.evaluate(deadline, warnAt.minusMinutes(1), 0).shouldWarn());
        // 触发时刻后一分钟已过线
        assertTrue(service.evaluate(deadline, warnAt.plusMinutes(1), 0).shouldWarn());
    }

    @Test
    @DisplayName("未配置的时钟不参与考核")
    void unconfiguredClockNotMonitored() {
        SlaPolicyApplicationService.SlaDeadline deadline = service.resolveDeadline(1L,
                LocalDateTime.of(2026, 10, 7, 10, 0), policy(60, 0, "0"));
        SlaPolicyApplicationService.SlaStatus status = service.evaluate(
                deadline, LocalDateTime.of(2026, 10, 7, 23, 0), 0);
        assertFalse(status.resolve().monitored());
        assertFalse(status.resolve().breached());
        assertTrue(status.firstResponse().breached());
    }

    // ===== 升级链解析 =====

    @Test
    @DisplayName("解析升级链 jsonb")
    void parseEscalations() {
        FeRsvSlaPolicy policy = policy(60, 240, "0");
        policy.setEscalateTo("[{\"role\":\"supervisor\",\"minutes\":30},{\"role\":\"manager\",\"minutes\":60}]");
        List<SlaPolicyApplicationService.EscalationStep> steps = service.parseEscalations(policy, false);
        assertEquals(2, steps.size());
        assertEquals("supervisor", steps.get(0).role());
        assertEquals(60, steps.get(1).minutes());
    }

    @Test
    @DisplayName("非法 JSON 按空处理，不抛异常")
    void malformedEscalationsIgnored() {
        FeRsvSlaPolicy policy = policy(60, 240, "0");
        policy.setEscalateTo("{不是数组");
        assertTrue(service.parseEscalations(policy, false).isEmpty());
    }

    @Test
    @DisplayName("缺 minutes 的元素被丢弃")
    void escalationWithoutMinutesDropped() {
        FeRsvSlaPolicy policy = policy(60, 240, "0");
        policy.setEscalateTo("[{\"role\":\"supervisor\"},{\"role\":\"manager\",\"minutes\":30}]");
        List<SlaPolicyApplicationService.EscalationStep> steps = service.parseEscalations(policy, false);
        assertEquals(1, steps.size());
        assertEquals("manager", steps.get(0).role());
    }

    @Test
    @DisplayName("warnAt 按阈值算触发时刻：阈值 80 即已过 80% 时预警")
    void warnAtCalculated() {
        FeRsvSlaPolicy policy = policy(0, 100, "0");
        policy.setWarnRatio(80);
        LocalDateTime start = LocalDateTime.of(2026, 10, 7, 10, 0);
        // 阈值 80% 的含义是「过了 80% 时长就预警」：
        // 100 分钟的 80% = 80 分钟 → 11:20 起该发预警
        assertEquals(LocalDateTime.of(2026, 10, 7, 11, 20), service.warnAt(policy, 100, start));
    }

    @Test
    @DisplayName("warnAt 未配置的时钟返回 null")
    void warnAtUnconfiguredClockNull() {
        FeRsvSlaPolicy policy = policy(0, 0, "0");
        assertNull(service.warnAt(policy, 0, LocalDateTime.now()));
        assertNull(service.warnAt(null, 100, LocalDateTime.now()));
    }

    @Test
    @DisplayName("warnAt 在工作日口径下按工作时段顺延")
    void warnAtBusinessHour() {
        FeRsvSlaPolicy policy = policy(0, 100, "1");
        policy.setWarnRatio(80);
        // 100 分钟的 80% = 80 分钟。从周一 9:00 起在工作时段内累加：
        // 当日 9:00-18:00 可用 540 分钟，80 分钟落在当日 → 10:20
        assertEquals(LocalDateTime.of(2026, 10, 7, 10, 20),
                service.warnAt(policy, 100, LocalDateTime.of(2026, 10, 7, 9, 0)));
    }

    private FeRsvSlaPolicy policy(int firstResponseMin, int resolveMin, String businessHourOnly) {
        FeRsvSlaPolicy policy = new FeRsvSlaPolicy();
        policy.setId(1L);
        policy.setCode("SLA_DEFAULT");
        policy.setFirstResponseMin(firstResponseMin);
        policy.setResolveMin(resolveMin);
        policy.setBusinessHourOnly(businessHourOnly);
        policy.setWarnRatio(80);
        policy.setStatus("0");
        policy.setDelFlag("0");
        return policy;
    }

    /** 仓储替身：按 id 存取，不关心持久化 */
    private class StubRepository implements FeRsvSlaPolicyRepository {

        @Override
        public FeRsvSlaPolicy resolveEffective(Long serviceId, String priority) {
            return stored;
        }

        @Override
        public FeRsvSlaPolicy selectById(Long id) {
            return stored;
        }

        @Override
        public List<FeRsvSlaPolicy> listByServiceId(Long serviceId) {
            return stored == null ? List.of() : List.of(stored);
        }

        @Override
        public com.baomidou.mybatisplus.core.metadata.IPage<FeRsvSlaPolicy> selectPage(
                com.baomidou.mybatisplus.core.metadata.IPage<FeRsvSlaPolicy> page,
                Long serviceId, String status, String keyword) {
            throw new UnsupportedOperationException("本测试不涉及分页");
        }

        @Override
        public Long insert(FeRsvSlaPolicy policy) {
            stored = policy;
            return policy.getId();
        }

        @Override
        public int update(FeRsvSlaPolicy policy) {
            stored = policy;
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            stored = null;
            return 1;
        }

        @Override
        public boolean existsByCode(String code, Long excludeId) {
            return stored != null && code.equals(stored.getCode())
                    && (excludeId == null || !excludeId.equals(stored.getId()));
        }
    }
}
