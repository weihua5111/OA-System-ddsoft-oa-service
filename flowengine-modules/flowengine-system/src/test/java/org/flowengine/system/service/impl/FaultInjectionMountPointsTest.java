package org.flowengine.system.service.impl;

import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.plugin.Invocation;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.config.FaultDbInterceptor;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.flowengine.system.mapper.SysOpsActionEventMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** GS-02 WP-6 挂载点：queue（D3OutboxDispatcher 暂停消费）与 db（FaultDbInterceptor 写操作延迟/失败）在关闭/未注入时必须 no-op。 */
@Tag("dev")
@Tag("local")
class FaultInjectionMountPointsTest {

    @Test
    void outboxDispatcherShouldBeUnchangedWhenQueueFaultNotActive() {
        SysEventOutboxMapper mapper = mock(SysEventOutboxMapper.class);
        D3OutboxDispatcher.D3OutboxSink sink = mock(D3OutboxDispatcher.D3OutboxSink.class);
        when(mapper.selectDueForDispatch(anyInt(), anyInt())).thenReturn(List.of());
        FaultInjectionService disabled = new FaultInjectionService((SysOpsActionEventMapper) null, false);
        D3OutboxDispatcher dispatcher = new D3OutboxDispatcher(mapper, sink);
        dispatcher.setFaultInjection(disabled);
        assertEquals(0, dispatcher.dispatchBatch(10));
        verify(mapper, times(1)).selectDueForDispatch(10, 5);
    }

    @Test
    void outboxDispatcherShouldPauseConsumptionWhileQueueFaultActiveAndResumeAfterDeactivate() {
        SysEventOutboxMapper mapper = mock(SysEventOutboxMapper.class);
        D3OutboxDispatcher.D3OutboxSink sink = mock(D3OutboxDispatcher.D3OutboxSink.class);
        when(mapper.selectDueForDispatch(anyInt(), anyInt())).thenReturn(List.of());
        FaultInjectionService fi = new FaultInjectionService((SysOpsActionEventMapper) null, true);
        D3OutboxDispatcher dispatcher = new D3OutboxDispatcher(mapper, sink);
        dispatcher.setFaultInjection(fi);

        fi.activate(FaultInjectionService.TYPE_QUEUE, Map.of(), 60);
        assertEquals(0, dispatcher.dispatchBatch(10));
        verifyNoInteractions(mapper, sink);
        verify(mapper, never()).markPublished(any(), any());

        fi.deactivate(FaultInjectionService.TYPE_QUEUE);
        assertEquals(0, dispatcher.dispatchBatch(10));
        verify(mapper, times(1)).selectDueForDispatch(10, 5);
    }

    @Test
    void outboxDispatcherShouldKeepDeliveringNewMessagesWhenFaultInjectionAbsent() {
        SysEventOutboxMapper mapper = mock(SysEventOutboxMapper.class);
        D3OutboxDispatcher.D3OutboxSink sink = mock(D3OutboxDispatcher.D3OutboxSink.class);
        SysEventOutbox e = new SysEventOutbox();
        e.setOutboxId(1L);
        when(mapper.selectDueForDispatch(anyInt(), anyInt())).thenReturn(List.of(e));
        D3OutboxDispatcher dispatcher = new D3OutboxDispatcher(mapper, sink);
        assertEquals(1, dispatcher.dispatchBatch(10));
        verify(sink).deliver(e);
        verify(mapper).markPublished(any(), any());
    }

    @Test
    void dbInterceptorShouldProceedUnchangedWhenDisabledOrNotInjected() throws Throwable {
        Executor executor = mock(Executor.class);
        MappedStatement ms = mappedStatement("org.flowengine.system.mapper.DemoMapper.insert");
        when(executor.update(any(MappedStatement.class), any())).thenReturn(1);
        Invocation invocation = invocation(executor, ms);

        FaultInjectionService disabled = new FaultInjectionService((SysOpsActionEventMapper) null, false);
        FaultDbInterceptor withDisabled = new FaultDbInterceptor(disabled);
        assertEquals(1, withDisabled.intercept(invocation));

        FaultInjectionService enabledNoFault = new FaultInjectionService((SysOpsActionEventMapper) null, true);
        FaultDbInterceptor withEnabled = new FaultDbInterceptor(enabledNoFault);
        assertEquals(1, withEnabled.intercept(invocation));
        verify(executor, times(2)).update(any(MappedStatement.class), any());
    }

