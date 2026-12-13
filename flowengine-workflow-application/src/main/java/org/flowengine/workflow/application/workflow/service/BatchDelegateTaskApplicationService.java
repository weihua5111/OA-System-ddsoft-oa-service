package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.request.task.TaskDelegateRequest;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.opinion.OpinionWrite;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.repository.OpinionRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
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
 * <p>AD-002 第二批（注入端口化）：FlowableEngineService / StepSignUserMapper 直连
 * 已换成 domain 端口（FlowableEngineGateway / StepSignUserRepository）。
 * 第十五批：OpinionMapper 直连收敛到 OpinionRepository#insertSelective
 * （BaseMapper.insert null 列省略、opinionId 不 set 则该列不进 INSERT，与迁移前逐字等价）。
 * 本次只做类型替换，事务边界、异常顺序与文案、调用顺序逐字不变。</p>
 */
@Service
@RequiredArgsConstructor
public class BatchDelegateTaskApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(BatchDelegateTaskApplicationService.class);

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

    private final FlowableEngineGateway flowableEngineGateway;
    private final StepSignUserRepository stepSignUserRepository;
    /**
     * 意见写入端口（第十五批收编）：转交链路走 insertSelective
     * （BaseMapper.insert null 列省略、opinionId 保持 null），列集口径与迁移前逐字一致。
     */
    private final OpinionRepository opinionRepository;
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
        // 20261212-chenweihua：空批量/上限校验归位 domain（null 请求按 0 条，文案与顺序不变）
        org.flowengine.workflow.domain.service.TaskDelegationRules
                .requireBatchSize(requests == null ? 0 : requests.size());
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

        StepSignUser task = stepSignUserRepository.findByTaskId(request.getTaskId());
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + request.getTaskId());
        }

        flowableEngineGateway.delegateTask(request.getTaskId(), request.getUserId());

        OpinionWrite opinion = new OpinionWrite();
        opinion.setStepId(task.getStepid());
        opinion.setInstId(task.getInstid());
        opinion.setUserId(operatorId);
        opinion.setContent(org.flowengine.workflow.domain.service.TaskDelegationRules
                .opinionContent(request.getUserId(), request.getReason(), operatorId));
        opinion.setOpinionTypeStr("delegate");
        opinion.setCreateTime(LocalDateTime.now());
        opinionRepository.insertSelective(opinion);

        // N3-03：Redis 计数挂到事务提交后，事务回滚不再泄漏计数；
        // 批量线程池自调用无活动事务时，helper 同步执行，保持原行为。
        runAfterCommit(() -> statsCounterService.onTaskTransferred(
                task.getUserId(), request.getUserId(), task.getProcKey()));

        log.info("[单任务转交] 完成: taskId={}, targetUserId={}", request.getTaskId(), request.getUserId());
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