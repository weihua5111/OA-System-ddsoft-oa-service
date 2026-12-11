package org.flowengine.form.application.form.service;

import org.flowengine.form.domain.model.aggregate.App;
import org.flowengine.form.domain.repository.AppClassifyRepository;
import org.flowengine.form.domain.repository.AppRecentlyUsedRepository;
import org.flowengine.form.domain.repository.AppRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Field;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 应用角标纯规则的行为锁定（重构前先绿）。
 *
 * <p>锁住「bussProcess + busFlowId 非空白」判定（三处同构）、角标缺省落零、
 * 长整型截断为 int、批量去重与远程失败兜底。判定收进 App 实体后本测试不改断言。
 *
 * <p>工作流远程调用用反射注入 mock HttpClient，不发起真实网络请求。
 */
@Tag("dev")
class AppApplicationServiceBadgeLockTest {

    private AppRepository appRepository;
    private HttpClient httpClient;
    private AppApplicationService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() throws Exception {
        appRepository = mock(AppRepository.class);
        httpClient = mock(HttpClient.class);
        service = new AppApplicationService(appRepository,
                mock(AppClassifyRepository.class), mock(AppRecentlyUsedRepository.class));
        Field f = AppApplicationService.class.getDeclaredField("httpClient");
        f.setAccessible(true);
        f.set(service, httpClient);
        // @Value 字段单测不注入会是 null，拼出的 URI 无 scheme 直接抛异常走兜底，
        // 这里给一个合法基地址让请求真正到达（被 mock 的）HttpClient
        Field urlField = AppApplicationService.class.getDeclaredField("workflowServiceUrl");
        urlField.setAccessible(true);
        urlField.set(service, "http://localhost:18080");
    }

    private App app(String id, String linkType, String busFlowId) {
        App app = new App();
        app.setId(id);
        app.setLinkType(linkType);
        app.setBusFlowId(busFlowId);
        return app;
    }

