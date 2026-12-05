package org.flowengine.workflow.application.workflow.service;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workflow.application.workflow.dto.LedgerDataQueryDTO;
import org.flowengine.workflow.domain.model.definition.FlowLedgerConfig;
import org.flowengine.workflow.domain.repository.FlowLedgerConfigRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.net.SocketTimeoutException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * {@link FlowLedgerDataService} 走 API 数据源时的远程调用行为测试。
 *
 * <p><b>被测行为</b>：{@code queryLedgerData} 在 {@code dataSourceType == 2} 时调用远端 HTTP 取数，
 * 其契约有两条，都必须锁住：
 * <ol>
 *   <li><b>必须显式设超时</b>：规范 §3.4 / §4.5「所有远程调用必须显式设超时，禁止用默认无限等待」。
 *       改造前用的是 hutool 单参版 {@code HttpUtil.get(url)}，连接与读取都走默认无限等待，
 *       下游不响应时会一直挂住线程。本测试用静态 mock 断言 {@code timeout(...)} 被调用。</li>
 *   <li><b>失败必须降级而非抛出</b>：{@code queryByApi} 内部 catch 住异常后返回空 list，
 *       调用方据此拿到 0 条数据而不是 500。这是改造前就有的语义，T2 只加超时、不得改变它。</li>
 * </ol>
 *
 * <p>说明：这里 mock 的是<b>第三方静态 HTTP 门面</b>（{@code HttpRequest.get}），不是被测类自身逻辑——
 * {@code queryByApi} 的分派、JSON 解析、降级返回全部走真实代码，不是假绿。
 *
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("FlowLedgerDataService API 数据源远程调用测试")
@Tag("dev")
@Tag("local")
class FlowLedgerDataServiceQueryTest {

    private static final String LEDGER_URL = "procId=proc-1";

    /**
     * 期望的显式超时毫秒数。取值依据：规范 §3.4「远程调用必须显式设超时」。
     * 5s 是仓内 {@code DataOperationApplicationService} 同类调用的量级，
     * 既能容纳下游正常响应，又不会让虚拟线程被无限期挂住。
     */
    private static final int EXPLICIT_TIMEOUT_MS = 5000;

    @Mock
    private FlowLedgerConfigRepository configRepository;

    @Mock
    private FlowLedgerConfig config;

    /**
     * 用真实 ObjectMapper 注入，避免把 JSON 解析也 mock 掉。
     * {@code FlowLedgerDataService} 的 {@code @RequiredArgsConstructor} 要求该字段非空，
     * 列配置解析与 API 响应解析都走它。
     */
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private FlowLedgerDataService service;

    private LedgerDataQueryDTO apiQuery() {
        LedgerDataQueryDTO query = new LedgerDataQueryDTO();
        query.setLedgerUrl(LEDGER_URL);
        query.setUserId("user-1");
        return query;
    }

    private void givenApiDataSource() {
        when(config.getDataSourceType()).thenReturn(2);
        // SEC-29-02 后实现先过 SsrfGuard：用公网 IP 字面量（TEST-NET-3），不依赖 DNS——
        // 部分环境的 DNS 会把域名解析到 127.0.0.1，被守卫正确拦截，测试假红（环境耦合）
        when(config.getDataSource()).thenReturn("http://203.0.113.10/api/data");
        when(config.getFieldMapping()).thenReturn(null);
        // 2026-10-16：台账配置按 (flow_id, proc_version) 隔离后，运行时不再固定取 V1，
        // 改为 findByFlowIdList 取该流程下 proc_version 最大的一行，故桩也随之调整。
        when(configRepository.findByFlowIdList("proc-1")).thenReturn(List.of(config));
    }

    /** SEC-29-02 后的响应契约：状态码 2xx + bodyStream 有界读取。 */
    private void givenOkResponse(HttpRequest fakeRequest, HttpResponse fakeResponse, String body) {
        when(fakeRequest.timeout(org.mockito.ArgumentMatchers.anyInt())).thenReturn(fakeRequest);
        when(fakeRequest.setFollowRedirects(false)).thenReturn(fakeRequest);
        when(fakeRequest.execute()).thenReturn(fakeResponse);
        when(fakeResponse.getStatus()).thenReturn(200);
        when(fakeResponse.bodyStream()).thenReturn(
                new java.io.ByteArrayInputStream(body.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    @Test
    @DisplayName("远程调用必须显式设置有限超时（禁止沿用 hutool 的 -1 无限等待默认值）")
    void should_set_explicit_timeout_on_remote_call() {
        givenApiDataSource();

        HttpRequest fakeRequest = mock(HttpRequest.class);
        HttpResponse fakeResponse = mock(HttpResponse.class);
        givenOkResponse(fakeRequest, fakeResponse, "{\"list\":[{\"a\":1}]}");

        try (MockedStatic<HttpRequest> http = mockStatic(HttpRequest.class)) {
            http.when(() -> HttpRequest.get(anyString())).thenReturn(fakeRequest);

            var dto = service.queryLedgerData(apiQuery());

            assertThat(dto).isNotNull();
            // 必须断言"具体的有限值"，不能只断言 timeout(anyInt()) 被调用：
            // hutool 的 HttpUtil.get(url) 内部本就会调用 .timeout(HttpGlobalConfig.getTimeout())，
            // 而该全局默认值是 -1（= 不设超时、无限等待）。用 anyInt() 断言会让改造前的代码也通过，
            // 属于假绿；只有钉死具体毫秒数才能真正区分"显式超时"与"默认无限等待"。
            org.mockito.Mockito.verify(fakeRequest)
                    .timeout(FlowLedgerDataServiceQueryTest.EXPLICIT_TIMEOUT_MS);
        }
    }

    @Test
    @DisplayName("正常响应：list 字段被解析成数据行")
    void should_parse_list_field_from_response() {
        givenApiDataSource();

        HttpRequest fakeRequest = mock(HttpRequest.class);
        HttpResponse fakeResponse = mock(HttpResponse.class);
        givenOkResponse(fakeRequest, fakeResponse, "{\"list\":[{\"a\":1},{\"a\":2}]}");

        try (MockedStatic<HttpRequest> http = mockStatic(HttpRequest.class)) {
            http.when(() -> HttpRequest.get(anyString())).thenReturn(fakeRequest);

            var dto = service.queryLedgerData(apiQuery());

            assertThat(dto.getTotal()).isEqualTo(2L);
            assertThat(dto.getList()).hasSize(2);
        }
    }

    @Test
    @DisplayName("远程调用超时/异常：降级返回空数据，不向上抛")
    void should_degrade_to_empty_when_remote_call_fails() {
        givenApiDataSource();

        HttpRequest fakeRequest = mock(HttpRequest.class);
        when(fakeRequest.timeout(org.mockito.ArgumentMatchers.anyInt())).thenReturn(fakeRequest);
        when(fakeRequest.setFollowRedirects(false)).thenReturn(fakeRequest);
        when(fakeRequest.execute()).thenThrow(new RuntimeException(new SocketTimeoutException("read timed out")));

        try (MockedStatic<HttpRequest> http = mockStatic(HttpRequest.class)) {
            http.when(() -> HttpRequest.get(anyString())).thenReturn(fakeRequest);

            var dto = service.queryLedgerData(apiQuery());

            assertThat(dto).isNotNull();
            assertThat(dto.getTotal()).isZero();
            assertThat(dto.getList()).isEmpty();
        }
    }
}
