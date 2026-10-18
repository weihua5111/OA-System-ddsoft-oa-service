package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.request.task.TaskDelegateRequest;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.flowengine.workflow.application.workflow.dto.BatchDelegateResultDTO;
import org.flowengine.workflow.application.common.metrics.FlowMetrics;
import org.flowengine.common.monitor.trace.TraceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 批量代理任务应用服务
 * 提供并行批量转交任务功能，支持高并发场景
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class BatchDelegateTaskApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(BatchDelegateTaskApplicationService.class);

    /** 单次批量上限，防止无界并行打满线程池 */
    private static final int MAX_BATCH_SIZE = 50;

    private static final ExecutorService BATCH_EXECUTOR = new ThreadPoolExecutor(
            4, 8, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(100),
            r -> {
                Thread t = new Thread(r, "batch-delegate");
                t.setDaemon(true);
                return t;
            },
            new ThreadPoolExecutor.CallerRunsPolicy()
    );

    private final FlowableEngineService flowableEngineService;
    private final StepSignUserMapper stepSignUserMapper;
    private final OpinionMapper opinionMapper;
    private final WorkflowStatsCounterService statsCounterService;
    private final FlowMetrics flowMetrics;
    private final TraceContext traceContext;

    /**
     * 并行批量代理任务
     * 使用有界线程池并行处理任务转交（开发时间：2026-09-11 加批量上限与线程池限流）
     *
     * @param requests 批量转交请求列表
     * @param operatorId 操作人ID
     * @return 批量处理结果
     */
    public BatchDelegateResultDTO batchDelegateParallel(List<TaskDelegateRequest> requests, String operatorId) {
        if (requests == null || requests.isEmpty()) {
            throw new WorkflowBusinessException("批量转交请求不能为空");
        }
        if (requests.size() > MAX_BATCH_SIZE) {
            throw new WorkflowBusinessException(
                    "单次批量转交最多 " + MAX_BATCH_SIZE + " 条，当前 " + requests.size() + " 条");
        }
        log.info("[批量代理] 开始并行处理: count={}, operator={}", requests.size(), operatorId);
        long startTime = System.currentTimeMillis();

        BatchDelegateResultDTO result = new BatchDelegateResultDTO();
        List<BatchDelegateResultDTO.DelegateResultItem> successList = new ArrayList<>();
        List<BatchDelegateResultDTO.FailedItem> failedList = new ArrayList<>();
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (TaskDelegateRequest request : requests) {
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                try {
                    delegateSingleTask(request, operatorId);
                    synchronized (successList) {
                        successList.add(BatchDelegateResultDTO.DelegateResultItem.builder()
                                .taskId(request.getTaskId())
                                .targetUserId(request.getUserId())
                                .success(true)
                                .message("转交成功")
                                .build());
                    }
                } catch (Exception e) {
                    log.error("[批量代理] 单个任务转交失败: taskId={}, error={}", request.getTaskId(), e.getMessage());
                    synchronized (failedList) {
                        failedList.add(BatchDelegateResultDTO.FailedItem.builder()
                                .taskId(request.getTaskId())
                                .targetUserId(request.getUserId())
                                .errorMessage(e.getMessage())
                                .build());
                    }
                }
            }, BATCH_EXECUTOR);
            futures.add(future);
        }

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

        long elapsedMs = System.currentTimeMillis() - startTime;
        result.setSuccessCount(successList.size());
        result.setFailedCount(failedList.size());
        result.setTotalCount(requests.size());
        result.setSuccessList(successList);
        result.setFailedList(failedList);
        result.setElapsedMs(elapsedMs);

        log.info("[批量代理] 并行处理完成: total={}, success={}, failed={}, elapsedMs={}",
                result.getTotalCount(), result.getSuccessCount(), result.getFailedCount(), elapsedMs);

        return result;
    }

    /**
     * 串行批量代理任务
     * 用于小批量或需要保证顺序的场景
     *
     * @param requests 批量转交请求列表
     * @param operatorId 操作人ID
     * @return 批量处理结果
     */
    public BatchDelegateResultDTO batchDelegateSequential(List<TaskDelegateRequest> requests, String operatorId) {
        log.info("[批量代理] 开始串行处理: count={}, operator={}", requests.size(), operatorId);
        long startTime = System.currentTimeMillis();

        BatchDelegateResultDTO result = new BatchDelegateResultDTO();
        List<BatchDelegateResultDTO.DelegateResultItem> successList = new ArrayList<>();
        List<BatchDelegateResultDTO.FailedItem> failedList = new ArrayList<>();

        for (TaskDelegateRequest request : requests) {
            try {
                delegateSingleTask(request, operatorId);
                successList.add(BatchDelegateResultDTO.DelegateResultItem.builder()
                        .taskId(request.getTaskId())
                        .targetUserId(request.getUserId())
                        .success(true)
                        .message("转交成功")
                        .build());
            } catch (Exception e) {
                log.error("[批量代理] 任务转交失败: taskId={}, error={}", request.getTaskId(), e.getMessage());
                failedList.add(BatchDelegateResultDTO.FailedItem.builder()
                        .taskId(request.getTaskId())
                        .targetUserId(request.getUserId())
                        .errorMessage(e.getMessage())
                        .build());
            }
        }

        long elapsedMs = System.currentTimeMillis() - startTime;
        result.setSuccessCount(successList.size());
        result.setFailedCount(failedList.size());
        result.setTotalCount(requests.size());
        result.setSuccessList(successList);
        result.setFailedList(failedList);
        result.setElapsedMs(elapsedMs);

        log.info("[批量代理] 串行处理完成: total={}, success={}, failed={}, elapsedMs={}",
                result.getTotalCount(), result.getSuccessCount(), result.getFailedCount(), elapsedMs);

        return result;
    }

    /**
     * 单个任务转交
     */
    @Transactional(rollbackFor = Exception.class)
    public void delegateSingleTask(TaskDelegateRequest request, String operatorId) {
        log.debug("[单任务转交] taskId={}, targetUserId={}", request.getTaskId(), request.getUserId());

        StepSignUserPO task = stepSignUserMapper.selectByTaskId(request.getTaskId());
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + request.getTaskId());
        }

        flowableEngineService.delegateTask(request.getTaskId(), request.getUserId());

        OpinionPO opinion = new OpinionPO();
        opinion.setStepId(task.getStepid());
        opinion.setInstId(task.getInstid());
        opinion.setUserId(operatorId);
        opinion.setContent(buildDelegateContent(request, operatorId));
        opinion.setOpinionTypeStr("delegate");
        opinion.setCreateTime(LocalDateTime.now());
        opinionMapper.insert(opinion);

        // N3-03：Redis 计数挂到事务提交后，事务回滚不再泄漏计数；
        // 批量线程池自调用无活动事务时，helper 同步执行，保持原行为。
        runAfterCommit(() -> statsCounterService.onTaskTransferred(
                task.getUserId(), request.getUserId(), task.getProcKey()));

        log.info("[单任务转交] 完成: taskId={}, targetUserId={}", request.getTaskId(), request.getUserId());
    }

    private String buildDelegateContent(TaskDelegateRequest request, String operatorId) {
        StringBuilder content = new StringBuilder();
        content.append("任务转交给: ").append(request.getUserId());
        if (request.getReason() != null && !request.getReason().isBlank()) {
            content.append("，原因: ").append(request.getReason());
        }
        if (operatorId != null) {
            content.append("，操作人: ").append(operatorId);
        }
        return content.toString();
    }

    /**
     * N3-03：把 Redis 统计计数变更挂到数据库事务提交之后执行。
     * <p>Redis 操作不受 DB 事务管辖，提交前直接 incr/decr，事务回滚后计数已变更且无反向补偿。
     * 无活动事务（批量线程池自调用、测试直调）时同步执行，行为不变。
     */
    private void runAfterCommit(Runnable task) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            task.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    task.run();
                } catch (Exception e) {
                    // 已提交事务不能被此处异常回滚，只留痕
                    log.error("[统计计数] 事务提交后的计数更新失败: err={}", e.getMessage(), e);
                }
            }
        });
    }
}