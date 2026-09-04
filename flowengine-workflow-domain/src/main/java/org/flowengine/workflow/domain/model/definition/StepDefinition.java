package org.flowengine.workflow.domain.model.definition;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * 步骤定义领域模型
 * 对应 fe_wf_step_definition 表
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StepDefinition {

    /** 主键 */
    private Long id;

    /** 步骤ID */
    private String stepId;

    /** 流程定义ID */
    private String definitionId;

    /** 步骤键 */
    private String stepKey;

    /** 步骤名称 */
    private String stepName;

    /** 步骤类型 */
    private String stepType;

    /** 指派人类型 */
    private String assigneeType;

    /** 指派人表达式 */
    private String assigneeExpression;

    /** 候选用户 */
    private String candidateUsers;

    /** 候选组 */
    private String candidateGroups;

    /** 表单键 */
    private String formKey;

    /** 表单类型 */
    private String formType;

    /** 优先级 */
    private Integer priority;

    /** 超时时间 */
    private Integer timeout;

    /** 通知 */
    private String notification;

    /** 允许回退 */
    private String allowBack;

    /** 允许拒绝 */
    private String allowReject;

    /** 允许委派 */
    private String allowDelegate;

    /** 允许转办 */
    private String allowTransfer;

    /** 允许回调 */
    private String allowCallback;

    /** 自动完成 */
    private String autoComplete;

    /** 跳过表达式 */
    private String skipExpression;

    /** 下一步 */
    private String nextSteps;

    /** 脚本 */
    private String script;

    /** 扩展 */
    private String extension;

    /** 租户ID */
    private String tenantId;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志 */
    private Integer delFlag;
}
