package org.flowengine.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Map;
import org.flowengine.system.service.D3AvueConfigActionPort;
import org.flowengine.system.service.D3FormDesignActionPort;
import org.flowengine.system.service.D3FormFieldPermActionPort;
import org.flowengine.system.service.D3SuperFormInstanceActionPort;
import org.flowengine.system.service.D3WfAiOrchestrationActionPort;
import org.flowengine.system.service.D3WorkflowInstanceActionPort;
import org.flowengine.system.service.D3WorkflowModelActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;

/** D3 治理片 A 执行扩展：supports、参数归一化、默认值、HITL 动作白名单与委派。 */
@Tag("local")
class D3WorkflowSliceAActionExtensionTest {

    private final D3WorkflowModelActionPort workflowModel = mock(D3WorkflowModelActionPort.class);
    private final D3WorkflowInstanceActionPort workflowInstance = mock(D3WorkflowInstanceActionPort.class);
    private final D3WfAiOrchestrationActionPort wfAi = mock(D3WfAiOrchestrationActionPort.class);
    private final D3FormDesignActionPort formDesign = mock(D3FormDesignActionPort.class);
    private final D3FormFieldPermActionPort fieldPerm = mock(D3FormFieldPermActionPort.class);
    private final D3SuperFormInstanceActionPort superForm = mock(D3SuperFormInstanceActionPort.class);
    private final D3AvueConfigActionPort avueConfig = mock(D3AvueConfigActionPort.class);

    private static <T> ObjectProvider<T> provider(T target) {
        return new ObjectProvider<T>() {
            @Override
            public T getIfAvailable() {
                return target;
            }
        };
    }

    private D3WorkflowSliceAActionExtension extension() {
        return new D3WorkflowSliceAActionExtension(provider(workflowModel), provider(workflowInstance),
                provider(wfAi), provider(formDesign), provider(fieldPerm), provider(superForm), provider(avueConfig));
    }

    @Test
    void supportsAllFifteenContractCodesOnly() {
        D3WorkflowSliceAActionExtension ext = extension();
        for (String code : new String[]{"d30101.save", "d30101.publish", "d30102.start", "d30102.decide",
                "d30102.transfer", "d30103.save", "d30103.act", "d30201.save", "d30201.act",
                "d30202.save", "d30202.act", "d30301.save", "d30301.act", "d30401.save", "d30401.act"}) {
            assertTrue(ext.supports(code), code);
        }
        assertFalse(ext.supports("org.dept.create"));
        assertFalse(ext.supports(null));
        assertThrows(IllegalArgumentException.class, () -> ext.execute("unknown.code", Map.of(), "t1", 1L));
    }

    @Test
    void modelSaveDefaultsAiOriginatedAndPublishDefaultsHuman() {
        when(workflowModel.save(anyString(), anyString(), anyBoolean())).thenReturn(Map.of("id", 1));
        extension().execute("d30101.save", Map.of("modelJson", "{\"nodes\":[]}"), "t1", 1L);
        verify(workflowModel).save(eq("{\"nodes\":[]}"), anyString(), eq(true));

        extension().execute("d30101.publish", Map.of("id", "5"), "t1", 1L);
        verify(workflowModel).publish(5L, false);

        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("d30101.save", Map.of(), "t1", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("d30101.publish", Map.of(), "t1", 1L));
    }

    @Test
    void decideRoutesApproveByDefaultAndRejectExplicitly() {
        when(workflowInstance.approve(any(), any())).thenReturn(Map.of("ok", true));
        when(workflowInstance.reject(any(), any())).thenReturn(Map.of("ok", true));

        extension().execute("d30102.decide", Map.of("id", 12, "comment", "同意"), "t1", 1L);
        verify(workflowInstance).approve(12L, "同意");

        extension().execute("d30102.decide", Map.of("id", 13, "decision", "REJECT", "comment", "材料不全"), "t1", 1L);
        verify(workflowInstance).reject(13L, "材料不全");

        extension().execute("d30102.decide", Map.of("id", 14, "decision", "拒绝"), "t1", 1L);
        verify(workflowInstance).reject(14L, null);
    }

    @Test
    void startAssemblesSpecFromContractFields() {
        when(workflowInstance.start(any(), any())).thenReturn(Map.of("id", 21));

        extension().execute("d30102.start", Map.of(
                "instanceKey", "IK-1", "modelKey", "MK-1", "assignee", "8",
                "title", "请假审批", "nodesJson", "[]", "requestKey", "rk-start"), "t1", 1L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> spec = ArgumentCaptor.forClass(Map.class);
        verify(workflowInstance).start(spec.capture(), eq("rk-start"));
        assertEquals("IK-1", spec.getValue().get("instanceKey"));
        assertEquals("MK-1", spec.getValue().get("modelKey"));
        assertEquals(8L, spec.getValue().get("assignee"));
        assertEquals("请假审批", spec.getValue().get("title"));
        assertEquals("[]", spec.getValue().get("nodesJson"));
    }

    @Test
    void transferRequiresToUserId() {
        extension().execute("d30102.transfer", Map.of("id", "5", "toUserId", "9"), "t1", 1L);
        verify(workflowInstance).transfer(5L, 9L);
        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("d30102.transfer", Map.of("id", "5"), "t1", 1L));
    }

