package org.flowengine.workflow.application.workflow.task;

import org.flowengine.workflow.application.workflow.service.TimingSubmitApplicationService;
import org.flowengine.workflow.domain.model.instance.TimingSubmit;
import org.flowengine.workflow.domain.repository.TimingSubmitRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * TimingSubmitTask 行为锁定（AD-002 第十批端口化先行）。
 *
 * <p>钉死迁移前行为：每轮 LIMIT 100、逐条交 executeTimingSubmit 分类计数、
 * 单条异常走 casExecutingToFailed 且不中断循环、扫描异常吞掉、null/空列表短路。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TimingSubmitTask 行为锁定（第十批）")
@Tag("dev")
class TimingSubmitTaskBehaviorLockTest {

    @Mock
    private TimingSubmitRepository timingSubmitRepository;

    @Mock
    private TimingSubmitApplicationService timingSubmitApplicationService;

    @InjectMocks
    private TimingSubmitTask task;

    private static TimingSubmit record(String id) {
        TimingSubmit po = new TimingSubmit();
        po.setId(id);
        return po;
    }

    @Test
    @DisplayName("扫描：LIMIT 100 口径，空列表不触达执行服务")
    void 扫描空列表短路() {
        when(timingSubmitRepository.findPendingSubmits(any(LocalDateTime.class), eq(100))).thenReturn(List.of());

        task.executeExpiredSubmits();

        verifyNoInteractions(timingSubmitApplicationService);
    }

    @Test
    @DisplayName("扫描：null 列表按空处理，不触达执行服务")
    void 扫描null列表短路() {
        when(timingSubmitRepository.findPendingSubmits(any(LocalDateTime.class), eq(100))).thenReturn(null);

        task.executeExpiredSubmits();

        verifyNoInteractions(timingSubmitApplicationService);
    }

    @Test
    @DisplayName("扫描：逐条交执行服务按 id 分派，三种结果均不触发失败标记")
    void 扫描逐条分派() {
        when(timingSubmitRepository.findPendingSubmits(any(LocalDateTime.class), eq(100)))
                .thenReturn(List.of(record("TS-1"), record("TS-2"), record("TS-3")));
        when(timingSubmitApplicationService.executeTimingSubmit("TS-1"))
                .thenReturn(TimingSubmitApplicationService.ExecuteOutcome.EXECUTED);
        when(timingSubmitApplicationService.executeTimingSubmit("TS-2"))
                .thenReturn(TimingSubmitApplicationService.ExecuteOutcome.SKIPPED);
        when(timingSubmitApplicationService.executeTimingSubmit("TS-3"))
                .thenReturn(TimingSubmitApplicationService.ExecuteOutcome.FAILED);

        task.executeExpiredSubmits();

        verify(timingSubmitApplicationService).executeTimingSubmit("TS-1");
        verify(timingSubmitApplicationService).executeTimingSubmit("TS-2");
        verify(timingSubmitApplicationService).executeTimingSubmit("TS-3");
        verify(timingSubmitRepository, never()).casExecutingToFailed(anyString(), any(), any());
    }

    @Test
    @DisplayName("扫描：单条异常 CAS 置 failed（failReason=异常 message），不中断后续记录")
    void 扫描单条异常标记失败() {
        when(timingSubmitRepository.findPendingSubmits(any(LocalDateTime.class), eq(100)))
                .thenReturn(List.of(record("TS-1"), record("TS-2")));
        when(timingSubmitApplicationService.executeTimingSubmit("TS-1"))
                .thenThrow(new RuntimeException("boom"));
        when(timingSubmitApplicationService.executeTimingSubmit("TS-2"))
                .thenReturn(TimingSubmitApplicationService.ExecuteOutcome.EXECUTED);
        when(timingSubmitRepository.casExecutingToFailed(eq("TS-1"), any(LocalDateTime.class), eq("boom")))
                .thenReturn(1);

        task.executeExpiredSubmits();

        verify(timingSubmitRepository).casExecutingToFailed(eq("TS-1"), any(LocalDateTime.class), eq("boom"));
        verify(timingSubmitApplicationService).executeTimingSubmit("TS-2");
    }

    @Test
    @DisplayName("扫描：失败标记命中 0 行不抛异常（状态已被改变，放弃覆盖）")
    void 失败标记零行不抛() {
        when(timingSubmitRepository.findPendingSubmits(any(LocalDateTime.class), eq(100)))
                .thenReturn(List.of(record("TS-1")));
        when(timingSubmitApplicationService.executeTimingSubmit("TS-1"))
                .thenThrow(new RuntimeException("boom"));
        when(timingSubmitRepository.casExecutingToFailed(eq("TS-1"), any(LocalDateTime.class), eq("boom")))
                .thenReturn(0);

        assertThatCode(() -> task.executeExpiredSubmits()).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("扫描：查询异常吞掉只记日志，不向调度线程上抛")
    void 扫描异常吞掉() {
        when(timingSubmitRepository.findPendingSubmits(any(LocalDateTime.class), anyInt()))
                .thenThrow(new RuntimeException("db down"));

        assertThatCode(() -> task.executeExpiredSubmits()).doesNotThrowAnyException();
        verifyNoInteractions(timingSubmitApplicationService);
    }
}