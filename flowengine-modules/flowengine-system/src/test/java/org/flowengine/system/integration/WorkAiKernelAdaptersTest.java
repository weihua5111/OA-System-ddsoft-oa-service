package org.flowengine.system.integration;

import org.flowengine.system.service.ContextEnvelopeActionPort;
import org.flowengine.system.service.EventBackboneActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D1 内核端口适配器：逐字委托，不降级、不旁路。 */
@Tag("dev")
@Tag("local")
class WorkAiKernelAdaptersTest {

    @Test
    void contextEnvelopeAdapterDelegatesToD1Kernel() {
        ContextEnvelopeActionPort delegate = mock(ContextEnvelopeActionPort.class);
        Map<String, Object> built = Map.of("contextId", 1L, "permissionFiltered", true);
        when(delegate.build("CollabTask", 42L, "capability:task.complete", 1200, "复盘", "agent"))
            .thenReturn(built);
        WorkAiContextEnvelopeAdapter adapter = new WorkAiContextEnvelopeAdapter(delegate);

        Map<String, Object> out = adapter.build("CollabTask", 42L, "capability:task.complete",
            1200, "复盘", "agent");

        assertEquals(built, out);
        verify(delegate).build("CollabTask", 42L, "capability:task.complete", 1200, "复盘", "agent");
    }

    @Test
    void eventBackboneAdapterDelegatesToRuntimePublish() {
        EventBackboneActionPort delegate = mock(EventBackboneActionPort.class);
        Map<String, Object> published = Map.of("outboxId", 9L, "status", "NEW");
        when(delegate.publishRuntime(eq("AiCapabilityWriteSucceeded"), eq("1.0.0"), eq("CollabTask"),
            eq("101"), eq(Map.of("capability", "task.complete")), eq("corr-1"))).thenReturn(published);
        WorkAiEventBackboneAdapter adapter = new WorkAiEventBackboneAdapter(delegate);

        Map<String, Object> out = adapter.publish("AiCapabilityWriteSucceeded", "1.0.0", "CollabTask",
            "101", Map.of("capability", "task.complete"), "corr-1");

        assertEquals(published, out);
        verify(delegate).publishRuntime("AiCapabilityWriteSucceeded", "1.0.0", "CollabTask", "101",
            Map.of("capability", "task.complete"), "corr-1");
    }
}
