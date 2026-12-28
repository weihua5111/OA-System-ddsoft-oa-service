package org.flowengine.studio.application.ai.dataproxy;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.application.ai.generation.StudioGenerationPagePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261227-chenweihua STUDIO-AI-12 WP2：受管 DataSource 后端代理应用服务单测。
 * static/mock 直接返回页面文档定义数据（不发网络请求）；action 仅白名单经 Action 网关委派；
 * 外链 URL/缺 Action/未知类型/非白名单 Action 一律拒绝；受治理写操作透传 HITL 回执。
 */
@Tag("local")
class StudioDataSourceProxyApplicationServiceTest {

    private static final String TENANT = "000000";
    private static final Long USER_ID = 1001L;
    private static final Long PAGE_ID = 11L;
    private static final Long PROJECT_ID = 7L;

    private StudioGenerationPagePort pagePort;
    private StudioDataSourceActionInvoker invoker;
    private StudioDataSourceProxyApplicationService service;

    @BeforeEach
    void setUp() {
        pagePort = mock(StudioGenerationPagePort.class);
        invoker = mock(StudioDataSourceActionInvoker.class);
        service = new StudioDataSourceProxyApplicationService(pagePort, invoker);
    }

    private void stubPage(String content) {
        when(pagePort.loadPage(TENANT, USER_ID, false, PAGE_ID))
                .thenReturn(Optional.of(new StudioGenerationPagePort.PageSnapshot(PAGE_ID, PROJECT_ID, 3, content)));
    }

    private Map<String, Object> resolve(String dataSourceId, String argsJson, String confirmCode, String requestKey) {
        return service.resolveOwned(TENANT, USER_ID, false, PAGE_ID, dataSourceId, argsJson, confirmCode, requestKey);
    }

    @Test
    void staticAndMockDataSourcesReturnDocumentDataWithoutGatewayCall() {
        stubPage("""
                {"nodes":[],
                 "dataSources":[
                   {"id":"ds_static","name":"状态选项","type":"static",
                    "staticData":[{"label":"待处理","value":"pending"}]},
                   {"id":"ds_mock","name":"订单模拟","type":"static",
                    "mock":[{"id":"o1","title":"订单1"}]},
                   {"id":"ds_mock_raw","name":"原始模拟","type":"mock","mock":{"total":2}}
                 ]}""");

        Map<String, Object> staticOut = resolve("ds_static", null, null, null);
        assertEquals("ds_static", staticOut.get("dataSourceId"));
        assertEquals("static", staticOut.get("type"));
        assertEquals("static", staticOut.get("kind"));
        assertEquals("OK", staticOut.get("status"));
        assertTrue(staticOut.get("data") instanceof List<?>);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> staticData = (List<Map<String, Object>>) staticOut.get("data");
        assertEquals(1, staticData.size());
        assertEquals("待处理", staticData.get(0).get("label"));

        Map<String, Object> mockOut = resolve("ds_mock", null, null, null);
        assertEquals("static", mockOut.get("type"));
        assertEquals("mock", mockOut.get("kind"));
        assertEquals("OK", mockOut.get("status"));
        assertTrue(mockOut.get("data") instanceof List<?>);

        Map<String, Object> rawMockOut = resolve("ds_mock_raw", null, null, null);
        assertEquals("mock", rawMockOut.get("kind"));
        assertEquals(2, ((Map<?, ?>) rawMockOut.get("data")).get("total"));

        verifyNoInteractions(invoker);
    }

    @Test
    @SuppressWarnings("unchecked")
    void actionDataSourceDelegatesToGatewayWithMergedArgsAndPrefixedRequestKey() {
        stubPage("""
                {"nodes":[],
                 "dataSources":[
                   {"id":"ds_orders","name":"订单列表","type":"http","method":"GET",
                    "params":{"action":"studio.page.list","args":"{\\"pageNum\\":1,\\"pageSize\\":10}"}}
                 ]}""");
        when(invoker.invoke(eq("studio.page.list"), anyMap(), anyString(), isNull()))
                .thenReturn(Map.of("status", "SUCCESS", "invocationId", "inv-1",
                        "result", Map.of("list", List.of(Map.of("id", "o1")), "total", 1)));

        Map<String, Object> out = resolve("ds_orders", "{\"pageNum\":2}", null, "rk-1");

        assertEquals("ds_orders", out.get("dataSourceId"));
        assertEquals("action", out.get("type"));
        assertEquals("action", out.get("kind"));
        assertEquals("studio.page.list", out.get("actionCode"));
        assertEquals("SUCCESS", out.get("status"));
        assertEquals("inv-1", out.get("invocationId"));
        assertTrue(out.get("data") instanceof Map<?, ?>);
        assertEquals(1, ((Map<?, ?>) out.get("data")).get("total"));

        ArgumentCaptor<Map<String, Object>> argsCaptor = ArgumentCaptor.forClass(Map.class);
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(invoker).invoke(eq("studio.page.list"), argsCaptor.capture(), keyCaptor.capture(), isNull());
        Map<String, Object> merged = argsCaptor.getValue();
        assertEquals(2, ((Number) merged.get("pageNum")).intValue(), "调用方 args 覆盖文档预置 args");
        assertEquals(10, ((Number) merged.get("pageSize")).intValue(), "文档预置 args 保留");
        assertEquals("studio-ds:1001:rk-1", keyCaptor.getValue());
    }

