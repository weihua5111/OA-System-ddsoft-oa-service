package org.flowengine.system.scheduler;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.system.domain.SysEvalRun;
import org.flowengine.system.mapper.SysEvalRunMapper;
import org.flowengine.system.service.impl.EvalOpsActionService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.annotation.Scheduled;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 到期失败样本 24h 回归调度：真实触发重跑 + 幂等。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class EvalFailureRegressionSchedulerTest {
    @Mock SysEvalRunMapper runMapper;
    @Mock EvalOpsActionService evalOps;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private EvalFailureRegressionScheduler scheduler() {
        return new EvalFailureRegressionScheduler(runMapper, evalOps, objectMapper);
    }

    private SysEvalRun run(long id, String failuresJson) {
        SysEvalRun r = new SysEvalRun();
        r.setRunId(id); r.setTenantId("000000"); r.setSuiteCode("s1");
        r.setTargetVersion("1.0.0"); r.setStatus("FAILED"); r.setFailuresJson(failuresJson);
        return r;
    }

    @Test
    void sweepMethodShouldBeScheduled() throws Exception {
        Method m = EvalFailureRegressionScheduler.class.getMethod("sweepOverdueFailures");
        assertNotNull(m.getAnnotation(Scheduled.class));
    }

    @Test
    void overdueOpenFailureShouldTriggerRegressionRunOnce() {
        LocalDateTime now = LocalDateTime.now();
        SysEvalRun source = run(5L, "[{\"caseId\":\"c1\",\"status\":\"OPEN\",\"dueAt\":\""
            + now.minusMinutes(1) + "\"}]");
        when(runMapper.selectList(any())).thenReturn(List.of(source));
        when(runMapper.selectCount(any())).thenReturn(0L);
        when(evalOps.runOverdueRegression(source)).thenReturn(Map.of("started", true, "runId", 9L));

        int started = scheduler().regressOverdueFailures();
        assertEquals(1, started);
        verify(evalOps).runOverdueRegression(source);
    }

    @Test
    void futureOrNonOpenFailureShouldNotTriggerRegression() {
        LocalDateTime now = LocalDateTime.now();
        SysEvalRun future = run(6L, "[{\"caseId\":\"c1\",\"status\":\"OPEN\",\"dueAt\":\""
            + now.plusHours(1) + "\"}]");
        SysEvalRun resolved = run(7L, "[{\"caseId\":\"c1\",\"status\":\"RESOLVED\",\"dueAt\":\""
            + now.minusMinutes(1) + "\"}]");
        when(runMapper.selectList(any())).thenReturn(List.of(future, resolved));

        int started = scheduler().regressOverdueFailures();
        assertEquals(0, started);
        verify(evalOps, never()).runOverdueRegression(any());
    }

    @Test
    void existingRegressionRunShouldBeIdempotent() {
        LocalDateTime now = LocalDateTime.now();
        SysEvalRun source = run(8L, "[{\"caseId\":\"c1\",\"status\":\"OPEN\",\"dueAt\":\""
            + now.minusMinutes(1) + "\"}]");
        when(runMapper.selectList(any())).thenReturn(List.of(source));
        when(runMapper.selectCount(any())).thenReturn(1L);

        int started = scheduler().regressOverdueFailures();
        assertEquals(0, started);
        verify(evalOps, never()).runOverdueRegression(any());
    }

    @Test
    void sweepShouldBeSafeWhenNoRuns() {
        when(runMapper.selectList(any())).thenReturn(List.of());
        assertEquals(0, scheduler().regressOverdueFailures());
    }
}
