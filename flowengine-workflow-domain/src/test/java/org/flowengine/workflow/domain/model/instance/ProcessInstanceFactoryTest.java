package org.flowengine.workflow.domain.model.instance;

import org.flowengine.workflow.domain.model.definition.ProcessDefinition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link ProcessInstanceFactory} 映射契约测试。
 *
 * <p>这里锁定创建流程实例所需的最小字段，防止后续重构时静默丢失租户、定义或业务数据。</p>
 */
@Tag("dev")
@Tag("local")
class ProcessInstanceFactoryTest {

    @Test
    @DisplayName("根据流程定义创建运行中的实例")
    void shouldCreateRunningInstanceFromDefinition() {
        ProcessDefinition definition = ProcessDefinition.builder()
                .id("definition-1")
                .key("leave-process")
                .name("请假流程")
                .description("员工请假审批")
                .tenantId("tenant-1")
                .build();
        Map<String, Object> variables = new HashMap<>();
        variables.put("days", 3);

        ProcessInstance instance = ProcessInstanceFactory.create(
                definition, "leave-20260727", variables, "user-1");

        assertThat(instance.getProcessDefinitionId()).isEqualTo("definition-1");
        assertThat(instance.getProcessDefinitionKey()).isEqualTo("leave-process");
        assertThat(instance.getBusinessKey()).isEqualTo("leave-20260727");
        assertThat(instance.getName()).isEqualTo("请假流程");
        assertThat(instance.getDescription()).isEqualTo("员工请假审批");
        assertThat(instance.getStartUserId()).isEqualTo("user-1");
        assertThat(instance.getTenantId()).isEqualTo("tenant-1");
        assertThat(instance.getVariables()).isSameAs(variables);
        assertThat(instance.getStatus()).isEqualTo(ProcessInstance.STATUS_RUNNING);
    }
}
