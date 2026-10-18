package org.flowengine.workflow.domain.model.definition;

import lombok.Data;
import lombok.Builder;
import java.time.LocalDateTime;

/**
 * 流程定义领域模型
 */
@Data
@Builder
public class ProcessDefinition {

    private String id;
    private String key;
    private String name;
    private Integer version;
    /** 分类业务ID，指向 fe_wf_category.id（bigint） */
    private Long categoryId;
    private String description;
    private String deploymentId;
    private String bpmnResourceName;
    private String diagramResourceName;
    private String formKey;
    private String formType;
    private boolean isSuspended;
    private boolean isStartableInTaskList;
    private LocalDateTime deploymentTime;
    private String tenantId;

    public boolean isActive() {
        return !isSuspended;
    }

    public String getDefinitionKey() {
        return key;
    }

    public String getVersionString() {
        return version != null ? String.valueOf(version) : "1";
    }
}
