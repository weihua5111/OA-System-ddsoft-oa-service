package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.TimingSubmitMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitPO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 定时提交 CAS 抢占语义单元测试。
 *
 * <p>开发时间：2026-10-15
 * 作者：chenweihua
 *
 * <p>背景：定时提交原先走「先 select 判状态、再 updateById」的两步写法，
 * 多实例部署时会同时通过状态检查、各自执行一遍，同一任务被自动审批两次。
 * 修复后改为 {@code TimingSubmitMapper#casPendingToExecuting} 条件更新抢占。
 *
 * <p>本测试锁定三条不变量，任何一条被破坏都说明抢占语义退化了：
 * <ol>
 *   <li><b>抢到才执行</b>：CAS 返回 1 时才允许调用 {@code completeTask} 等副作用；</li>
 *   <li><b>抢不到必须上报 SKIPPED</b>：不能静默返回，否则调度器的成功计数会把"未执行"算成"已执行"；</li>
 *   <li><b>并发只放行一个</b>：N 个线程同时抢同一条记录，只有 1 个能通过，其余全部 SKIPPED。</li>
 * </ol>
 *
 * <p>注意：这里用 Mockito 模拟 CAS 的返回值来验证「调用方的分支是否写对」，
 * 真实 SQL 的原子性由数据库的行锁保证（{@code UPDATE ... WHERE status='pending'}），
 * 属于集成测试范畴，不在本用例覆盖范围内。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
@DisplayName("定时提交 CAS 抢占")
class TimingSubmitApplicationServiceCasTest {

    @Mock
    private TimingSubmitMapper timingSubmitMapper;

    @Mock
    private InstStepMapper instStepMapper;

    @Mock
    private FlowableEngineService flowableEngineService;

    @Mock
    private ProcessSubmitApplicationService processSubmitApplicationService;

    @Mock
    private SendMsgApplicationService sendMsgApplicationService;

    @Mock
    private OpinionMapper opinionMapper;

    @InjectMocks
    private TimingSubmitApplicationService service;

    private TimingSubmitPO pendingRecord;

    @BeforeEach
    void setUp() {
        pendingRecord = new TimingSubmitPO();
        pendingRecord.setId("TS-1001");
        pendingRecord.setTaskId("TASK-2001");
        pendingRecord.setInstId("INST-3001");
        pendingRecord.setStepId("STEP-4001");
        pendingRecord.setStatus(TimingSubmitApplicationService.STATUS_PENDING);
        // 到期时间设为过去，模拟"已到执行时刻"
        pendingRecord.setSubmitTime(LocalDateTime.now().minusMinutes(1));
        pendingRecord.setDelFlag(0);
        pendingRecord.setRetryCount(0);
    }

    @Test
    @DisplayName("记录不存在：返回 NOT_FOUND 且不尝试抢占")
    void shouldReturnNotFoundWhenRecordMissing() {
        when(timingSubmitMapper.selectById("TS-NONE")).thenReturn(null);

        TimingSubmitApplicationService.ExecuteOutcome outcome =
                service.executeTimingSubmit("TS-NONE");

        assertEquals(TimingSubmitApplicationService.ExecuteOutcome.NOT_FOUND, outcome);
        // 记录都没有，不应发出任何 CAS 或提交动作
        verify(timingSubmitMapper, never()).casPendingToExecuting(anyString(), any());
        verify(flowableEngineService, never()).completeTask(anyString(), any());
    }

    @Test
    @DisplayName("CAS 未抢到：返回 SKIPPED，不得触达任何提交副作用")
    void shouldSkipWhenCasFails() {
        when(timingSubmitMapper.selectById("TS-1001")).thenReturn(pendingRecord);
        // 模拟「未到期 / 已被其他节点抢占 / 状态已变更」——数据库条件更新命中 0 行
        when(timingSubmitMapper.casPendingToExecuting(eq("TS-1001"), any(LocalDateTime.class)))
                .thenReturn(0);

        TimingSubmitApplicationService.ExecuteOutcome outcome =
                service.executeTimingSubmit("TS-1001");

        // 必须显式上报 SKIPPED：原实现是静默 return，调度器无法区分"没执行"与"执行成功"
        assertEquals(TimingSubmitApplicationService.ExecuteOutcome.SKIPPED, outcome,
                "抢不到 CAS 必须返回 SKIPPED，否则调度器统计会把未执行计入成功");
        // 抢不到就绝不能往下走：不写意见、不推进流程、不回写状态
        verify(flowableEngineService, never()).completeTask(anyString(), any());
        verify(opinionMapper, never()).insert(any(org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO.class));
        verify(timingSubmitMapper, never()).updateById(any(TimingSubmitPO.class));
    }

    @Test
    @DisplayName("CAS 抢到：推进到 executing 并返回 EXECUTED")
    void shouldExecuteWhenCasWins() {
        when(timingSubmitMapper.selectById("TS-1001")).thenReturn(pendingRecord);
        when(timingSubmitMapper.casPendingToExecuting(eq("TS-1001"), any(LocalDateTime.class)))
                .thenReturn(1);
        // 任务仍然存在，可供提交
        org.flowable.task.api.Task task = mock(org.flowable.task.api.Task.class);
        when(flowableEngineService.getTaskById("TASK-2001")).thenReturn(task);

        TimingSubmitApplicationService.ExecuteOutcome outcome =
                service.executeTimingSubmit("TS-1001");

        assertEquals(TimingSubmitApplicationService.ExecuteOutcome.EXECUTED, outcome);
        verify(flowableEngineService, times(1)).completeTask(eq("TASK-2001"), any());
        // 执行成功后状态应回写为 completed
        assertEquals(TimingSubmitApplicationService.STATUS_COMPLETED, pendingRecord.getStatus());
        verify(timingSubmitMapper, times(1)).updateById(any(TimingSubmitPO.class));
    }

    @Test
    @DisplayName("并发抢占：同一记录 N 个线程只有 1 个能通过 CAS")
    void shouldAllowOnlyOneWinnerUnderConcurrency() throws Exception {
        final int threads = 16;
        when(timingSubmitMapper.selectById("TS-1001")).thenReturn(pendingRecord);

        // 用原子量模拟数据库的 CAS 语义：自增前的值为 0 的那一次才算抢到（其余返回 0）
        AtomicInteger claimCounter = new AtomicInteger(0);
        when(timingSubmitMapper.casPendingToExecuting(eq("TS-1001"), any(LocalDateTime.class)))
                .thenAnswer(invocation -> claimCounter.getAndIncrement() == 0 ? 1 : 0);

        org.flowable.task.api.Task task = mock(org.flowable.task.api.Task.class);
        when(flowableEngineService.getTaskById("TASK-2001")).thenReturn(task);

        AtomicInteger executed = new AtomicInteger(0);
        AtomicInteger skipped = new AtomicInteger(0);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneGate = new CountDownLatch(threads);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            for (int i = 0; i < threads; i++) {
                pool.submit(() -> {
                    try {
                        startGate.await(); // 所有线程同时放闸，最大化竞争
                        TimingSubmitApplicationService.ExecuteOutcome outcome =
                                service.executeTimingSubmit("TS-1001");
                        if (outcome == TimingSubmitApplicationService.ExecuteOutcome.EXECUTED) {
                            executed.incrementAndGet();
                        } else if (outcome == TimingSubmitApplicationService.ExecuteOutcome.SKIPPED) {
                            skipped.incrementAndGet();
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        doneGate.countDown();
                    }
                });
            }
            startGate.countDown();
            assertTrue(doneGate.await(10, TimeUnit.SECONDS), "并发用例超时，可能存在死锁");
        } finally {
            pool.shutdownNow();
        }

        assertEquals(1, executed.get(), "同一条记录在并发下只允许被一个线程抢到");
        assertEquals(threads - 1, skipped.get(), "其余线程必须全部以 SKIPPED 结束，不得静默执行");
        verify(flowableEngineService, times(1)).completeTask(eq("TASK-2001"), any());
    }
}
