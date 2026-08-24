package org.flowengine.workflow.domain.model.instance;

import lombok.Data;
import lombok.Builder;
import org.flowengine.workflow.domain.model.definition.ProcessDefinition;
import java.util.Map;

/**
 * 流程实例工厂
 */
public class ProcessInstanceFactory {

    public static ProcessInstance create(ProcessDefinition definition, String businessKey,
                                        Map<String, Object> variables, String startUserId) {
        return ProcessInstance.builder()
                .processDefinitionId(definition.getId())
                .processDefinitionKey(definition.getKey())
                .businessKey(businessKey)
                .name(definition.getName())
                .description(definition.getDescription())
                .status(ProcessInstance.STATUS_RUNNING)
                .startUserId(startUserId)
                .variables(variables)
                .tenantId(definition.getTenantId())
                .build();
    }
}