    @Test
    void longRequestKeyIsHashedWithinLimitAndBlankKeyGeneratesUuid() {
        stubPage("""
                {"nodes":[],
                 "dataSources":[{"id":"ds_orders","name":"订单列表","type":"http","method":"GET",
                   "params":{"action":"studio.page.list"}}]}""");
        when(invoker.invoke(eq("studio.page.list"), anyMap(), anyString(), isNull()))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of()));

        resolve("ds_orders", null, null, "x".repeat(200));
        resolve("ds_orders", null, null, null);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(invoker, org.mockito.Mockito.times(2))
                .invoke(eq("studio.page.list"), anyMap(), keyCaptor.capture(), isNull());
        String hashed = keyCaptor.getAllValues().get(0);
        assertTrue(hashed.startsWith("studio-ds:1001:"));
        assertTrue(hashed.length() <= 128, "超长幂等键必须哈希收敛到 128 字符内");
        String generated = keyCaptor.getAllValues().get(1);
        assertTrue(generated.startsWith("studio-ds:1001:"));
        assertTrue(generated.length() > "studio-ds:1001:".length());
    }

    @Test
    @SuppressWarnings("unchecked")
    void controlledWriteActionPassesHitlConfirmationReceiptThrough() {
        stubPage("""
                {"nodes":[],
                 "dataSources":[
                   {"id":"ds_save","name":"保存页面","type":"http","method":"GET",
                    "params":{"action":"studio.page.update"}}
                 ]}""");
        when(invoker.invoke(eq("studio.page.update"), anyMap(), anyString(), isNull()))
                .thenReturn(Map.of("status", "PENDING_CONFIRMATION", "hitlId", 77L,
                        "confirmCode", "HITL-xyz", "message", "需要人工确认"));
        when(invoker.invoke(eq("studio.page.update"), anyMap(), anyString(), eq("HITL-xyz")))
                .thenReturn(Map.of("status", "SUCCESS", "invocationId", "inv-2",
                        "result", Map.of("revision", 4)));

        Map<String, Object> pending = resolve("ds_save", null, null, "rk-pending");
        assertEquals("PENDING_CONFIRMATION", pending.get("status"));
        assertEquals(77L, pending.get("hitlId"));
        assertEquals("HITL-xyz", pending.get("confirmCode"));
        assertTrue(pending.get("data") == null, "未确认前不得伪造业务结果");
        verify(invoker).invoke(eq("studio.page.update"), anyMap(), anyString(), isNull());

        Map<String, Object> confirmed = resolve("ds_save", null, "HITL-xyz", "rk-confirmed");
        assertEquals("SUCCESS", confirmed.get("status"));
        assertEquals(4, ((Map<String, Object>) confirmed.get("data")).get("revision"));
        verify(invoker).invoke(eq("studio.page.update"), anyMap(), anyString(), eq("HITL-xyz"));
    }

    @Test
    void rejectsExternalUrlAndMissingActionAndUnknownType() {
        stubPage("""
                {"nodes":[],
                 "dataSources":[
                   {"id":"ds_url","name":"外链","type":"http","url":"https://evil.example.com/data",
                    "params":{"action":"studio.page.list"}},
                   {"id":"ds_only_url","name":"仅外链","type":"http","url":"https://evil.example.com/only"},
                   {"id":"ds_no_action","name":"无动作","type":"http","method":"GET"},
                   {"id":"ds_bad_action","name":"非白名单","type":"action","actionCode":"evil.action"},
                   {"id":"ds_ftp","name":"未知类型","type":"ftp"}
                 ]}""");

        ServiceException urlEx = assertThrows(ServiceException.class,
                () -> resolve("ds_url", null, null, null));
        assertTrue(urlEx.getMessage().contains("DATASOURCE_FETCH_FORBIDDEN"), urlEx.getMessage());

        ServiceException onlyUrlEx = assertThrows(ServiceException.class,
                () -> resolve("ds_only_url", null, null, null));
        assertTrue(onlyUrlEx.getMessage().contains("DATASOURCE_FETCH_FORBIDDEN"), onlyUrlEx.getMessage());

        ServiceException noActionEx = assertThrows(ServiceException.class,
                () -> resolve("ds_no_action", null, null, null));
        assertTrue(noActionEx.getMessage().contains("DATASOURCE_FETCH_FORBIDDEN"), noActionEx.getMessage());

        ServiceException badActionEx = assertThrows(ServiceException.class,
                () -> resolve("ds_bad_action", null, null, null));
        assertTrue(badActionEx.getMessage().contains("DATASOURCE_ACTION_FORBIDDEN"), badActionEx.getMessage());

        ServiceException unknownTypeEx = assertThrows(ServiceException.class,
                () -> resolve("ds_ftp", null, null, null));
        assertTrue(unknownTypeEx.getMessage().contains("不支持的数据源类型"), unknownTypeEx.getMessage());

        verifyNoInteractions(invoker);
    }

    @Test
    void rejectsMissingPageUndeclaredDataSourceAndInvalidParams() {
        stubPage("{\"nodes\":[],\"dataSources\":[]}");

        ServiceException missingDs = assertThrows(ServiceException.class,
                () -> resolve("ghost", null, null, null));
        assertTrue(missingDs.getMessage().contains("数据源不存在"), missingDs.getMessage());

        assertThrows(ServiceException.class,
                () -> service.resolveOwned(TENANT, USER_ID, false, null, "ds", null, null, null));
        assertThrows(ServiceException.class,
                () -> service.resolveOwned(TENANT, USER_ID, false, PAGE_ID, "  ", null, null, null));
        assertThrows(ServiceException.class,
                () -> service.resolveOwned(TENANT, null, false, PAGE_ID, "ds", null, null, null));

        when(pagePort.loadPage(TENANT, USER_ID, false, 99L)).thenReturn(Optional.empty());
        ServiceException missingPage = assertThrows(ServiceException.class,
                () -> service.resolveOwned(TENANT, USER_ID, false, 99L, "ds", null, null, null));
        assertTrue(missingPage.getMessage().contains("页面不存在或无权访问"), missingPage.getMessage());

        when(pagePort.loadPage(TENANT, USER_ID, false, 98L)).thenThrow(new RuntimeException("db down"));
        ServiceException loadFailed = assertThrows(ServiceException.class,
                () -> service.resolveOwned(TENANT, USER_ID, false, 98L, "ds", null, null, null));
        assertTrue(loadFailed.getMessage().contains("页面不存在或无权访问"), loadFailed.getMessage());

        verifyNoInteractions(invoker);
    }

    @Test
    void malformedArgsJsonIsRejectedBeforeGatewayInvocation() {
        stubPage("""
                {"nodes":[],
                 "dataSources":[{"id":"ds_orders","name":"订单列表","type":"http","method":"GET",
                   "params":{"action":"studio.page.list"}}]}""");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> resolve("ds_orders", "not-json", null, null));
        assertTrue(ex.getMessage().contains("args"), ex.getMessage());
        ServiceException listEx = assertThrows(ServiceException.class,
                () -> resolve("ds_orders", "[1,2]", null, null));
        assertTrue(listEx.getMessage().contains("args"), listEx.getMessage());
        verifyNoInteractions(invoker);
    }

    @Test
    void nullGatewayOutcomeReturnsFailedStatus() {
        stubPage("""
                {"nodes":[],
                 "dataSources":[{"id":"ds_orders","name":"订单列表","type":"http","method":"GET",
                   "params":{"action":"studio.page.list"}}]}""");
        Map<String, Object> args = new LinkedHashMap<>();
        when(invoker.invoke(eq("studio.page.list"), anyMap(), anyString(), isNull())).thenReturn(null);

        Map<String, Object> out = resolve("ds_orders", null, null, "rk-null");
        assertEquals("FAILED", out.get("status"));
        assertNull(out.get("data"));
        assertTrue(String.valueOf(out.get("message")).contains("无返回结果"));
    }
}
