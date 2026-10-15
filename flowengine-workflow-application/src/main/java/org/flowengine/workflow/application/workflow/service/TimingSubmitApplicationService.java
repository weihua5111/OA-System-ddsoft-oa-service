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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
 * <h3>执行模型（20261015 收敛）</h3>
 * 只有一个执行入口：{@link org.flowengine.workflow.application.workflow.task.TimingSubmitTask}
 * 的每分钟扫描。保存时只落库，不再向 JVM 线程池投递定时任务。
 * <p>
 * 之所以删掉原先的内存调度（{@code ThreadPoolTaskScheduler} + 本地 {@code scheduledTasks} map）：
 * <ol>
 *   <li>它与扫描调度同时在跑，同一条待执行记录会被两条路径先后触达，出现两个"谁负责执行"的答案；</li>
 *   <li>内存中的 {@code ScheduledFuture} 在应用重启后全部丢失，重启后的 pending 记录只能靠扫描兜底 ——
 *       既然扫描必然存在且能覆盖全部场景，内存调度就是纯冗余；</li>
 *   <li>{@link #saveTimingSubmit} 带 {@code @Transactional}，在其中投递线程池任务意味着
 *       事务提交之前任务就可能开始执行；一旦事务回滚，会留下一个指向不存在记录的调度任务。</li>
 * </ol>
 * 删除内存调度后，执行时机的唯一依据是数据库中的 {@code status} 与 {@code submit_time}，
 * 由 {@link TimingSubmitMapper#casPendingToExecuting} 在数据库层保证"只有一条路径能抢到"。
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

    // ==================== 依赖注入 ====================

    private final TimingSubmitMapper timingSubmitMapper;
    private final InstStepMapper instStepMapper;
    private final FlowableEngineService flowableEngineService;
    private final ProcessSubmitApplicationService processSubmitApplicationService;
    private final SendMsgApplicationService sendMsgApplicationService;
    private final OpinionMapper opinionMapper;

    // ==================== 运行时状态 ====================

    /** 已执行计数（仅用于统计接口展示，不参与调度决策） */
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
     * 关闭钩子：仅记录日志。
     * <p>20261015：原实现会 cancel 本地 {@code scheduledTasks} 里的 ScheduledFuture。
     * 内存调度删除后已无任务可取消；正在执行的扫描轮次由 Spring 的 @Scheduled 生命周期管理。
     */
    @PreDestroy
    public void destroy() {
        log.info("定时提交服务关闭，已执行 {} 次", executeCounter.get());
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

        // 20261015：不再调用 scheduleTimingTask。
        // 记录落库即为完成的全部工作，到期后由 TimingSubmitTask 的每分钟扫描统一拾取执行。
        log.info("定时提交保存成功: id={}", timingSubmit.getId());

        return TimingSubmitResult.success(timingSubmit.getId(),
                "定时提交保存成功，将在 " + dto.getSubmitTime() + " 执行");
    }

    /**
     * 执行定时提交。
     *
     * <p>20261015：返回值由 void 改为 {@link ExecuteOutcome}，并把「已执行」与「抢不到」分开上报。
     * 原先调用方只能靠 catch 异常判断结果，而 CAS 抢占失败是静默 return、不抛异常，
     * 调度器于是把"根本没执行"的记录计入成功数 —— 统计与排障都被误导。
     *
     * @param timingSubmitId 定时提交记录ID
     * @return 本次执行的结果分类，调用方据此决定是否计入成功/失败
     */
    @Transactional(rollbackFor = Exception.class)
    public ExecuteOutcome executeTimingSubmit(String timingSubmitId) {
        log.info("执行定时提交: id={}", timingSubmitId);

        // 1. 获取定时提交记录
        TimingSubmitPO timingSubmit = timingSubmitMapper.selectById(timingSubmitId);
        if (timingSubmit == null) {
            log.warn("定时提交记录不存在: {}", timingSubmitId);
            return ExecuteOutcome.NOT_FOUND;
        }

        // 2. CAS 抢占：pending → executing
        // 20261015-chenweihua：改为条件更新抢占。
        // 原来这里是「if 状态不是 pending 就 return；否则 updateById 设成 executing」，
        // 属于先判断后更新：多实例并发时两个节点都会读到 pending、都通过检查、各自执行一遍，
        // 同一任务被自动审批两次、流程被推进两步。改为 CAS 后由数据库保证只有一个节点能抢到。
        int claimed = timingSubmitMapper.casPendingToExecuting(timingSubmitId, LocalDateTime.now());
        if (claimed == 0) {
            // 20261015-chenweihua：CAS 里带了 submit_time 到期条件，所以"没抢到"有三种可能，
            // 日志要分开说，否则排障时会把"还没到执行时间"误当成"被别人抢先了"。
            log.info("定时提交未执行: id={}, status={}, submitTime={}（可能未到执行时间、"
                            + "已被其他节点抢占、或状态已变更）",
                    timingSubmitId, timingSubmit.getStatus(), timingSubmit.getSubmitTime());
            return ExecuteOutcome.SKIPPED;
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

            // 处理失败（内部会按重试次数决定置为 pending 还是 failed）
            handleExecuteFailure(timingSubmit, e);
            timingSubmit.setUpdateTime(LocalDateTime.now());
            timingSubmitMapper.updateById(timingSubmit);
            executeCounter.incrementAndGet();
            return ExecuteOutcome.FAILED;
        }

        timingSubmit.setUpdateTime(LocalDateTime.now());
        timingSubmitMapper.updateById(timingSubmit);

        // 5. 更新计数器
        executeCounter.incrementAndGet();
        return ExecuteOutcome.EXECUTED;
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

            // 20261015：重试不再投递内存调度，改为把状态改回 pending 并把 submit_time 推后 1 分钟。
            // 下一轮 TimingSubmitTask 扫描会自然拾取到它（selectPendingSubmits 带 submit_time <= now 条件）。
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

        // 20261015：取消只改数据库状态。原先还要从本地 scheduledTasks 里 cancel 对应的
        // ScheduledFuture，内存调度删除后这一步不再需要——扫描路径看到 status 已不是 pending
        // 就不会拾取（selectPendingSubmits 带 status='pending' 条件），CAS 也会因状态不匹配返回 0。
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
     * 定时提交执行结果（20261015 新增）。
     * <p>把「真的执行了」与「没轮到执行」分开，供调度器正确计数——
     * 原实现返回 void，调度器只能把「CAS 抢失败后的静默返回」也计入成功。
     */
    public enum ExecuteOutcome {
        /** 记录不存在，可能是已被物理清理 */
        NOT_FOUND,
        /** 未到期、已被其他节点抢占或状态已变更，本轮未执行 */
        SKIPPED,
        /** 抢占成功且业务提交完成 */
        EXECUTED,
        /** 抢占成功但业务提交抛异常，已按重试策略处理 */
        FAILED
    }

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
