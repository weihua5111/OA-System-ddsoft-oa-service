package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程定义持久化对象
 *
 * <p>20260724-扩展（ADR-0010 流程定义版本化快照）：
 * <ul>
 *   <li>新增 model_id / model_key / deployment_id 关联字段</li>
 *   <li>新增 9 个 JSON 快照列（bpmn_xml_snapshot / step_settings_snapshot 等）</li>
 *   <li>新增 snapshot_hash 哈希 / published_time / published_by / instance_count</li>
 *   <li>原 definitionId 字段保留（指向 Flowable act_re_procdef.id_）</li>
 * </ul>
 *
 * @author weihua
 * @since 2026-07-24
 */
@Data
@TableName("fe_wf_process_definition")
public class ProcessDefinitionPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** Flowable 流程定义 ID（= act_re_procdef.id_） */
    private String definitionId;

    /** 流程定义 Key（= fe_wf_model.model_key） */
    private String definitionKey;

    /** 流程名称 */
    private String name;

    /** 版本号（同 model_key 自增；1, 2, 3...） */
    private Integer version;

    private String categoryId;
    private String description;

    /** Flowable 部署资源名 */
    private String bpmnResourceName;
    private String diagramResourceName;
    private String formKey;
    private String formType;
    private Integer suspensionState;
    private Integer startableInTaskList;
    private LocalDateTime deploymentTime;
    private String tenantId;

    // ==================== 20260724 新增字段（ADR-0010） ====================

    /** 关联的 fe_wf_model.id；保留可追溯性 */
    @TableField("model_id")
    private Long modelId;

    /** 冗余 fe_wf_model.model_key，便于按 key 反查最新 version */
    @TableField("model_key")
    private String modelKey;

    /** Flowable deployment_id；关联 act_re_deployment */
    @TableField("deployment_id")
    private String deploymentId;

    /** BPMN XML 完整快照（启动那一刻冻结） */
    @TableField("bpmn_xml_snapshot")
    private String bpmnXmlSnapshot;

    /** 全部 step_settings JSON 数组 */
    @TableField("step_settings_snapshot")
    private String stepSettingsSnapshot;

    /** 全部 step_definition JSON 数组 */
    @TableField("step_definitions_snapshot")
    private String stepDefinitionsSnapshot;

    /** 全部表单定义 JSON（formList + fields） */
    @TableField("form_configs_snapshot")
    private String formConfigsSnapshot;

    /** 全部按钮配置 JSON */
    @TableField("button_configs_snapshot")
    private String buttonConfigsSnapshot;

    /** fe_wf_process_authority 全部行 JSON（人员规则） */
    @TableField("participant_rules_snapshot")
    private String participantRulesSnapshot;

    /** fe_wf_timing_submit_rule 全部行 JSON（定时规则） */
    @TableField("timing_rules_snapshot")
    private String timingRulesSnapshot;

    /** fe_wf_guide_config + fe_wf_guide_step JSON（引导配置） */
    @TableField("guide_config_snapshot")
    private String guideConfigSnapshot;

    /** 全量快照 SHA-256（用于快速比对是否变更） */
    @TableField("snapshot_hash")
    private String snapshotHash;

    /** 流程版本发布时间 */
    @TableField("published_time")
    private LocalDateTime publishedTime;

    /** 流程版本发布操作人 */
    @TableField("published_by")
    private String publishedBy;

    /** 当前引用此 version 的实例数（缓存，加速删除校验） */
    @TableField("instance_count")
    private Integer instanceCount;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;

    // ==================== 原有字段（保留）====================

    private String createBy;
    private String updateBy;
    private Integer delFlag;
}