    @Test
    void sliceSaveSerializesPayloadAndDefaultsAiOriginated() {
        when(wfAi.save(anyString(), anyString(), anyString(), anyBoolean())).thenReturn(Map.of("id", 31));

        extension().execute("d30103.save", Map.of("bizKey", "WF-1", "payloadJson", Map.of("k", "v"),
                "requestKey", "rk-1"), "t1", 1L);

        verify(wfAi).save("WF-1", "{\"k\":\"v\"}", "rk-1", true);
        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("d30103.save", Map.of(), "t1", 1L));
    }

    @Test
    void sliceActEnforcesAllowedActionsAndDefaults() {
        when(wfAi.act(any(), anyString(), anyString())).thenReturn(Map.of("ok", true));
        when(formDesign.act(any(), anyString(), anyString())).thenReturn(Map.of("ok", true));
        when(fieldPerm.act(any(), anyString(), anyString())).thenReturn(Map.of("ok", true));
        when(superForm.act(any(), anyString(), anyString())).thenReturn(Map.of("ok", true));
        when(avueConfig.act(any(), anyString(), anyString())).thenReturn(Map.of("ok", true));

        extension().execute("d30103.act", Map.of("id", 1), "t1", 1L);
        verify(wfAi).act(1L, "publish", "{}");
        extension().execute("d30103.act", Map.of("id", 2, "action", "simulate"), "t1", 1L);
        verify(wfAi).act(2L, "simulate", "{}");
        extension().execute("d30201.act", Map.of("id", 3), "t1", 1L);
        verify(formDesign).act(3L, "publish", "{}");
        extension().execute("d30202.act", Map.of("id", 4), "t1", 1L);
        verify(fieldPerm).act(4L, "export", "{}");
        extension().execute("d30301.act", Map.of("id", 5), "t1", 1L);
        verify(superForm).act(5L, "collaborate", "{}");
        extension().execute("d30401.act", Map.of("id", 6), "t1", 1L);
        verify(avueConfig).act(6L, "migrate", "{}");
        extension().execute("d30401.act", Map.of("id", 7, "action", "rollback"), "t1", 1L);
        verify(avueConfig).act(7L, "rollback", "{}");

        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("d30103.act", Map.of("id", 8, "action", "delete"), "t1", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("d30201.act", Map.of("id", 9, "action", "simulate"), "t1", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("d30401.act", Map.of("id", 10, "action", "publish"), "t1", 1L));
    }

    @Test
    void sliceSavesAndArgumentEdgeCases() {
        when(formDesign.save(anyString(), anyString(), anyString(), anyBoolean())).thenReturn(Map.of("ok", 1));
        when(fieldPerm.save(anyString(), anyString(), anyString(), anyBoolean())).thenReturn(Map.of("ok", 1));
        when(superForm.save(anyString(), anyString(), anyString(), anyBoolean())).thenReturn(Map.of("ok", 1));
        when(avueConfig.save(anyString(), anyString(), anyString(), anyBoolean())).thenReturn(Map.of("ok", 1));

        D3WorkflowSliceAActionExtension ext = extension();
        ext.execute("d30201.save", Map.of("bizKey", "B1", "payloadJson", "{\"a\":1}", "requestKey", "rk-a"), "t1", 1L);
        verify(formDesign).save("B1", "{\"a\":1}", "rk-a", true);

        ext.execute("d30202.save", Map.of("bizKey", "B2", "payloadJson", "   ",
                "aiOriginated", "false", "requestKey", "   "), "t1", 1L);
        ArgumentCaptor<String> blankRk = ArgumentCaptor.forClass(String.class);
        verify(fieldPerm).save(eq("B2"), eq("{}"), blankRk.capture(), eq(false));
        assertFalse(blankRk.getValue().isBlank());

        ext.execute("d30301.save", Map.of("bizKey", "B3", "payloadJson", Map.of("k", "v"),
                "aiOriginated", false, "requestKey", "rk-c"), "t1", 1L);
        verify(superForm).save("B3", "{\"k\":\"v\"}", "rk-c", false);

        ext.execute("d30401.save", Map.of("bizKey", "B4", "aiOriginated", "true", "requestKey", "rk-d"), "t1", 1L);
        verify(avueConfig).save("B4", "{}", "rk-d", true);

        assertThrows(IllegalArgumentException.class, () -> ext.execute("d30101.save", null, "t1", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> ext.execute("d30101.save", Map.of("modelJson", "{}", "aiOriginated", 123), "t1", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> ext.execute("d30101.save", Map.of("modelJson", "{}", "aiOriginated", "maybe"), "t1", 1L));
        ext.execute("d30101.save", Map.of("modelJson", "{}", "aiOriginated", "  "), "t1", 1L);
        assertThrows(IllegalArgumentException.class,
                () -> ext.execute("d30101.publish", Map.of("id", "abc"), "t1", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> ext.execute("d30103.save", Map.of("bizKey", "B5", "payloadJson", new Object()), "t1", 1L));

        D3WorkflowSliceAActionExtension nullProviders = new D3WorkflowSliceAActionExtension(
                null, null, null, null, null, null, null);
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> nullProviders.execute("d30301.save", Map.of("bizKey", "B6"), "t1", 1L));
        assertTrue(ex.getMessage().contains("d30301.save"));
    }

    @Test
    void missingPortFailsFastWithoutTouchingOtherPorts() {
        D3WorkflowSliceAActionExtension noPorts = new D3WorkflowSliceAActionExtension(
                provider(null), provider(null), provider(null), provider(null),
                provider(null), provider(null), provider(null));
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> noPorts.execute("d30101.save", Map.of("modelJson", "{}"), "t1", 1L));
        assertTrue(ex.getMessage().contains("d30101.save"));
        verifyNoInteractions(workflowInstance);
    }
}
