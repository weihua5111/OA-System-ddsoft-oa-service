package org.flowengine.form.api.formdata.dto;

import lombok.Data;

/**
 * 20260723-表单数据保存请求 DTO
 *
 * 前端暂存/提交时用
 * @author 陈伟华
 */
@Data
public class SaveFormDataRequest {

    /** 流程实例 ID */
    private String instId;

    /** 流程定义 ID（可选） */
    private String procId;

    /** 流程 KEY（可选） */
    private String procKey;

    /** 当前任务 ID（可选） */
    private String taskId;

    /**
     * 20260724-新增：当前步骤定义 ID（BPMN userTask key，如 Activity_1ml6pmh）
     *
     * 用途：与 shareStepId 配合，判定本步骤是"独立保存"还是"共享到源步骤"。
     * 推荐从 profile.formConfig.formList[0].currentStepId 取（即 stepSettings.formList[0]）。
     */
    private String currentStepId;

    /**
     * 20260724-新增：共享步骤 ID（可选）
     *
     * 取值来自：profile.formConfig.formList[0].shareStepId（即 step_settings.formConfig.formList[0].shareStepId）。
     *   - 空/null：当前步骤是独立步骤 → 数据写入 (inst_id, currentStepId) 行
     *   - 非空：当前步骤是"共享指针" → 数据写入 (inst_id, shareStepId) 行（即源步骤行）
     *
     * 注：流程设计时，步骤 B 在"表单管理"Tab 里配 shareStepId = 步骤 A 的 stepId，
     *   表示"B 共享 A 的数据"。
     */
    private String shareStepId;

    /** 表单 key（fd_<id> 或 m_<hash>） */
    private String formKey;

    /** 表单版本 */
    private Integer formVersion;

    /** 业务字段（前端字段名 → 值） */
    private java.util.Map<String, Object> formData;

    /** true=草稿, false=正式提交 */
    private Boolean isDraft;

    /** 操作人 */
    private String operator;
}