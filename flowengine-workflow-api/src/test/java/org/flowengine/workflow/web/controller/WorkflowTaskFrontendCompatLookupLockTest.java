package org.flowengine.workflow.web.controller;

import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.task.EngineTask;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * WorkflowTaskFrontendCompatController.lookupInstInfoByTaskId 行为锁定
 * （wfapi1 重构前先写先绿，端口化后仅替换 mock 类型与投影构造，断言一字不改）。
 *
 * <p>锁点：找不到任务返回 ["",""]、null 字段保留空串、引擎异常吞掉只记 warn。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("任务兼容控制器 taskId 反查实例信息")
@Tag("dev")
class WorkflowTaskFrontendCompatLookupLockTest {

    @Mock
    private FlowableEngineGateway flowableEngineService;

    @InjectMocks
    private WorkflowTaskFrontendCompatController controller;

    private String[] lookup(String taskId) throws Exception {
        Method m = WorkflowTaskFrontendCompatController.class
                .getDeclaredMethod("lookupInstInfoByTaskId", String.class);
        m.setAccessible(true);
        return (String[]) m.invoke(controller, taskId);
    }

    private static EngineTask task(String processInstanceId, String stepId) {
        return new EngineTask("t1", stepId, null, null, processInstanceId, null);
    }

    @Test
    @DisplayName("空白 taskId 直接返回双空串，不查引擎")
    void 空白taskId返回双空串() throws Exception {
        assertThat(lookup(null)).containsExactly("", "");
        assertThat(lookup(" ")).containsExactly("", "");
    }

    @Test
    @DisplayName("任务存在时取 processInstanceId 与 taskDefinitionKey")
    void 任务存在取双字段() throws Exception {
        when(flowableEngineService.findTaskById("t1")).thenReturn(task("pi-1", "step-1"));
        assertThat(lookup("t1")).containsExactly("pi-1", "step-1");
    }

    @Test
    @DisplayName("任务不存在返回双空串")
    void 任务不存在返回双空串() throws Exception {
        when(flowableEngineService.findTaskById("t1")).thenReturn(null);
        assertThat(lookup("t1")).containsExactly("", "");
    }

    @Test
    @DisplayName("任务字段为 null 时对应位保留空串")
    void 字段null保留空串() throws Exception {
        when(flowableEngineService.findTaskById("t1")).thenReturn(task(null, "step-1"));
        assertThat(lookup("t1")).containsExactly("", "step-1");
    }

    @Test
    @DisplayName("引擎查询抛异常时吞掉并返回双空串")
    void 引擎异常吞掉() throws Exception {
        when(flowableEngineService.findTaskById("t1")).thenThrow(new RuntimeException("engine down"));
        assertThat(lookup("t1")).containsExactly("", "");
    }
}