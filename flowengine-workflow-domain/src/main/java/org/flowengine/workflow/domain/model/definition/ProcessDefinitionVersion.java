package org.flowengine.workflow.domain.model.definition;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程定义版本快照领域模型
 * 对应 fe_wf_process_definition 表，承载 ADR-0010 版本化快照全量字段
 *
 * @author weihua
 * @date 2026-09-04
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessDefinitionVersion {

    /** 主键 */
    private Long id;

    /** Flowable 流程定义 ID（act_re_procdef.id_） */
    private String definitionId;

    /** 流程定义 Key */
    private String definitionKey;

    /** 流程名称 */
    private String name;

    /** 版本号 */
    private Integer version;

    private String categoryId;
    private String description;
    private String bpmnResourceName;
    private String diagramResourceName;
    private String formKey;
    private String formType;
    private Integer suspensionState;
    private Integer startableInTaskList;
    private LocalDateTime deploymentTime;
    private String tenantId;

    // ==================== ADR-0010 版本化快照字段 ====================

    /** 关联的 fe_wf_model.id */
    private Long modelId;

    /** 冗余 fe_wf_model.model_key */
    private String modelKey;

    /** Flowable deployment_id */
    private String deploymentId;

    /** BPMN XML 完整快照 */
    private String bpmnXmlSnapshot;

    /** 全部 step_settings JSON 数组 */
    private String stepSettingsSnapshot;

    /** 全部 step_definition JSON 数组 */
    private String stepDefinitionsSnapshot;

    /** 全部表单定义 JSON */
    private String formConfigsSnapshot;

    /** 全部按钮配置 JSON */
    private String buttonConfigsSnapshot;

    /** 人员规则 JSON */
    private String participantRulesSnapshot;

    /** 定时规则 JSON */
    private String timingRulesSnapshot;

    /** 引导配置 JSON */
    private String guideConfigSnapshot;

    /** 全量快照 SHA-256 */
    private String snapshotHash;

    /** 发布时间 */
    private LocalDateTime publishedTime;

    /** 发布操作人 */
    private String publishedBy;

    /** 引用此 version 的实例数 */
    private Integer instanceCount;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 创建人 */
    private String createBy;

    /** 更新人 */
    private String updateBy;

    /** 删除标志 */
    private Integer delFlag;
}
