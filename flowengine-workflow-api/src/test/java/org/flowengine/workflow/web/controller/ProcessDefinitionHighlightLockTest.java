package org.flowengine.workflow.web.controller;

import org.flowengine.common.core.domain.R;
import org.flowengine.workflow.application.workflow.service.ProcessDefinitionApplicationService;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.EngineHistoricActivity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * ProcessDefinitionController.highlightProcess 行为锁定（wfapi1 重构前先写先绿）。
 *
 * <p>锁点：历史/运行节点合并去重顺序（LinkedHashSet）、payload 键序、
 * 空 instId 分支零引擎调用、双 ID 均空失败文案。
 * 改绑 FlowableEngineGateway 后仅替换 mock 类型与投影构造，断言一字不改。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ProcessDefinitionController 流程图高亮")
@Tag("dev")
class ProcessDefinitionHighlightLockTest {

    @Mock
    private ProcessDefinitionApplicationService processDefinitionApplicationService;
    @Mock
    private FlowableEngineGateway flowableEngineService;

    @InjectMocks
    private ProcessDefinitionController controller;

    private static EngineHistoricActivity activity(String id) {
        return new EngineHistoricActivity(id, "userTask", null, null, null);
    }

    @Test
    @DisplayName("双 ID 均空时失败文案「流程定义ID为空」")
    void 双ID均空失败() {
        R<Map<String, Object>> r = controller.highlightProcess(null, " ", null);
        assertThat(r.getCode()).isEqualTo(500);
        assertThat(r.getMsg()).isEqualTo("流程定义ID为空");
    }

    @Test
    @DisplayName("instId 为空时高亮/时间线全空且零引擎调用")
    void instId为空零引擎调用() {
        when(processDefinitionApplicationService.getDefinitionSvg("d1")).thenReturn("<svg/>");
        R<Map<String, Object>> r = controller.highlightProcess("d1", null, null);
        Map<String, Object> payload = r.getData();
        assertThat(payload.get("highlightActivities")).isEqualTo(List.of());
        assertThat(payload.get("currentActivities")).isEqualTo(List.of());
        assertThat(payload.get("historyActivities")).isEqualTo(List.of());
        assertThat(payload.get("historyTimeline")).isEqualTo(List.of());
        assertThat(payload.get("runningTimeline")).isEqualTo(List.of());
        assertThat(payload.get("definitionId")).isEqualTo("d1");
        assertThat(payload.get("svg")).isEqualTo("<svg/>");
        verifyNoInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("历史与运行节点合并去重保持先后顺序，payload 键序逐字保持")
    void 合并去重顺序与键序() {
        when(processDefinitionApplicationService.getDefinitionSvg("i1")).thenReturn("<svg/>");
        EngineHistoricActivity a1 = activity("a1");
        EngineHistoricActivity a2 = activity("a2");
        when(flowableEngineService.getHistoricActiveActivities("i1"))
                .thenReturn(List.of(a1, a2));
        when(flowableEngineService.getRunningActiveActivities("i1"))
                .thenReturn(List.of("a2", "a3"));
        List<Map<String, Object>> historyTimeline = List.of(Map.of("taskId", "t0"));
        List<Map<String, Object>> runningTimeline = List.of(Map.of("taskId", "t1"));
        when(flowableEngineService.getHistoricTaskTimeline("i1")).thenReturn(historyTimeline);
        when(flowableEngineService.getRunningTaskTimeline("i1")).thenReturn(runningTimeline);

        R<Map<String, Object>> r = controller.highlightProcess(null, null, "i1");
        Map<String, Object> payload = r.getData();
        assertThat(payload.keySet()).containsExactly(
                "definitionId", "instId", "svg", "highlightActivities", "currentActivities",
                "historyActivities", "historyTimeline", "runningTimeline", "callbackUrl", "rollbackUrl");
        assertThat(payload.get("definitionId")).isEqualTo("i1");
        assertThat(payload.get("instId")).isEqualTo("i1");
        assertThat(payload.get("highlightActivities")).isEqualTo(List.of("a1", "a2", "a3"));
        assertThat(payload.get("historyActivities")).isEqualTo(List.of("a1", "a2"));
        assertThat(payload.get("currentActivities")).isEqualTo(List.of("a2", "a3"));
        assertThat(payload.get("historyTimeline")).isSameAs(historyTimeline);
        assertThat(payload.get("runningTimeline")).isSameAs(runningTimeline);
        assertThat(payload.get("callbackUrl")).isEqualTo("/workflow/workflow/business-diagram/node/callback");
        assertThat(payload.get("rollbackUrl")).isEqualTo("/workflow/workflow/business-diagram/node/callback");
    }

    @Test
    @DisplayName("definitionId 优先于 procId，procId 优先于 instId 作为 definitionId 口径")
    void definitionId优先级() {
        when(processDefinitionApplicationService.getDefinitionSvg("d1")).thenReturn("<svg/>");
        R<Map<String, Object>> r = controller.highlightProcess("d1", "p1", "i1");
        assertThat(r.getData().get("definitionId")).isEqualTo("d1");
        assertThat(r.getData().get("instId")).isEqualTo("i1");
    }
}