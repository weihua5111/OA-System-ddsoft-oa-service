package org.flowengine.workflow.domain.model.instance;

import lombok.Data;
import lombok.Builder;

/**
 * 流程实例草稿领域模型
 */
@Data
@Builder
public class ProcessInstanceDraft {

    private Long id;
    private String processDefinitionKey;
    private String businessKey;
    private String formData;
    private String draftData;
    private String createUser;
    private Long tenantId;
}
