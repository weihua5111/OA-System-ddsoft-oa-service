package org.flowengine.workai.infrastructure.capability.handlers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 流程运行层读能力真实 PostgreSQL 并发压测冒烟（N-14 性能压测冒烟证据，能力层）：
 * - 能力层直连 JDBC（WaCapabilityHandler），不经 HTTP 8083（8883/8083 未启动）；
 * - 探针数据以提交方式写入（多连接并发可见），finally 清理并核对零残留；
 * - 8 线程各 200 次共 1600 次调用，逐次 nanoTime 采样延迟。
 * 凭据仅来自环境变量 / 系统属性，缺失时整类跳过（不硬编码、不落盘）。
 */
@Tag("integration")
@Tag("local")
class WorkflowRuntimePerfSmokeTest {

    private static final String JDBC = setting("d3.it.jdbc", "D3_IT_JDBC",
            "jdbc:postgresql://127.0.0.1:5432/postgres");
    private static final String USER = setting("d3.it.user", "D3_IT_USER", "postgres");
    private static final String PWD = setting("d3.it.password", "D3_IT_PASSWORD", null);
    private static final ObjectMapper OM = new ObjectMapper();
    private static HikariDataSource ds;
    private static NamedParameterJdbcTemplate jdbc;

    private static final int THREADS = 8;
    private static final int CALLS_PER_THREAD = 200;
    private static final int TOTAL_CALLS = THREADS * CALLS_PER_THREAD;
    private static final int WARMUP_PER_CAPABILITY = 10;
    private static final String PROBE_GLOBAL_PREFIX = "IT-WF-PERF-";

    private static String setting(String property, String env, String fallback) {
        String value = System.getProperty(property);
        if (value == null || value.isBlank()) {
            value = System.getenv(env);
        }
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value;
    }

    @BeforeAll
    static void init() {
        assumeTrue(PWD != null, "workflow runtime perf smoke test skipped: set D3_IT_PASSWORD");
        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl(JDBC);
        cfg.setUsername(USER);
        cfg.setPassword(PWD);
        cfg.setPoolName("d3-wf-perf-smoke");
        cfg.setMaximumPoolSize(THREADS);
        cfg.setMinimumIdle(THREADS);
        cfg.setConnectionTimeout(10_000L);
        ds = new HikariDataSource(cfg);
        jdbc = new NamedParameterJdbcTemplate(ds);
    }

    @AfterAll
    static void close() {
        if (jdbc != null) {
            try {
                jdbc.update("DELETE FROM fe_wf_task WHERE task_id LIKE :p",
                        new MapSqlParameterSource("p", PROBE_GLOBAL_PREFIX + "%"));
                jdbc.update("DELETE FROM fe_wf_inst_step WHERE inst_id LIKE :p",
                        new MapSqlParameterSource("p", PROBE_GLOBAL_PREFIX + "%"));
                jdbc.update("DELETE FROM fe_wf_opinion WHERE inst_id LIKE :p",
                        new MapSqlParameterSource("p", PROBE_GLOBAL_PREFIX + "%"));
                jdbc.update("DELETE FROM fe_wf_inst_info WHERE inst_id LIKE :p",
                        new MapSqlParameterSource("p", PROBE_GLOBAL_PREFIX + "%"));
            } catch (Exception ignored) {
                // 兜底清理；主清理与零残留核对在测试 finally 中完成
            }
        }
        if (ds != null) {
            try {
                ds.close();
            } catch (Exception ignored) {
                // 关闭连接池失败不影响测试结论
            }
        }
    }

    private static CapabilityContext ctx(long userId) {
        return new CapabilityContext("000000", userId, 10L, false, "127.0.0.1", null, null, null);
    }

    private static double round3(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }

