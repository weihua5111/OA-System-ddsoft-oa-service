package org.flowengine.system.service.impl;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.web.handler.GlobalExceptionHandler;
import org.flowengine.system.controller.system.EvalOpsController;
import org.flowengine.system.service.EvalOpsActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** D1 并发/性能基线、故障注入隔离与异常脱敏验证。 */
@Tag("dev")
@Tag("local")
class D1ResilienceAndPerfTest {

    @Test
    void concurrentEvalOpsGateRequestsShouldSustainLoadWithinBudget() throws Exception {
        EvalOpsActionPort port = mock(EvalOpsActionPort.class);
        when(port.ciGate("MODEL", "1.0.0")).thenReturn(Map.of("allowed", true, "runId", 1));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new EvalOpsController(port))
            .setControllerAdvice(new GlobalExceptionHandler()).build();
        int threads = 8, perThread = 100;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Long> latencies = Collections.synchronizedList(new ArrayList<>());
        List<Future<Integer>> futures = new ArrayList<>();
        for (int t = 0; t < threads; t++) {
            futures.add(pool.submit(() -> {
                start.await();
                int ok = 0;
                for (int i = 0; i < perThread; i++) {
                    long t0 = System.nanoTime();
                    int status = mvc.perform(get("/evalops/gate").param("targetType", "MODEL").param("targetVersion", "1.0.0"))
                        .andReturn().getResponse().getStatus();
                    latencies.add(System.nanoTime() - t0);
                    if (status == 200) ok++;
                }
                return ok;
            }));
        }
        long begin = System.nanoTime();
        start.countDown();
        int totalOk = 0;
        for (Future<Integer> f : futures) totalOk += f.get(60, TimeUnit.SECONDS);
        long elapsedMs = (System.nanoTime() - begin) / 1_000_000;
        pool.shutdownNow();
        assertEquals(threads * perThread, totalOk, "all concurrent requests must succeed");
        long[] arr = latencies.stream().mapToLong(Long::longValue).sorted().toArray();
        long p50 = arr[(int) (arr.length * 0.50)] / 1_000, p95 = arr[(int) (arr.length * 0.95)] / 1_000, p99 = arr[(int) (arr.length * 0.99)] / 1_000;
        System.out.printf("D1_PERF http_concurrent requests=%d elapsedMs=%d rps=%.1f p50us=%d p95us=%d p99us=%d%n",
            totalOk, elapsedMs, totalOk * 1000.0 / Math.max(1, elapsedMs), p50, p95, p99);
        assertTrue(elapsedMs < 30_000, "concurrent HTTP elapsed too slow: " + elapsedMs + "ms");
        assertTrue(elapsedMs < 15_000, "concurrent HTTP throughput below baseline: " + elapsedMs + "ms");
    }

    @Test
    void embeddingThroughputShouldMeetBaselineAndBeStable() {
        KnowledgeActionService svc = new KnowledgeActionService(null, null, null);
        String text = "员工差旅报销标准超过五百元需提交部门负责人审批并保留发票原件";
        for (int i = 0; i < 200; i++) svc.embed(text); // warm-up
        int n = 5000;
        long[] lat = new long[n];
        long begin = System.nanoTime();
        for (int i = 0; i < n; i++) {
            long t0 = System.nanoTime();
            double[] v = svc.embed(text);
            lat[i] = System.nanoTime() - t0;
            assertEquals(KnowledgeActionService.EMBED_DIM, v.length);
        }
        long elapsedMs = (System.nanoTime() - begin) / 1_000_000;
        Arrays.sort(lat);
        long p99 = lat[(int) (n * 0.99)] / 1_000;
        System.out.printf("D1_PERF embedding calls=%d elapsedMs=%d opsPerSec=%.1f p99us=%d%n",
            n, elapsedMs, n * 1000.0 / Math.max(1, elapsedMs), p99);
        assertTrue(elapsedMs < 5_000, "embedding throughput too slow: " + elapsedMs + "ms");
        assertTrue(p99 < 10_000, "embedding p99 too high: " + p99 + "us");
    }

    @Test
    void faultInjectionShouldHideInternalDetailsAndKeepErrorEnvelope() throws Exception {
        EvalOpsActionPort port = mock(EvalOpsActionPort.class);
        when(port.registerSuite(any())).thenThrow(new ServiceException("[EVAL_OK]"));
        when(port.ciGate(any(), any())).thenThrow(new RuntimeException("PSQLException: password=topsecret host=10.0.0.9"));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new EvalOpsController(port))
            .setControllerAdvice(new GlobalExceptionHandler()).build();
        // 业务异常保留业务信息
        mvc.perform(post("/evalops/suites").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(500))
            .andExpect(jsonPath("$.msg").value(org.hamcrest.Matchers.containsString("EVAL_OK")));
        // 未知基础设施异常不得泄露 SQL/密码/主机
        String body = mvc.perform(get("/evalops/gate").param("targetType", "MODEL").param("targetVersion", "1.0.0"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(500))
            .andExpect(jsonPath("$.msg").value("系统处理异常，请联系管理员"))
            .andReturn().getResponse().getContentAsString();
        assertFalse(body.contains("topsecret"));
        assertFalse(body.contains("10.0.0.9"));
        assertFalse(body.contains("PSQLException"));
    }
}