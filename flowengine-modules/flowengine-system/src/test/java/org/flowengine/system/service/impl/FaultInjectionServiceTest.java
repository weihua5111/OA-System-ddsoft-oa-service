package org.flowengine.system.service.impl;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysOpsActionEvent;
import org.flowengine.system.mapper.SysOpsActionEventMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** GS-02 WP-6：故障注入状态机（默认关闭、激活/过期/恢复/状态、审计事件、无 Redis 时回退本地内存）。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FaultInjectionServiceTest {

    @Mock
    SysOpsActionEventMapper eventMapper;

    @Test
    void defaultDisabledShouldBeNoOpAndRejectActivate() {
        FaultInjectionService svc = new FaultInjectionService(eventMapper, false);
        assertFalse(svc.isEnabled());
        for (String type : FaultInjectionService.TYPES) {
            assertNull(svc.active(type), "关闭开关时 active 必须恒为 null: " + type);
        }
        ServiceException ex = assertThrows(ServiceException.class,
            () -> svc.activate(FaultInjectionService.TYPE_DB, Map.of("failClosed", true), 60));
        assertTrue(ex.getMessage().contains("FAULT_INJECTION_DISABLED"));
        Map<String, Object> status = svc.status();
        assertEquals(Boolean.FALSE, status.get("enabled"));
        assertEquals(List.of(), status.get("active"));
        verify(eventMapper, org.mockito.Mockito.never()).insert(org.mockito.ArgumentMatchers.any(SysOpsActionEvent.class));
    }

    @Test
    void activateStatusAndDeactivateShouldWorkWithAuditEvents() throws Exception {
        FaultInjectionService svc = new FaultInjectionService(eventMapper, true);
        assertTrue(svc.isEnabled());
        assertNull(svc.active(FaultInjectionService.TYPE_SLOW_MODEL));

        Map<String, Object> activated = svc.activate(FaultInjectionService.TYPE_SLOW_MODEL,
            Map.of("injectedLatencyMs", 500, "modelTimeoutMs", 300), 120);
        assertEquals("slow_model", activated.get("type"));
        assertEquals(Boolean.TRUE, activated.get("active"));
        assertEquals(Boolean.TRUE, ((Map<?, ?>) activated.get("params")).containsKey("injectedLatencyMs"));
        assertTrue(((Number) activated.get("remainingMs")).longValue() > 0);

        FaultInjectionService.ActiveFault fault = svc.active(FaultInjectionService.TYPE_SLOW_MODEL);
        assertNotNull(fault);
        assertEquals(500L, fault.longParam("injectedLatencyMs", 0L));
        assertEquals(300L, fault.longParam("modelTimeoutMs", 0L));
        assertNull(svc.active(FaultInjectionService.TYPE_DB), "未激活类型必须为 null");

        Map<String, Object> status = svc.status();
        assertEquals(Boolean.TRUE, status.get("enabled"));
        assertEquals(List.of("slow_model"), status.get("active"));
        Map<?, ?> faults = (Map<?, ?>) status.get("faults");
        assertEquals(Boolean.TRUE, ((Map<?, ?>) faults.get("slow_model")).get("active"));
        assertEquals(Boolean.FALSE, ((Map<?, ?>) faults.get("db")).get("active"));

        Map<String, Object> deactivated = svc.deactivate(FaultInjectionService.TYPE_SLOW_MODEL);
        assertEquals(Boolean.FALSE, deactivated.get("active"));
        assertEquals(Boolean.TRUE, deactivated.get("wasActive"));
        assertNull(svc.active(FaultInjectionService.TYPE_SLOW_MODEL));
        assertEquals(List.of(), svc.status().get("active"));

        ArgumentCaptor<SysOpsActionEvent> cap = ArgumentCaptor.forClass(SysOpsActionEvent.class);
        verify(eventMapper, times(2)).insert(cap.capture());
        SysOpsActionEvent activeEv = cap.getAllValues().get(0);
        assertEquals("fault.inject", activeEv.getAction());
        assertEquals("slow_model", activeEv.getTarget());
        assertEquals("ACTIVE", activeEv.getResult());
        assertTrue(activeEv.getDetail().contains("injectedLatencyMs"));
        SysOpsActionEvent recoverEv = cap.getAllValues().get(1);
        assertEquals("fault.inject", recoverEv.getAction());
        assertEquals("slow_model", recoverEv.getTarget());
        assertEquals("RECOVERED", recoverEv.getResult());
        assertNotNull(recoverEv.getOccurredAt());
    }

    @Test
    void injectedFaultShouldExpireAutomaticallyAfterTtl() throws Exception {
        FaultInjectionService svc = new FaultInjectionService(eventMapper, true);
        svc.activate(FaultInjectionService.TYPE_QUEUE, Map.of(), 1);
        assertNotNull(svc.active(FaultInjectionService.TYPE_QUEUE));
        Thread.sleep(1150L);
        assertNull(svc.active(FaultInjectionService.TYPE_QUEUE), "TTL 到期后应自动失效");
        assertEquals(List.of(), svc.status().get("active"));
    }

    @Test
    void redisInjectionShouldNotDependOnRedisBeingAvailable() {
        // 单测无 Spring/Redis 上下文：redis 注入的激活/查询/恢复必须仍可用（状态回退本地内存）
        FaultInjectionService svc = new FaultInjectionService(eventMapper, true);
        svc.activate(FaultInjectionService.TYPE_REDIS, Map.of("delayMs", 50), 60);
        FaultInjectionService.ActiveFault fault = svc.active(FaultInjectionService.TYPE_REDIS);
        assertNotNull(fault);
        assertEquals(50L, fault.longParam("delayMs", 0L));
        svc.deactivate(FaultInjectionService.TYPE_REDIS);
        assertNull(svc.active(FaultInjectionService.TYPE_REDIS));
        verify(eventMapper, atLeastOnce()).insert(org.mockito.ArgumentMatchers.any(SysOpsActionEvent.class));
    }

    @Test
    void invalidTypeShouldBeRejected() {
        FaultInjectionService svc = new FaultInjectionService(eventMapper, true);
        ServiceException ex = assertThrows(ServiceException.class, () -> svc.activate("unknown", Map.of(), 60));
        assertTrue(ex.getMessage().contains("FAULT_INJECTION_TYPE_INVALID"));
        assertThrows(ServiceException.class, () -> svc.deactivate("unknown"));
    }

    @Test
    void mountPointObservationsShouldBeExposedInStatusAndResetAfterRecovery() {
        FaultInjectionService svc = new FaultInjectionService(eventMapper, true);
        // 未激活时上报必须被忽略
        svc.recordObservation(FaultInjectionService.TYPE_QUEUE, "peakBacklogDuringFault", 99);
        assertNull(((Map<?, ?>) ((Map<?, ?>) svc.status().get("faults")).get("queue")).get("peakBacklogDuringFault"));

        svc.activate(FaultInjectionService.TYPE_QUEUE, Map.of(), 60);
        svc.recordObservation(FaultInjectionService.TYPE_QUEUE, "degradeActivated", true);
        svc.recordObservation(FaultInjectionService.TYPE_QUEUE, "degradePath", "outbox-paused");
        svc.recordObservation(FaultInjectionService.TYPE_QUEUE, "peakBacklogDuringFault", 5);
        svc.recordObservation(FaultInjectionService.TYPE_QUEUE, "peakBacklogDuringFault", 12);
        svc.recordObservation(FaultInjectionService.TYPE_QUEUE, "peakBacklogDuringFault", 7);
        Map<?, ?> view = (Map<?, ?>) ((Map<?, ?>) svc.status().get("faults")).get("queue");
        assertEquals(Boolean.TRUE, view.get("active"));
        assertEquals(Boolean.TRUE, view.get("degradeActivated"));
        assertEquals("outbox-paused", view.get("degradePath"));
        assertEquals(12L, ((Number) view.get("peakBacklogDuringFault")).longValue(), "数值观测应保留峰值");
        // 核心状态字段不被观测覆盖
        assertEquals("queue", view.get("type"));

        // 恢复后观测重置；重新激活不得残留旧观测
        svc.deactivate(FaultInjectionService.TYPE_QUEUE);
        svc.activate(FaultInjectionService.TYPE_QUEUE, Map.of(), 60);
        Map<?, ?> fresh = (Map<?, ?>) ((Map<?, ?>) svc.status().get("faults")).get("queue");
        assertNull(fresh.get("degradePath"));
        assertNull(fresh.get("peakBacklogDuringFault"));

        // 关闭开关时上报被忽略且不报错
        FaultInjectionService disabled = new FaultInjectionService((SysOpsActionEventMapper) null, false);
        disabled.recordObservation(FaultInjectionService.TYPE_QUEUE, "degradePath", "x");
        assertNull(((Map<?, ?>) ((Map<?, ?>) disabled.status().get("faults")).get("queue")).get("degradePath"));
    }

    @Test
    void auditWriteFailureMustNotBlockStateChange() {
        // null mapper 等价于审计不可用：激活/恢复仍应成功
        FaultInjectionService noAudit = new FaultInjectionService((SysOpsActionEventMapper) null, true);
        noAudit.activate(FaultInjectionService.TYPE_DB, Map.of("delayMs", 10), 60);
        assertNotNull(noAudit.active(FaultInjectionService.TYPE_DB));
        noAudit.deactivate(FaultInjectionService.TYPE_DB);
        assertNull(noAudit.active(FaultInjectionService.TYPE_DB));
    }
}
