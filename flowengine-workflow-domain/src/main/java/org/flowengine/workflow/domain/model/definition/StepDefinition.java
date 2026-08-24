package org.flowengine.workflow.domain.model.definition;

import lombok.Data;
import lombok.Builder;

/**
 * 步骤定义领域模型
 */
@Data
@Builder
public class StepDefinition {

    private String id;
    private String processDefinitionId;
    private String stepKey;
    private String stepName;
    private String stepType;
    private String assigneeType;
    private String assigneeExpression;
    private String candidateUsers;
    private String candidateGroups;
    private String formKey;
    private String formType;
    private Integer priority;
    private Integer timeout;
    private String notification;
    private String allowBack;
    private String allowReject;
    private String allowDelegate;
    private String allowTransfer;
    private String allowCallback;
    private String autoComplete;
    private String skipExpression;
    private String nextSteps;
    private String script;
    private String extension;
}