    @Test
    void dbInterceptorShouldDelayAndFailClosedOnlyWhenDbFaultActive() throws Throwable {
        Executor executor = mock(Executor.class);
        MappedStatement ms = mappedStatement("org.flowengine.system.mapper.DemoMapper.insert");
        when(executor.update(any(MappedStatement.class), any())).thenReturn(1);
        Invocation invocation = invocation(executor, ms);
        FaultInjectionService fi = new FaultInjectionService((SysOpsActionEventMapper) null, true);
        FaultDbInterceptor interceptor = new FaultDbInterceptor(fi);

        fi.activate(FaultInjectionService.TYPE_DB, Map.of("delayMs", 80), 60);
        long start = System.nanoTime();
        assertEquals(1, interceptor.intercept(invocation));
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
        assertTrue(elapsedMs >= 60, "db 注入 delayMs 应作用于写操作: " + elapsedMs + "ms");

        fi.activate(FaultInjectionService.TYPE_DB, Map.of("failClosed", true), 60);
        RuntimeException ex = assertThrows(RuntimeException.class, () -> interceptor.intercept(invocation));
        assertTrue(ex.getMessage().contains("FAULT_INJECTED_DB_FAIL_CLOSED"));

        // 故障注入审计自身的写入不注入失败，保证可恢复/可审计
        Executor auditExecutor = mock(Executor.class);
        when(auditExecutor.update(any(MappedStatement.class), any())).thenReturn(1);
        Invocation auditInvocation = invocation(auditExecutor,
            mappedStatement("org.flowengine.system.mapper.SysOpsActionEventMapper.insert"));
        assertEquals(1, interceptor.intercept(auditInvocation));

        fi.deactivate(FaultInjectionService.TYPE_DB);
        assertEquals(1, interceptor.intercept(invocation));
    }

    @Test
    void dbInterceptorShouldReportRealDegradeObservationWhenFaultActive() throws Throwable {
        Executor executor = mock(Executor.class);
        MappedStatement ms = mappedStatement("org.flowengine.system.mapper.DemoMapper.insert");
        when(executor.update(any(MappedStatement.class), any())).thenReturn(1);
        Invocation invocation = invocation(executor, ms);
        FaultInjectionService fi = new FaultInjectionService((SysOpsActionEventMapper) null, true);
        FaultDbInterceptor interceptor = new FaultDbInterceptor(fi);

        fi.activate(FaultInjectionService.TYPE_DB, Map.of("delayMs", 10), 60);
        interceptor.intercept(invocation);
        Map<?, ?> delayView = (Map<?, ?>) ((Map<?, ?>) fi.status().get("faults")).get("db");
        assertEquals(Boolean.TRUE, delayView.get("degradeActivated"));
        assertEquals("db-write-delayed", delayView.get("degradePath"));

        fi.activate(FaultInjectionService.TYPE_DB, Map.of("failClosed", true), 60);
        assertThrows(RuntimeException.class, () -> interceptor.intercept(invocation));
        Map<?, ?> failView = (Map<?, ?>) ((Map<?, ?>) fi.status().get("faults")).get("db");
        assertEquals("db-write-fail-closed", failView.get("degradePath"));

        // 恢复后观测随状态一起清理
        fi.deactivate(FaultInjectionService.TYPE_DB);
        assertNull(((Map<?, ?>) ((Map<?, ?>) fi.status().get("faults")).get("db")).get("degradePath"));
    }

    private static Invocation invocation(Executor target, MappedStatement ms) throws Exception {
        Method m = Executor.class.getMethod("update", MappedStatement.class, Object.class);
        return new Invocation(target, m, new Object[]{ms, null});
    }

    private static MappedStatement mappedStatement(String id) {
        MappedStatement ms = mock(MappedStatement.class);
        when(ms.getId()).thenReturn(id);
        return ms;
    }
}
