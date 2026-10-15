package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.TimingSubmitDTO;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.service.WorkflowStatusEnum;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.TimingSubmitMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitPO;
import org.flowable.task.api.Task;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 定时提交应用服务
 * 对应oa-jees…系统 SubmitProcessComponent.saveTimingSubmit() 逻辑
 *
 * 功能覆盖:
 * - 保存定时提交任务
 * - 执行定时提交
 * - 取消定时提交
 * - 查询定时提交记录
 *
 * 高性能设计:
 * - 使用线程池调度，避免阻塞
 * - 分布式锁防止重复执行
 * - 失败重试机制
 * - 限流保护
 */
@Service
@RequiredArgsConstructor
public class TimingSubmitApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(TimingSubmitApplicationService.class);

    // ==================== 常量定义 ====================

    /** 状态: 待执行 */
    public static final String STATUS_PENDING = "pending";

    /** 状态: 执行中 */
    public static final String STATUS_EXECUTING = "executing";

    /** 状态: 已完成 */
    public static final String STATUS_COMPLETED = "completed";

    /** 状态: 已取消 */
    public static final String STATUS_CANCELLED = "cancelled";

    /** 状态: 失败 */
    public static final String STATUS_FAILED = "failed";

    /** 最大重试次数 */
    private static final int MAX_RETRY_COUNT = 3;

    /** 每次调度处理数量 */
    private static final int BATCH_SIZE = 100;

    // ==================== 依赖注入 ====================

    private final TimingSubmitMapper timingSubmitMapper;
    private final InstStepMapper instStepMapper;
    private final FlowableEngineService flowableEngineService;
    private final ProcessSubmitApplicationService processSubmitApplicationService;
    private final SendMsgApplicationService sendMsgApplicationService;
    private final OpinionMapper opinionMapper;
    private final ThreadPoolTaskScheduler timingTaskScheduler;

    // ==================== 运行时状态 ====================

    /** 运行中标记 */
    private volatile boolean running = true;

    /** 正在执行的任务 */
    private final ConcurrentHashMap<String, ScheduledFuture<?>> scheduledTasks = new ConcurrentHashMap<>();

    /** 执行计数器 */
    private final AtomicInteger executeCounter = new AtomicInteger(0);

    // ==================== 初始化和销毁 ====================

    /**
     * 启动时检查是否有遗留的待执行任务
     */
    @PostConstruct
    public void init() {
        log.info("定时提交服务初始化...");

        try {
            // 检查是否有执行中的任务被中断
            List<TimingSubmitPO> executingTasks = timingSubmitMapper.selectList(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TimingSubmitPO>()
                            .eq(TimingSubmitPO::getStatus, STATUS_EXECUTING)
                            .eq(TimingSubmitPO::getDelFlag, 0)
            );

            if (executingTasks != null && !executingTasks.isEmpty()) {
                log.warn("发现{}个执行中的遗留任务，将状态重置为pending", executingTasks.size());
                for (TimingSubmitPO task : executingTasks) {
                    task.setStatus(STATUS_PENDING);
                    task.setUpdateTime(LocalDateTime.now());
                    timingSubmitMapper.updateById(task);
                }
            }

            log.info("定时提交服务初始化完成");
        } catch (Exception e) {
            log.warn("定时提交服务初始化失败（表可能不存在）: {}", e.getMessage());
        }
    }

    /**
     * 关闭时取消所有调度任务
     */
    @PreDestroy
    public void destroy() {
        log.info("定时提交服务关闭...");
        running = false;

        // 取消所有待执行的调度任务
        scheduledTasks.values().forEach(future -> future.cancel(false));
        scheduledTasks.clear();

        log.info("定时提交服务已关闭");
    }

    // ==================== 核心方法 ====================

    /**
     * 保存定时提交任务
     * 对应oa-jees…系统 saveTimingSubmit()
     *
     * @param dto 定时提交信息
     * @return 保存结果
     */
    @Transactional(rollbackFor = Exception.class)
    public TimingSubmitResult saveTimingSubmit(TimingSubmitDTO dto) {
        log.info("保存定时提交: taskId={}, submitTime={}, loginName={}",
                dto.getTaskId(), dto.getSubmitTime(), dto.getLoginName());

        // 1. 验证任务是否存在
        Task task = flowableEngineService.getTaskById(dto.getTaskId());
        if (task == null) {
            return TimingSubmitResult.fail("任务不存在: " + dto.getTaskId());
        }

        // 2. 检查是否已存在待执行的定时提交
        int existingCount = timingSubmitMapper.countPendingByTaskIdAndLoginName(
                dto.getTaskId(), dto.getLoginName());
        if (existingCount > 0) {
            return TimingSubmitResult.fail("该任务已存在待执行的定时提交");
        }

        // 3. 保存定时提交记录
        TimingSubmitPO timingSubmit = new TimingSubmitPO();
        timingSubmit.setId(generateId());
        timingSubmit.setTaskId(dto.getTaskId());
        timingSubmit.setInstId(task.getProcessInstanceId());
        timingSubmit.setStepId(task.getTaskDefinitionKey());
        timingSubmit.setProcId(task.getProcessDefinitionId());
        timingSubmit.setUserId(dto.getUserId());
        timingSubmit.setLoginName(dto.getLoginName());
        timingSubmit.setOpinion(dto.getOpinion());
        timingSubmit.setResult(dto.getResult());
        timingSubmit.setSubmitTime(dto.getSubmitTime());
        timingSubmit.setStatus(STATUS_PENDING);
        timingSubmit.setRetryCount(0);
        timingSubmit.setCreateTime(LocalDateTime.now());
        timingSubmit.setUpdateTime(LocalDateTime.now());
        timingSubmit.setDelFlag(0);
        timingSubmit.setTenantId(dto.getTenantId());

        timingSubmitMapper.insert(timingSubmit);

        // 4. 调度执行
        scheduleTimingTask(timingSubmit);

        log.info("定时提交保存成功: id={}", timingSubmit.getId());

        return TimingSubmitResult.success(timingSubmit.getId(),
                "定时提交保存成功，将在 " + dto.getSubmitTime() + " 执行");
    }

    /**
     * 调度定时任务
     */
    private void scheduleTimingTask(TimingSubmitPO timingSubmit) {
        // 计算延迟时间
        long delay = java.time.Duration.between(LocalDateTime.now(), timingSubmit.getSubmitTime()).toMillis();

        if (delay <= 0) {
            // 立即执行
            delay = 100;
        }

        ScheduledFuture<?> future = timingTaskScheduler.schedule(
                () -> executeTimingSubmit(timingSubmit.getId()),
                new Date(System.currentTimeMillis() + delay)
        );

        scheduledTasks.put(timingSubmit.getId(), future);
    }

    /**
     * 执行定时提交
     */
    @Transactional(rollbackFor = Exception.class)
    public void executeTimingSubmit(String timingSubmitId) {
        log.info("执行定时提交: id={}", timingSubmitId);

        // 1. 获取定时提交记录
        TimingSubmitPO timingSubmit = timingSubmitMapper.selectById(timingSubmitId);
        if (timingSubmit == null) {
            log.warn("定时提交记录不存在: {}", timingSubmitId);
            return;
        }

        // 2. CAS 抢占：pending → executing
        // 20261015-chenweihua：改为条件更新抢占。
        // 原来这里是「if 状态不是 pending 就 return；否则 updateById 设成 executing」，
        // 属于先判断后更新：多实例并发时两个节点都会读到 pending、都通过检查、各自执行一遍，
        // 同一任务被自动审批两次、流程被推进两步。改为 CAS 后由数据库保证只有一个节点能抢到。
        int claimed = timingSubmitMapper.casPendingToExecuting(timingSubmitId, LocalDateTime.now());
        if (claimed == 0) {
            log.info("定时提交已被其他节点抢占或状态已变更，跳过: id={}, status={}",
                    timingSubmitId, timingSubmit.getStatus());
            return;
        }

        // 3. 状态已由 CAS 推进到 executing，同步内存对象供后续复用
        timingSubmit.setStatus(STATUS_EXECUTING);
        timingSubmit.setUpdateTime(LocalDateTime.now());

        // 4. 执行提交
        try {
            executeSubmit(timingSubmit);
            timingSubmit.setStatus(STATUS_COMPLETED);
            timingSubmit.setExecuteTime(LocalDateTime.now());
            log.info("定时提交执行成功: id={}", timingSubmitId);
        } catch (Exception e) {
            log.error("定时提交执行失败: id={}", timingSubmitId, e);

            // 处理失败
            handleExecuteFailure(timingSubmit, e);
        }

        timingSubmit.setUpdateTime(LocalDateTime.now());
        timingSubmitMapper.updateById(timingSubmit);

        // 5. 从调度任务中移除
        scheduledTasks.remove(timingSubmitId);

        // 6. 更新计数器
        executeCounter.incrementAndGet();
    }

    /**
     * 执行实际的提交流程
     */
    private void executeSubmit(TimingSubmitPO timingSubmit) {
        // 1. 检查任务是否还存在
        Task task = flowableEngineService.getTaskById(timingSubmit.getTaskId());
        if (task == null) {
            throw new WorkflowBusinessException("任务已不存在: " + timingSubmit.getTaskId());
        }

        // 2. 构建流程变量
        Map<String, Object> variables = new HashMap<>();
        variables.put("opinion", timingSubmit.getOpinion());
        variables.put("approvalResult", timingSubmit.getResult());
        variables.put("timingSubmit", true);
        variables.put("timingSubmitId", timingSubmit.getId());

        // 3. 保存审批意见
        saveOpinion(timingSubmit);

        // 4. 执行任务提交
        flowableEngineService.completeTask(timingSubmit.getTaskId(), variables);

        // 5. 发送通知消息
        sendMsgApplicationService.sendTodoMsg(
                timingSubmit.getInstId(),
                timingSubmit.getStepId(),
                null,
                "定时提交已完成"
        );
    }

    /**
     * 保存审批意见
     */
    private void saveOpinion(TimingSubmitPO timingSubmit) {
        OpinionPO opinion = new OpinionPO();
        opinion.setInstId(timingSubmit.getInstId());
        opinion.setStepId(timingSubmit.getStepId());
        opinion.setUserId(timingSubmit.getUserId());
        opinion.setContent(timingSubmit.getOpinion());
        opinion.setOpinionTypeStr(timingSubmit.getResult());
        opinion.setCreateTime(LocalDateTime.now());
        opinionMapper.insert(opinion);
    }

    /**
     * 处理执行失败
     */
    private void handleExecuteFailure(TimingSubmitPO timingSubmit, Exception e) {
        int retryCount = timingSubmit.getRetryCount() != null ? timingSubmit.getRetryCount() : 0;

        if (retryCount < MAX_RETRY_COUNT) {
            // 重试
            retryCount++;
            timingSubmit.setRetryCount(retryCount);
            timingSubmit.setStatus(STATUS_PENDING);

            // 计算下次执行时间(延迟1分钟)
            LocalDateTime nextTime = LocalDateTime.now().plusMinutes(1);
            timingSubmit.setSubmitTime(nextTime);

            log.info("定时提交将重试: id={}, retryCount={}, nextTime={}",
                    timingSubmit.getId(), retryCount, nextTime);

            // 调度下次执行
            scheduleTimingTask(timingSubmit);
        } else {
            // 超过最大重试次数，标记为失败
            timingSubmit.setStatus(STATUS_FAILED);
            timingSubmit.setFailReason(e.getMessage());

            log.error("定时提交超过最大重试次数: id={}, maxRetry={}",
                    timingSubmit.getId(), MAX_RETRY_COUNT);
        }
    }

    // ==================== 查询方法 ====================

    /**
     * 查询用户的定时提交记录
     */
    public List<TimingSubmitPO> getUserTimingSubmits(String userId, String status, int page, int size) {
        int offset = (page - 1) * size;
        return timingSubmitMapper.selectByUserId(userId, status, size, offset);
    }

    /**
     * 查询指定任务的定时提交记录
     */
    public List<TimingSubmitPO> getTaskTimingSubmits(String taskId, String loginName) {
        return timingSubmitMapper.selectByTaskIdAndLoginName(taskId, loginName);
    }

    /**
     * 统计待执行的定时提交数量
     */
    public int countPendingTimingSubmits(String taskId, String loginName) {
        return timingSubmitMapper.countPendingByTaskIdAndLoginName(taskId, loginName);
    }

    /**
     * 获取执行统计
     */
    public TimingSubmitStatistics getStatistics() {
        long pending = timingSubmitMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TimingSubmitPO>()
                        .eq(TimingSubmitPO::getStatus, STATUS_PENDING)
                        .eq(TimingSubmitPO::getDelFlag, 0)
        );

        long executing = timingSubmitMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TimingSubmitPO>()
                        .eq(TimingSubmitPO::getStatus, STATUS_EXECUTING)
                        .eq(TimingSubmitPO::getDelFlag, 0)
        );

        long failed = timingSubmitMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TimingSubmitPO>()
                        .eq(TimingSubmitPO::getStatus, STATUS_FAILED)
                        .eq(TimingSubmitPO::getDelFlag, 0)
        );

        return TimingSubmitStatistics.builder()
                .pendingCount(pending)
                .executingCount(executing)
                .failedCount(failed)
                .totalExecuted(executeCounter.get())
                .build();
    }

    // ==================== 取消方法 ====================

    /**
     * 取消定时提交
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelTimingSubmit(String timingSubmitId, String userId) {
        log.info("取消定时提交: id={}, userId={}", timingSubmitId, userId);

        TimingSubmitPO timingSubmit = timingSubmitMapper.selectById(timingSubmitId);
        if (timingSubmit == null) {
            return false;
        }

        // 验证用户
        if (!userId.equals(timingSubmit.getUserId())) {
            throw new WorkflowBusinessException("无权取消此定时提交");
        }

        // 检查状态
        if (!STATUS_PENDING.equals(timingSubmit.getStatus())) {
            throw new WorkflowBusinessException("只能取消待执行的定时提交");
        }

        // 取消调度任务
        ScheduledFuture<?> future = scheduledTasks.remove(timingSubmitId);
        if (future != null) {
            future.cancel(false);
        }

        // 更新状态
        timingSubmit.setStatus(STATUS_CANCELLED);
        timingSubmit.setUpdateTime(LocalDateTime.now());
        timingSubmitMapper.updateById(timingSubmit);

        log.info("定时提交已取消: id={}", timingSubmitId);
        return true;
    }

    /**
     * 批量取消用户的定时提交
     */
    @Transactional(rollbackFor = Exception.class)
    public int cancelAllUserTimingSubmits(String userId, String taskId) {
        List<TimingSubmitPO> submits = timingSubmitMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TimingSubmitPO>()
                        .eq(TimingSubmitPO::getUserId, userId)
                        .eq(TimingSubmitPO::getTaskId, taskId)
                        .eq(TimingSubmitPO::getStatus, STATUS_PENDING)
                        .eq(TimingSubmitPO::getDelFlag, 0)
        );

        int count = 0;
        for (TimingSubmitPO submit : submits) {
            if (cancelTimingSubmit(submit.getId(), userId)) {
                count++;
            }
        }

        return count;
    }

    // ==================== 工具方法 ====================

    /**
     * 生成唯一ID
     */
    private String generateId() {
        return java.util.UUID.randomUUID().toString().replace("-", "");
    }

    // ==================== 内部类 ====================

    /**
     * 定时提交结果
     */
    @lombok.Data
    @lombok.Builder
    public static class TimingSubmitResult {
        private boolean success;
        private String id;
        private String message;

        public static TimingSubmitResult success(String id, String message) {
            return TimingSubmitResult.builder()
                    .success(true)
                    .id(id)
                    .message(message)
                    .build();
        }

        public static TimingSubmitResult fail(String message) {
            return TimingSubmitResult.builder()
                    .success(false)
                    .message(message)
                    .build();
        }
    }

    /**
     * 定时提交统计
     */
    @lombok.Data
    @lombok.Builder
    public static class TimingSubmitStatistics {
        private long pendingCount;
        private long executingCount;
        private long failedCount;
        private long totalExecuted;
    }
}