    private static long countPrefix(String table, String column, String prefix) {
        Long n = jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE " + column + " LIKE :p",
                new MapSqlParameterSource("p", prefix + "%"), Long.class);
        return n == null ? 0L : n;
    }

    private static long countAll(String table) {
        Long n = jdbc.queryForObject("SELECT count(*) FROM " + table, new MapSqlParameterSource(), Long.class);
        return n == null ? 0L : n;
    }

    private static void writeReport(String name, Map<String, Object> data) {
        String dir = System.getenv("D3_WF_REPORT_DIR");
        if (dir == null || dir.isBlank()) {
            return;
        }
        try {
            Path target = Paths.get(dir);
            Files.createDirectories(target);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("test", name);
            body.put("recordedAt", LocalDateTime.now().toString());
            body.put("method", "真实 PostgreSQL 能力层并发压测冒烟：能力层直连 JDBC，不经 HTTP 8083（8883/8083 未启动）；"
                    + "提交探针数据以支持多连接并发，finally 清理并核对零残留；经 WaCapabilityHandler 而非 HTTP 层；"
                    + "数据源为 HikariCP 连接池（maximumPoolSize=8，与压测并发一致）连真实 PostgreSQL 容器实例"
                    + "（无池的 DriverManagerDataSource 在 8 线程连接风暴下经 Docker 端口转发偶发取连失败，故改用池）");
            body.putAll(data);
            Files.writeString(target.resolve(name + ".json"),
                    OM.writerWithDefaultPrettyPrinter().writeValueAsString(body), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("write report failed: " + e.getMessage(), e);
        }
    }

    private static void insertTask(String taskId, String taskName, String instId, String assignee, int status,
                                   LocalDateTime createTime, LocalDateTime endTime) {
        jdbc.update("INSERT INTO fe_wf_task (task_id, task_name, proc_inst_id, assignee, status, business_type, "
                        + "business_key, create_time, end_time, del_flag, tenant_id) VALUES (:taskId, :taskName, :instId, :assignee, "
                        + ":status, 'leave', :bizKey, :createTime, :endTime, 0, 0)",
                new MapSqlParameterSource("taskId", taskId).addValue("taskName", taskName)
                        .addValue("instId", instId).addValue("assignee", assignee).addValue("status", status)
                        .addValue("bizKey", "BK-IT-PERF").addValue("createTime", Timestamp.valueOf(createTime))
                        .addValue("endTime", endTime == null ? null : Timestamp.valueOf(endTime)));
    }

    @Test
    @SuppressWarnings("unchecked")
    void workflowReadCapabilitiesPerfSmokeOnRealPostgres() throws Exception {
        String runId = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String prefix = PROBE_GLOBAL_PREFIX + runId;
        String instId = prefix + "-I1";
        String todoTask1 = prefix + "-T-TODO-1";
        String doneTask1 = prefix + "-T-DONE-1";
        CapabilityContext ctx101 = ctx(101L);
        CapabilityContext ctx202 = ctx(202L);

        WaCapabilityHandler initiated = new OaWorkflowCapabilities().workflowInitiatedList(jdbc);
        WaCapabilityHandler detail = new OaWorkflowCapabilities().workflowInstDetail(jdbc);
        WaCapabilityHandler todo = new WorkflowTodoCapability(jdbc);
        WaCapabilityHandler done = new WorkflowDoneCapability(jdbc);

        List<Double> latencies = Collections.synchronizedList(new ArrayList<>(TOTAL_CALLS));
        List<String> errors = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger errorCount = new AtomicInteger();
        AtomicInteger callsDone = new AtomicInteger();
        Map<String, Long> residueCounts = new LinkedHashMap<>();
        Map<String, Object> seedRows = new LinkedHashMap<>();
        Map<String, Object> tableTotals = new LinkedHashMap<>();
        boolean zeroResidue = false;
        boolean perfDone = false;
        long durationNanos = 0L;

        long tSeed = System.nanoTime();
        try {
            // ---------- 1) 提交探针数据（不能包在回滚事务里：多连接并发需可见） ----------
            LocalDateTime now = LocalDateTime.now();
            jdbc.update("INSERT INTO fe_wf_inst_info (inst_id, name, process_name, sn, starter, status, "
                            + "current_step_name, start_time, business_type, business_key, tenant_id, del_flag, delete_status) "
                            + "VALUES (:instId, :name, :procName, :sn, :starter, :status, :currentStep, :startTime, "
                            + ":bizType, :bizKey, 0, 0, 0)",
                    new MapSqlParameterSource("instId", instId).addValue("name", "IT性能压测流程-" + runId)
                            .addValue("procName", "请假审批").addValue("sn", "SN-IT-PERF-" + runId)
                            .addValue("starter", "101").addValue("status", 2)
                            .addValue("currentStep", "部门审批").addValue("startTime", Timestamp.valueOf(now))
                            .addValue("bizType", "leave").addValue("bizKey", "BK-IT-PERF-" + runId));
            int seedTasks = 0;
            for (int i = 1; i <= 3; i++) {
                insertTask(prefix + "-T-TODO-" + i, "IT待办-" + i + "-" + runId, instId, "101", 0, now, null);
                seedTasks++;
            }
            for (int i = 1; i <= 3; i++) {
                insertTask(prefix + "-T-DONE-" + i, "IT已办-" + i + "-" + runId, instId, "101", 2,
                        now.minusMinutes(5), now);
                seedTasks++;
            }
            for (int i = 1; i <= 2; i++) {
                insertTask(prefix + "-T-OTHER-TODO-" + i, "IT他人待办-" + i + "-" + runId, instId, "202", 0, now, null);
                seedTasks++;
            }
            for (int i = 1; i <= 2; i++) {
                insertTask(prefix + "-T-OTHER-DONE-" + i, "IT他人已办-" + i + "-" + runId, instId, "202", 2,
                        now.minusMinutes(5), now);
                seedTasks++;
            }
            jdbc.update("INSERT INTO fe_wf_inst_step (step_instance_id, inst_id, step_name, sort_no, receive_time, "
                            + "deal_time, deal_user, del_flag, tenant_id) VALUES (:sid, :instId, :s1, 1, :t, :t, '101', 0, '000000')",
                    new MapSqlParameterSource("sid", prefix + "-STEP-1").addValue("instId", instId)
                            .addValue("s1", "发起").addValue("t", Timestamp.valueOf(now)));
            jdbc.update("INSERT INTO fe_wf_inst_step (step_instance_id, inst_id, step_name, sort_no, receive_time, "
                            + "deal_time, deal_user, del_flag, tenant_id) VALUES (:sid, :instId, :s2, 2, :t, NULL, NULL, 0, '000000')",
                    new MapSqlParameterSource("sid", prefix + "-STEP-2").addValue("instId", instId)
                            .addValue("s2", "部门审批").addValue("t", Timestamp.valueOf(now)));
            jdbc.update("INSERT INTO fe_wf_opinion (opinion_id, inst_id, user_name, step_name, content, approval_result, "
                            + "post_time, del_flag, tenant_id) VALUES (:oid, :instId, :u, :s, :c, 1, :t, 0, 0)",
                    new MapSqlParameterSource("oid", prefix + "-OP-1").addValue("instId", instId)
                            .addValue("u", "张三").addValue("s", "部门审批").addValue("c", "同意")
                            .addValue("t", Timestamp.valueOf(now)));

            seedRows.put("fe_wf_inst_info", 1);
            seedRows.put("fe_wf_task", seedTasks);
            seedRows.put("fe_wf_inst_step", 2);
            seedRows.put("fe_wf_opinion", 1);
            seedRows.put("total", 1 + seedTasks + 2 + 1);

            tableTotals.put("fe_wf_inst_info", countAll("fe_wf_inst_info"));
            tableTotals.put("fe_wf_task", countAll("fe_wf_task"));
            tableTotals.put("fe_wf_inst_step", countAll("fe_wf_inst_step"));
            tableTotals.put("fe_wf_opinion", countAll("fe_wf_opinion"));

            // ---------- 2) 返回结构抽查（每个能力至少一次） ----------
            Map<String, Object> initRes = initiated.execute(ctx101, Map.of("limit", 30));
            List<Map<String, Object>> initItems = (List<Map<String, Object>>) initRes.get("items");
            boolean initiatedOk = initItems != null && initItems.stream().anyMatch(x -> instId.equals(x.get("instId")));
            assertTrue(initiatedOk, "initiated.list 应包含探针流程实例");

            Map<String, Object> todoRes = todo.execute(ctx101, Map.of("limit", 30));
            List<Map<String, Object>> todoItems = (List<Map<String, Object>>) todoRes.get("todos");
            boolean todoOk = todoItems != null && todoItems.stream().anyMatch(x -> todoTask1.equals(x.get("taskId")));
            assertTrue(todoOk, "todo.list 应包含探针待办任务");
            assertEquals(todoItems.size(), ((Number) todoRes.get("count")).intValue());

            Map<String, Object> doneRes = done.execute(ctx101, Map.of("limit", 30));
            List<Map<String, Object>> doneItems = (List<Map<String, Object>>) doneRes.get("items");
            boolean doneOk = doneItems != null && doneItems.stream().anyMatch(x -> doneTask1.equals(x.get("taskId")));
            assertTrue(doneOk, "done.list 应包含探针已办任务");

            Map<String, Object> detailRes = detail.execute(ctx101, Map.of("instId", instId));
            Map<String, Object> instance = (Map<String, Object>) detailRes.get("instance");
            boolean detailOk = instance != null && instId.equals(instance.get("instId"));
            assertTrue(detailOk, "inst.detail 返回的 instance.instId 应与探针一致");
            assertEquals(2, ((List<?>) detailRes.get("steps")).size());
            assertEquals(1, ((List<?>) detailRes.get("opinions")).size());

            // 他人视角交叉抽查（仅 202 的待办中不含 101 的任务）
            Map<String, Object> todo202 = todo.execute(ctx202, Map.of("limit", 30));
            List<Map<String, Object>> todo202Items = (List<Map<String, Object>>) todo202.get("todos");
            assertTrue(todo202Items != null && todo202Items.stream().noneMatch(x -> todoTask1.equals(x.get("taskId"))),
                    "todo.list 不应把 101 的任务返回给 202");

            // ---------- 3) 预热：每个能力 10 次（共 40 次，不计入统计） ----------
            int warmupCalls = 0;
            for (int i = 0; i < WARMUP_PER_CAPABILITY; i++) {
                initiated.execute(ctx101, Map.of("limit", 30));
                todo.execute(ctx101, Map.of("limit", 30));
                done.execute(ctx101, Map.of("limit", 30));
                detail.execute(ctx101, Map.of("instId", instId));
                warmupCalls += 4;
            }
            assertEquals(4 * WARMUP_PER_CAPABILITY, warmupCalls);

            // ---------- 4) 正式并发压测：8 线程 × 200 次 ----------
            ExecutorService pool = Executors.newFixedThreadPool(THREADS);
            CountDownLatch ready = new CountDownLatch(THREADS);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<?>> futures = new ArrayList<>();
            try {
                for (int t = 0; t < THREADS; t++) {
                    final int tid = t;
                    futures.add(pool.submit(() -> {
                        ready.countDown();
                        try {
                            start.await();
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException("interrupted before start", e);
                        }
                        for (int i = 0; i < CALLS_PER_THREAD; i++) {
                            int which = (i + tid) % 4;
                            long t0 = System.nanoTime();
                            try {
                                switch (which) {
                                    case 0 -> initiated.execute(ctx101, Map.of("limit", 30));
                                    case 1 -> todo.execute(ctx101, Map.of("limit", 30));
                                    case 2 -> done.execute(ctx101, Map.of("limit", 30));
                                    default -> detail.execute(ctx101, Map.of("instId", instId));
                                }
                            } catch (Throwable e) {
                                errorCount.incrementAndGet();
                                synchronized (errors) {
                                    if (errors.size() < 5) {
                                        errors.add("t" + tid + "#" + i + " " + e.getClass().getSimpleName()
                                                + ": " + e.getMessage() + rootCauseSuffix(e));
                                    }
                                }
                            } finally {
                                double ms = (System.nanoTime() - t0) / 1_000_000.0;
                                latencies.add(round3(ms));
                            }
                            callsDone.incrementAndGet();
                        }
                    }));
                }
                assertTrue(ready.await(30, TimeUnit.SECONDS), "压测线程未全部就绪");
                long startNanos = System.nanoTime();
                start.countDown();
                for (Future<?> f : futures) {
                    f.get(120, TimeUnit.SECONDS);
                }
                durationNanos = System.nanoTime() - startNanos;
            } finally {
                pool.shutdownNow();
            }
            perfDone = true;

            assertEquals(TOTAL_CALLS, callsDone.get(), "实际完成调用数应等于计划总数");
            assertEquals(TOTAL_CALLS, latencies.size(), "延迟采样数应等于总调用数");
        } finally {
            // ---------- 5) 清理探针数据并核对零残留 ----------
            String like = prefix + "%";
            try {
                jdbc.update("DELETE FROM fe_wf_task WHERE task_id LIKE :p", new MapSqlParameterSource("p", like));
                jdbc.update("DELETE FROM fe_wf_inst_step WHERE inst_id LIKE :p", new MapSqlParameterSource("p", like));
                jdbc.update("DELETE FROM fe_wf_opinion WHERE inst_id LIKE :p", new MapSqlParameterSource("p", like));
                jdbc.update("DELETE FROM fe_wf_inst_info WHERE inst_id LIKE :p", new MapSqlParameterSource("p", like));
            } finally {
                residueCounts.clear();
                residueCounts.put("fe_wf_task", countPrefix("fe_wf_task", "task_id", prefix));
                residueCounts.put("fe_wf_inst_step", countPrefix("fe_wf_inst_step", "inst_id", prefix));
                residueCounts.put("fe_wf_opinion", countPrefix("fe_wf_opinion", "inst_id", prefix));
                residueCounts.put("fe_wf_inst_info", countPrefix("fe_wf_inst_info", "inst_id", prefix));
                zeroResidue = residueCounts.values().stream().allMatch(v -> v != null && v == 0L);
            }
            if (perfDone) {
                double durationMs = round3(durationNanos / 1_000_000.0);
                int total = TOTAL_CALLS;
                int errs = errorCount.get();
                int success = total - errs;
                double throughputRps = durationMs > 0 ? round3(total / (durationMs / 1000.0)) : 0.0;
                double successRate = round3(success * 100.0 / total);

                List<Double> sorted;
                synchronized (latencies) {
                    sorted = new ArrayList<>(latencies);
                }
                Collections.sort(sorted);
                double min = sorted.isEmpty() ? 0.0 : sorted.get(0);
                double max = sorted.isEmpty() ? 0.0 : sorted.get(sorted.size() - 1);
                double sum = 0.0;
                for (double v : sorted) {
                    sum += v;
                }
                double mean = sorted.isEmpty() ? 0.0 : sum / sorted.size();
                double p50 = percentile(sorted, 0.50);
                double p95 = percentile(sorted, 0.95);
                double p99 = percentile(sorted, 0.99);

                Map<String, Object> latencyMs = new LinkedHashMap<>();
                latencyMs.put("min", round3(min));
                latencyMs.put("p50", round3(p50));
                latencyMs.put("p95", round3(p95));
                latencyMs.put("p99", round3(p99));
                latencyMs.put("max", round3(max));
                latencyMs.put("mean", round3(mean));

                Map<String, Object> dataset = new LinkedHashMap<>();
                dataset.put("runId", runId);
                dataset.put("seedRows", seedRows);
                dataset.put("tableTotalRowsAtPerf", tableTotals);

                Map<String, Object> report = new LinkedHashMap<>();
                report.put("concurrency", THREADS);
                report.put("threads", THREADS);
                report.put("totalCalls", total);
                report.put("warmupCalls", 4 * WARMUP_PER_CAPABILITY);
                report.put("durationMs", durationMs);
                report.put("throughputRps", throughputRps);
                report.put("successRate", successRate);
                report.put("errorCount", errs);
                report.put("errors", new ArrayList<>(errors));
                report.put("latencyMs", latencyMs);
                report.put("dataset", dataset);
                report.put("capabilities", List.of(initiated.code(), todo.code(), done.code(), detail.code()));
                report.put("zeroResidue", zeroResidue);
                report.put("residueCounts", new LinkedHashMap<>(residueCounts));
                writeReport("D3-01-04-perf-smoke", report);
            }
        }

        assertTrue(zeroResidue, "清理后探针数据必须零残留：" + residueCounts);
        assertEquals(0, errorCount.get(), "并发压测不应出现异常：" + errors);
    }

    private static String rootCauseSuffix(Throwable e) {
        Throwable cause = e.getCause();
        StringBuilder sb = new StringBuilder();
        int depth = 0;
        while (cause != null && depth < 4) {
            sb.append(" <- ").append(cause.getClass().getSimpleName()).append(": ").append(cause.getMessage());
            cause = cause.getCause();
            depth++;
        }
        return sb.toString();
    }

    private static double percentile(List<Double> sorted, double p) {
        if (sorted.isEmpty()) {
            return 0.0;
        }
        int idx = (int) Math.ceil(sorted.size() * p) - 1;
        idx = Math.max(0, Math.min(sorted.size() - 1, idx));
        return sorted.get(idx);
    }
}