    @SuppressWarnings("unchecked")
    private void stubBadgeResponse(String json) throws Exception {
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn(json);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);
    }

    // ==================== findSubscriptAppList ====================

    @Test
    void 带角标列表_流程应用取待办数() throws Exception {
        when(appRepository.findByCondition(null, null, 1, null))
                .thenReturn(List.of(app("a1", "bussProcess", "flow001")));
        stubBadgeResponse("{\"code\":200,\"data\":{\"flow001\":5}}");

        Map<String, Object> result = service.findSubscriptAppList(null, null, null, null, null, "u1");

        List<Map<String, Object>> data = (List<Map<String, Object>>) result.get("data");
        assertEquals(5, data.get(0).get("num"));
        assertEquals(1, result.get("totalCount"));
    }

    @Test
    void 带角标列表_非流程应用恒零() throws Exception {
        when(appRepository.findByCondition(null, null, 1, null))
                .thenReturn(List.of(app("a1", "link", "flow001")));
        stubBadgeResponse("{\"code\":200,\"data\":{\"flow001\":5}}");

        Map<String, Object> result = service.findSubscriptAppList(null, null, null, null, null, "u1");

        List<Map<String, Object>> data = (List<Map<String, Object>>) result.get("data");
        assertEquals(0, data.get(0).get("num"));
    }

    @Test
    void 带角标列表_busFlowId纯空白_恒零() throws Exception {
        when(appRepository.findByCondition(null, null, 1, null))
                .thenReturn(List.of(app("a1", "bussProcess", "   ")));
        stubBadgeResponse("{\"code\":200,\"data\":{\"   \":5}}");

        Map<String, Object> result = service.findSubscriptAppList(null, null, null, null, null, "u1");

        List<Map<String, Object>> data = (List<Map<String, Object>>) result.get("data");
        assertEquals(0, data.get(0).get("num"));
        // 空白 busFlowId 不进批量查询，远程不应被调用
        verify(httpClient, never()).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    void 带角标列表_busFlowId为null_恒零() throws Exception {
        when(appRepository.findByCondition(null, null, 1, null))
                .thenReturn(List.of(app("a1", "bussProcess", null)));

        Map<String, Object> result = service.findSubscriptAppList(null, null, null, null, null, "u1");

        List<Map<String, Object>> data = (List<Map<String, Object>>) result.get("data");
        assertEquals(0, data.get(0).get("num"));
    }

    @Test
    void 带角标列表_角标缺失_回落零() throws Exception {
        when(appRepository.findByCondition(null, null, 1, null))
                .thenReturn(List.of(app("a1", "bussProcess", "flow999")));
        stubBadgeResponse("{\"code\":200,\"data\":{\"flow001\":5}}");

        Map<String, Object> result = service.findSubscriptAppList(null, null, null, null, null, "u1");

        List<Map<String, Object>> data = (List<Map<String, Object>>) result.get("data");
        assertEquals(0, data.get(0).get("num"));
    }

    @Test
    void 带角标列表_用户为空_不发起远程调用() throws Exception {
        when(appRepository.findByCondition(null, null, 1, null))
                .thenReturn(List.of(app("a1", "bussProcess", "flow001")));

        Map<String, Object> result = service.findSubscriptAppList(null, null, null, null, null, "");

        List<Map<String, Object>> data = (List<Map<String, Object>>) result.get("data");
        assertEquals(0, data.get(0).get("num"));
        verify(httpClient, never()).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void 带角标列表_远程失败_角标全零不抛() throws Exception {
        when(appRepository.findByCondition(null, null, 1, null))
                .thenReturn(List.of(app("a1", "bussProcess", "flow001")));
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new java.io.IOException("connection refused"));

        Map<String, Object> result = service.findSubscriptAppList(null, null, null, null, null, "u1");

        List<Map<String, Object>> data = (List<Map<String, Object>>) result.get("data");
        assertEquals(0, data.get(0).get("num"));
    }

    @Test
    void 带角标列表_只查显示状态1() {
        when(appRepository.findByCondition("名", "组", 1, "sortNo")).thenReturn(List.of());

        service.findSubscriptAppList(null, "名", "组", null, "sortNo", "u1");

        verify(appRepository).findByCondition("名", "组", 1, "sortNo");
    }

    // ==================== getBatchBadgeCount ====================

    @Test
    @SuppressWarnings("unchecked")
    void 批量角标_按逗号拆分并去重流程id() throws Exception {
        when(appRepository.findByIds(List.of("a1", "a2", "a3"))).thenReturn(List.of(
                app("a1", "bussProcess", "flow001"),
                app("a2", "bussProcess", "flow001"),
                app("a3", "link", "flow002")));
        stubBadgeResponse("{\"code\":200,\"data\":{\"flow001\":7}}");

        Map<String, Integer> result = service.getBatchBadgeCount("a1,a2,a3", "u1");

        assertEquals(7, result.get("a1"));
        assertEquals(7, result.get("a2"));
        assertEquals(0, result.get("a3"));
        ArgumentCaptor<HttpRequest> captor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).send(captor.capture(), any(HttpResponse.BodyHandler.class));
        String query = captor.getValue().uri().getQuery();
        assertEquals("procIds=flow001", query);
    }

    @Test
    void 批量角标_空白入参_返回空map() {
        assertTrue(service.getBatchBadgeCount("  ", "u1").isEmpty());
        assertTrue(service.getBatchBadgeCount(null, "u1").isEmpty());
    }

    @Test
    void 批量角标_未命中应用_记零() throws Exception {
        when(appRepository.findByIds(List.of("a1"))).thenReturn(List.of());

        Map<String, Integer> result = service.getBatchBadgeCount("a1", "u1");

        assertEquals(0, result.get("a1"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void 批量角标_长整型按intValue截断() throws Exception {
        when(appRepository.findByIds(List.of("a1"))).thenReturn(List.of(app("a1", "bussProcess", "flow001")));
        // 2^32 + 5，intValue() 截断后为 5（存量语义，逐字锁住）
        stubBadgeResponse("{\"code\":200,\"data\":{\"flow001\":4294967301}}");

        Map<String, Integer> result = service.getBatchBadgeCount("a1", "u1");

        assertEquals(5, result.get("a1"));
    }

    // ==================== findSubscriptAppListNoSubscript ====================

    @Test
    @SuppressWarnings("unchecked")
    void 无角标列表_全部置零() {
        when(appRepository.findByCondition(null, null, 1, null))
                .thenReturn(List.of(app("a1", "bussProcess", "flow001"), app("a2", "link", null)));

        Map<String, Object> result = service.findSubscriptAppListNoSubscript(null, null, null, null, null);

        List<Map<String, Object>> data = (List<Map<String, Object>>) result.get("data");
        assertEquals(0, data.get(0).get("num"));
        assertEquals(0, data.get(1).get("num"));
        assertEquals(2, result.get("totalCount"));
    }
}