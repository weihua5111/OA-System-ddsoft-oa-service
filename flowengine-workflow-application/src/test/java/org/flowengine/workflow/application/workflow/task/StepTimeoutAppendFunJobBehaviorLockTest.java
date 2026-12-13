package org.flowengine.workflow.application.workflow.task;

import org.flowengine.workflow.application.workflow.service.SubmitPostProcessService;
import org.flowengine.workflow.domain.model.step.StepTimeoutFired;
import org.flowengine.workflow.domain.repository.StepTimeoutFiredRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link StepTimeoutAppendFunJob} 行为锁定测试（AD-002 第十二批端口化）。
 *
 * <p>端口化前以 Mapper 为边界先写先绿，端口化后仅把 mock 边界换成 StepTimeoutFiredRepository，
 * 断言逐字不动：候选为 null/空直接返回不触发；insertIfAbsent 返回 0（其它实例已抢占）跳过不触发；
 * 触发参数逐字（instId/stepId/stepTimeOut/null/system）；单条触发异常被吞掉并继续下一条；
 * selectTimeoutCandidates 抛异常整轮被吞掉，任务不向外抛出。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("StepTimeoutAppendFunJob 行为锁定")
@Tag("dev")
class StepTimeoutAppendFunJobBehaviorLockTest {

    @Mock
    private StepTimeoutFiredRepository stepTimeoutFiredRepository;
    @Mock
    private SubmitPostProcessService submitPostProcessService;

    private StepTimeoutAppendFunJob job;

    private StepTimeoutAppendFunJob job() {
        if (job == null) {
            job = new StepTimeoutAppendFunJob(stepTimeoutFiredRepository, submitPostProcessService);
        }
        return job;
    }

    private static StepTimeoutFired candidate(String instId, String stepId) {
        StepTimeoutFired po = new StepTimeoutFired();
        po.setInstId(instId);
        po.setStepId(stepId);
        return po;
    }

    @Test
    @DisplayName("候选为 null 或空列表：直接返回，不触发也不占位")
    void 候选为空直接返回() {
        when(stepTimeoutFiredRepository.findTimeoutCandidates()).thenReturn(null);
        assertThatCode(() -> job().scanTimeoutSteps()).doesNotThrowAnyException();

        when(stepTimeoutFiredRepository.findTimeoutCandidates()).thenReturn(List.of());
        job().scanTimeoutSteps();

        verify(stepTimeoutFiredRepository, never()).insertIfAbsent(anyString(), anyString());
        verifyNoInteractions(submitPostProcessService);
    }

    @Test
    @DisplayName("抢占成功逐字触发：instId/stepId/stepTimeOut/null/system")
    void 抢占成功逐字触发附加操作() {
        when(stepTimeoutFiredRepository.findTimeoutCandidates())
                .thenReturn(List.of(candidate("i-1", "s-1")));
        when(stepTimeoutFiredRepository.insertIfAbsent("i-1", "s-1")).thenReturn(1);

        job().scanTimeoutSteps();

        verify(submitPostProcessService).triggerAppendFun(
                eq("i-1"), eq("s-1"), eq(SubmitPostProcessService.APPEND_FUN_STEP_TIMEOUT),
                any(), eq("system"));
    }

    @Test
    @DisplayName("insertIfAbsent 返回 0：跳过该条，不触发")
    void 抢占失败跳过() {
        when(stepTimeoutFiredRepository.findTimeoutCandidates())
                .thenReturn(List.of(candidate("i-1", "s-1")));
        when(stepTimeoutFiredRepository.insertIfAbsent("i-1", "s-1")).thenReturn(0);

        job().scanTimeoutSteps();

        verifyNoInteractions(submitPostProcessService);
    }

    @Test
    @DisplayName("单条触发异常被吞掉并继续处理下一条")
    void 单条异常不中断整轮() {
        when(stepTimeoutFiredRepository.findTimeoutCandidates())
                .thenReturn(List.of(candidate("i-1", "s-1"), candidate("i-2", "s-2")));
        when(stepTimeoutFiredRepository.insertIfAbsent(anyString(), anyString())).thenReturn(1);
        org.mockito.Mockito.doThrow(new RuntimeException("boom"))
                .when(submitPostProcessService)
                .triggerAppendFun(eq("i-1"), eq("s-1"), anyString(), any(), anyString());

        assertThatCode(() -> job().scanTimeoutSteps()).doesNotThrowAnyException();

        verify(submitPostProcessService, times(2)).triggerAppendFun(
                anyString(), anyString(), eq("stepTimeOut"), any(), eq("system"));
    }

    @Test
    @DisplayName("候选扫描抛异常：整轮被吞掉，任务不向外抛出")
    void 扫描异常被吞掉() {
        when(stepTimeoutFiredRepository.findTimeoutCandidates())
                .thenThrow(new RuntimeException("db down"));

        assertThatCode(() -> job().scanTimeoutSteps()).doesNotThrowAnyException();

        ArgumentCaptor<String> unused = ArgumentCaptor.forClass(String.class);
        verify(submitPostProcessService, never()).triggerAppendFun(
                unused.capture(), unused.capture(), unused.capture(), unused.capture(), unused.capture());
    }
}
