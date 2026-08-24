package org.flowengine.workflow.application.common.metrics;

import io.micrometer.core.instrument.*;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * FlowEngine 工作流指标服务
 * <p>
 * 提供流程核心指标的埋点和监控：
 * <ul>
 *   <li>flow.submit.total - 流程提交总数（counter）</li>
 *   <li>flow.approve.total - 审批通过总数（counter）</li>
 *   <li>flow.reject.total - 审批退回总数（counter）</li>
 *   <li>flow.query.duration - 查询耗时（timer，支持P50/P90/P95/P99）</li>
 *   <li>flow.submit.duration - 提交耗时（timer）</li>
 * </ul>
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
public class FlowMetrics {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FlowMetrics.class);

    private final MeterRegistry registry;

    private final Counter submitCounter;
    private final Counter approveCounter;
    private final Counter rejectCounter;
    private final Counter queryCounter;

    private final Timer queryTimer;
    private final Timer submitTimer;
    private final Timer approveTimer;

    public FlowMetrics(MeterRegistry registry) {
        this.registry = registry;

        this.submitCounter = Counter.builder("flow.submit.total")
                .description("流程提交总数")
                .tag("module", "workflow")
                .register(registry);

        this.approveCounter = Counter.builder("flow.approve.total")
                .description("审批通过总数")
                .tag("module", "workflow")
                .register(registry);

        this.rejectCounter = Counter.builder("flow.reject.total")
                .description("审批退回总数")
                .tag("module", "workflow")
                .register(registry);

        this.queryCounter = Counter.builder("flow.query.total")
                .description("查询操作总数")
                .tag("module", "workflow")
                .register(registry);

        this.queryTimer = Timer.builder("flow.query.duration")
                .description("查询耗时")
                .publishPercentiles(0.5, 0.9, 0.95, 0.99)
                .publishPercentileHistogram()
                .register(registry);

        this.submitTimer = Timer.builder("flow.submit.duration")
                .description("提交耗时")
                .publishPercentiles(0.5, 0.9, 0.95, 0.99)
                .publishPercentileHistogram()
                .register(registry);

        this.approveTimer = Timer.builder("flow.approve.duration")
                .description("审批耗时")
                .publishPercentiles(0.5, 0.9, 0.95, 0.99)
                .publishPercentileHistogram()
                .register(registry);

        log.info("[FlowMetrics] 流程指标服务初始化完成");
    }

    /**
     * 记录流程提交
     */
    public void recordSubmit(String procKey) {
        submitCounter.increment();
        Counter.builder("flow.submit.by_proc")
                .description("各流程提交数")
                .tag("procKey", procKey != null ? procKey : "unknown")
                .register(registry)
                .increment();
        log.debug("[FlowMetrics] 记录流程提交: procKey={}", procKey);
    }

    /**
     * 记录审批通过
     */
    public void recordApprove(String procKey, String stepName) {
        approveCounter.increment();
        Counter.builder("flow.approve.by_proc")
                .description("各流程审批通过数")
                .tag("procKey", procKey != null ? procKey : "unknown")
                .register(registry)
                .increment();
        log.debug("[FlowMetrics] 记录审批通过: procKey={}, stepName={}", procKey, stepName);
    }

    /**
     * 记录审批退回
     */
    public void recordReject(String procKey, String stepName) {
        rejectCounter.increment();
        Counter.builder("flow.reject.by_proc")
                .description("各流程审批退回数")
                .tag("procKey", procKey != null ? procKey : "unknown")
                .register(registry)
                .increment();
        log.debug("[FlowMetrics] 记录审批退回: procKey={}, stepName={}", procKey, stepName);
    }

    /**
     * 记录查询操作
     */
    public void recordQuery(String queryType) {
        queryCounter.increment();
        Counter.builder("flow.query.by_type")
                .description("各类型查询数")
                .tag("type", queryType != null ? queryType : "unknown")
                .register(registry)
                .increment();
        log.debug("[FlowMetrics] 记录查询: queryType={}", queryType);
    }

    /**
     * 记录查询耗时
     *
     * @param queryType 查询类型
     * @param duration  耗时（毫秒）
     */
    public void recordQueryDuration(String queryType, long durationMs) {
        queryTimer.record(durationMs, TimeUnit.MILLISECONDS);
        Timer.builder("flow.query.duration.by_type")
                .description("各类型查询耗时")
                .tag("type", queryType != null ? queryType : "unknown")
                .publishPercentiles(0.5, 0.9, 0.95, 0.99)
                .publishPercentileHistogram()
                .register(registry)
                .record(durationMs, TimeUnit.MILLISECONDS);
        log.debug("[FlowMetrics] 记录查询耗时: queryType={}, duration={}ms", queryType, durationMs);
    }

    /**
     * 记录提交耗时
     *
     * @param procKey    流程定义Key
     * @param durationMs 耗时（毫秒）
     */
    public void recordSubmitDuration(String procKey, long durationMs) {
        submitTimer.record(durationMs, TimeUnit.MILLISECONDS);
        Timer.builder("flow.submit.duration.by_proc")
                .description("各流程提交耗时")
                .tag("procKey", procKey != null ? procKey : "unknown")
                .publishPercentiles(0.5, 0.9, 0.95, 0.99)
                .publishPercentileHistogram()
                .register(registry)
                .record(durationMs, TimeUnit.MILLISECONDS);
        log.debug("[FlowMetrics] 记录提交耗时: procKey={}, duration={}ms", procKey, durationMs);
    }

    /**
     * 记录审批耗时
     *
     * @param procKey    流程定义Key
     * @param stepName   步骤名称
     * @param durationMs 耗时（毫秒）
     */
    public void recordApproveDuration(String procKey, String stepName, long durationMs) {
        approveTimer.record(durationMs, TimeUnit.MILLISECONDS);
        Timer.builder("flow.approve.duration.by_step")
                .description("各步骤审批耗时")
                .tag("procKey", procKey != null ? procKey : "unknown")
                .tag("stepName", stepName != null ? stepName : "unknown")
                .publishPercentiles(0.5, 0.9, 0.95, 0.99)
                .publishPercentileHistogram()
                .register(registry)
                .record(durationMs, TimeUnit.MILLISECONDS);
        log.debug("[FlowMetrics] 记录审批耗时: procKey={}, stepName={}, duration={}ms", procKey, stepName, durationMs);
    }

    /**
     * 封装查询操作，自动计时
     *
     * @param queryType 查询类型
     * @param operation 查询操作
     * @return 查询结果
     */
    public <T> T recordQueryTime(String queryType, Supplier<T> operation) {
        long startTime = System.currentTimeMillis();
        try {
            T result = operation.get();
            recordQuery(queryType);
            return result;
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            recordQueryDuration(queryType, duration);
        }
    }

    /**
     * 封装提交操作，自动计时
     *
     * @param procKey   流程定义Key
     * @param operation 提交操作
     * @return 提交结果
     */
    public <T> T recordSubmitTime(String procKey, Supplier<T> operation) {
        long startTime = System.currentTimeMillis();
        try {
            T result = operation.get();
            recordSubmit(procKey);
            return result;
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            recordSubmitDuration(procKey, duration);
        }
    }

    /**
     * 封装审批操作，自动计时
     *
     * @param procKey   流程定义Key
     * @param stepName  步骤名称
     * @param operation 审批操作
     * @return 审批结果
     */
    public <T> T recordApproveTime(String procKey, String stepName, Supplier<T> operation) {
        long startTime = System.currentTimeMillis();
        try {
            T result = operation.get();
            recordApprove(procKey, stepName);
            return result;
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            recordApproveDuration(procKey, stepName, duration);
        }
    }

    /**
     * 获取指标统计摘要
     */
    public String getMetricsSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("FlowMetrics Summary:\n");
        sb.append("  Submit Total: ").append((long) submitCounter.count()).append("\n");
        sb.append("  Approve Total: ").append((long) approveCounter.count()).append("\n");
        sb.append("  Reject Total: ").append((long) rejectCounter.count()).append("\n");
        sb.append("  Query Total: ").append((long) queryCounter.count()).append("\n");
        return sb.toString();
    }
}
