package org.flowengine.system.scheduler;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.system.domain.SysReleasePlan;
import org.flowengine.system.mapper.SysReleasePlanMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.annotation.Scheduled;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 到期发布回滚调度：仅指标异常/显式请求回滚；未上报指标标 METRICS_MISSING；健康指标关闭窗口。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ReleaseRollbackSchedulerTest {
    @Mock SysReleasePlanMapper releaseMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final String BASE = "{\"errorRate\":0.01,\"successRate\":0.99}";

    private SysReleasePlan plan(long id, String status, LocalDateTime dueAt, String candidateMetrics) {
        SysReleasePlan p = new SysReleasePlan();
        p.setPlanId(id); p.setTenantId("000000"); p.setTargetType("MODEL");
        p.setBaselineVersion("1.0.0"); p.setCandidateVersion("1.0.1");
        p.setStatus(status); p.setBaselineMetrics(BASE); p.setCandidateMetrics(candidateMetrics);
        p.setAutoRollbackThreshold(new java.math.BigDecimal("0.1"));
        p.setRollbackDueAt(dueAt);
        return p;
    }

    @Test
    void sweepMethodShouldBeScheduled() throws Exception {
        Method m = ReleaseRollbackScheduler.class.getMethod("sweepExpiredReleases");
        assertNotNull(m.getAnnotation(Scheduled.class));
    }

    @Test
    void rollbackExpiredReleasesShouldRollbackOnlyAbnormalExplicitAndEscalateMissingMetrics() {
        LocalDateTime now = LocalDateTime.now();
        String reported = "\"_reportedAt\":\"" + now.minusMinutes(1) + "\"";
        SysReleasePlan abnormal = plan(1L, "GRAY", now.minusSeconds(10),
            "{\"errorRate\":0.5,\"successRate\":0.5," + reported + "}");
        SysReleasePlan explicit = plan(2L, "SHADOW", now.minusSeconds(1),
            "{\"errorRate\":0.01,\"successRate\":0.99,\"rollbackRequested\":true}");
        SysReleasePlan healthy = plan(3L, "GRAY", now.minusSeconds(1),
            "{\"errorRate\":0.02,\"successRate\":0.98," + reported + "}");
        SysReleasePlan missing = plan(4L, "GRAY", now.minusSeconds(1),
            "{\"errorRate\":0.01,\"successRate\":0.99}");
        SysReleasePlan future = plan(5L, "GRAY", now.plusMinutes(5),
            "{\"errorRate\":0.5,\"successRate\":0.5," + reported + "}");
        SysReleasePlan alreadyRolledBack = plan(6L, "ROLLED_BACK", now.minusMinutes(1),
            "{\"errorRate\":0.5,\"successRate\":0.5," + reported + "}");
        List<SysReleasePlan> rows = new ArrayList<>(List.of(abnormal, explicit, healthy, missing, future, alreadyRolledBack));
        AtomicInteger updates = new AtomicInteger();
        when(releaseMapper.selectList(any())).thenAnswer(inv -> new ArrayList<>(rows));
        when(releaseMapper.updateById(any(SysReleasePlan.class))).thenAnswer(inv -> {
            updates.incrementAndGet();
            return 1;
        });

        ReleaseRollbackScheduler scheduler = new ReleaseRollbackScheduler(releaseMapper, objectMapper);
        int first = scheduler.rollbackExpiredReleases();
        assertEquals(2, first);
        assertEquals("ROLLED_BACK", abnormal.getStatus());
        assertEquals(ReleaseRollbackScheduler.ROLLBACK_REASON, abnormal.getRolledBackReason());
        assertNotNull(abnormal.getUpdatedAt());
        assertEquals("ROLLED_BACK", explicit.getStatus());
        assertEquals(ReleaseRollbackScheduler.EXPLICIT_ROLLBACK_REASON, explicit.getRolledBackReason());
        // 健康指标：不回滚、保留 GRAY、关闭观察窗口
        assertEquals("GRAY", healthy.getStatus());
        assertNull(healthy.getRollbackDueAt());
        assertTrue(healthy.getCandidateMetrics().contains(ReleaseRollbackScheduler.WINDOW_EVALUATED_KEY));
        // 到期未上报指标：升级人工而不是静默回滚/放行
        assertEquals(ReleaseRollbackScheduler.METRICS_MISSING_STATUS, missing.getStatus());
        assertEquals(ReleaseRollbackScheduler.METRICS_MISSING_REASON, missing.getRolledBackReason());
        assertEquals("GRAY", future.getStatus());
        assertEquals("ROLLED_BACK", alreadyRolledBack.getStatus());
        assertEquals(4, updates.get());

        int second = scheduler.rollbackExpiredReleases();
        assertEquals(0, second);
        assertEquals(4, updates.get());
        verify(releaseMapper, times(4)).updateById(any(SysReleasePlan.class));
    }

    @Test
    void sweepExpiredReleasesShouldBeSafeWhenNothingDue() {
        when(releaseMapper.selectList(any())).thenReturn(List.of());
        ReleaseRollbackScheduler scheduler = new ReleaseRollbackScheduler(releaseMapper, objectMapper);
        int rolled = scheduler.rollbackExpiredReleases();
        assertEquals(0, rolled);
        verify(releaseMapper, times(0)).updateById(any(SysReleasePlan.class));
        assertTrue(true);
    }
}
