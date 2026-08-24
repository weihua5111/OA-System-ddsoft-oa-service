package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 步骤定义持久化对象
 */
@Data
@TableName("fe_wf_step_definition")
public class StepDefinitionPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String stepId;
    private String definitionId;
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
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
