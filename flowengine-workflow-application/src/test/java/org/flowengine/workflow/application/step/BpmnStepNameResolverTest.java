package org.flowengine.workflow.application.step;

import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link BpmnStepNameResolver} 行为锁定测试（AD-002 第四批端口化先行）。
 *
 * <p>锁住：BPMN 只认 bpmn: 前缀任务节点、无 name 节点跳过、同 id 保留首个；
 * model_step_json 顶层 stepId/stepName 对扫描；数字 ID 先按主键查、
 * 未命中或非数字回退 model_key 查询取首行；任何失败返回空 Map 不返回 null。
 * 端口化只允许替换注入类型（WorkflowModelMapper→WorkflowModelRepository），断言不得改动。
 *
 * <p><b>注意</b>：源码注释称「BPMN 优先，同名不覆盖」，但实现是两次 putAll，
 * 缓存后放会覆盖 BPMN 同名——本测试按实际行为锁定（缓存覆盖），该疑似存量 bug 只报不动。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("BpmnStepNameResolver 行为锁定")
@Tag("dev")
class BpmnStepNameResolverTest {

    @Mock
    private WorkflowModelRepository workflowModelRepository;

    @InjectMocks
    private BpmnStepNameResolver resolver;

    private static WorkflowModel model(String bpmnXml, String stepJson) {
        return WorkflowModel.builder().bpmnXml(bpmnXml).modelStepJson(stepJson).build();
    }

    @Test
    @DisplayName("definitionId 空白返回空 Map，不查库")
    void blank_id_should_return_empty_map() {
        assertThat(resolver.resolveStepNames(null)).isEmpty();
        assertThat(resolver.resolveStepNames("  ")).isEmpty();
        verifyNoInteractions(workflowModelRepository);
    }

    @Test
    @DisplayName("数字 ID 走 findById；只解析 bpmn: 前缀任务节点，无 name 跳过，同 id 保留首个")
    void numeric_id_should_parse_bpmn_names() {
        String xml = "<bpmn:userTask id=\"Activity_1\" name=\"申请填单\"/>"
                + "<bpmn:task id=\"Activity_2\" name=\"复核\"/>"
                + "<bpmn:serviceTask id=\"Activity_3\" name=\"归档\"/>"
                + "<userTask id=\"Activity_4\" name=\"无前缀不认\"/>"
                + "<bpmn:userTask id=\"Activity_5\"/>"
                + "<bpmn:startEvent id=\"StartEvent_1\" name=\"开始\"/>"
                + "<bpmn:userTask id=\"Activity_1\" name=\"重复ID后者忽略\"/>";
        when(workflowModelRepository.findById(123L)).thenReturn(Optional.of(model(xml, null)));

        Map<String, String> names = resolver.resolveStepNames("123");

        assertThat(names).containsOnlyKeys("Activity_1", "Activity_2", "Activity_3");
        assertThat(names.get("Activity_1")).isEqualTo("申请填单");
        assertThat(names.get("Activity_2")).isEqualTo("复核");
        assertThat(names.get("Activity_3")).isEqualTo("归档");
        verify(workflowModelRepository, never()).findFirstByModelKey(anyString());
    }

    @Test
    @DisplayName("model_step_json 补充 StartEvent 名；同 id 时缓存后放覆盖 BPMN（按实际行为锁定）")
    void cached_json_should_supplement_and_override_same_id() {
        String xml = "<bpmn:userTask id=\"Activity_1\" name=\"BPMN名\"/>";
        String json = "[{\"stepId\":\"StartEvent_1\",\"stepName\":\"开始事件\"},"
                + "{\"stepId\":\"Activity_1\",\"stepName\":\"缓存名\"}]";
        when(workflowModelRepository.findById(123L)).thenReturn(Optional.of(model(xml, json)));

        Map<String, String> names = resolver.resolveStepNames("123");

        assertThat(names.get("StartEvent_1")).isEqualTo("开始事件");
        // 实现为 names.putAll(cached) 后放覆盖，与注释「BPMN 优先」不符——锁定实际行为
        assertThat(names.get("Activity_1")).isEqualTo("缓存名");
    }

    @Test
    @DisplayName("非数字 ID（model_key）不查主键，走 findFirstByModelKey 取首行")
    void non_numeric_id_should_query_by_key() {
        String xml = "<bpmn:userTask id=\"Activity_1\" name=\"填单\"/>";
        when(workflowModelRepository.findFirstByModelKey("model_7fcc0acc336e4fbd"))
                .thenReturn(Optional.of(model(xml, null)));

        Map<String, String> names = resolver.resolveStepNames("model_7fcc0acc336e4fbd");

        assertThat(names).containsEntry("Activity_1", "填单");
        verify(workflowModelRepository, never()).findById(anyLong());
    }

    @Test
    @DisplayName("数字 ID 未命中时回退 key 查询（以数字串为 key）")
    void numeric_miss_should_fallback_to_key() {
        when(workflowModelRepository.findById(123L)).thenReturn(Optional.empty());
        when(workflowModelRepository.findFirstByModelKey("123")).thenReturn(Optional.empty());

        assertThat(resolver.resolveStepNames("123")).isEmpty();
        verify(workflowModelRepository).findFirstByModelKey("123");
    }

    @Test
    @DisplayName("两路都未命中或查询抛异常时返回空 Map（不返回 null，不上抛）")
    void miss_or_failure_should_return_empty_map() {
        when(workflowModelRepository.findFirstByModelKey("model_x")).thenReturn(Optional.empty());
        assertThat(resolver.resolveStepNames("model_x")).isEmpty();

        when(workflowModelRepository.findById(9L)).thenThrow(new RuntimeException("db down"));
        assertThat(resolver.resolveStepNames("9")).isEmpty();
    }

    @Test
    @DisplayName("needsBackfill：空名/名等于 ID 需回填；自定义名保留；stepId 空白不回填")
    void needsBackfill_rules() {
        assertThat(resolver.needsBackfill("Activity_1", null)).isTrue();
        assertThat(resolver.needsBackfill("Activity_1", " ")).isTrue();
        assertThat(resolver.needsBackfill("Activity_1", "Activity_1")).isTrue();
        assertThat(resolver.needsBackfill("Activity_1", " Activity_1 ")).isTrue();
        assertThat(resolver.needsBackfill("Activity_1", "财务复核")).isFalse();
        assertThat(resolver.needsBackfill(null, null)).isFalse();
        assertThat(resolver.needsBackfill(" ", null)).isFalse();
    }
}