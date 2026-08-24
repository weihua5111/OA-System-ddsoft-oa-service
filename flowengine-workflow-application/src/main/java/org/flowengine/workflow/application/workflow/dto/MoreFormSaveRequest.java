package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;

/**
 * 关联表单保存请求参数。
 *
 * 对应旧oa-jees...系统 formdesign 模块的 WorkFlowMoreFormParam 类。
 * 由前端 FormDetail 组件的 onSave() 方法构造并提交。
 *
 * 请求示例（FormDetail.vue onSave）：
 * ```json
 * {
 *   "flowId": "model_xxx",
 *   "id": "",           // 业务表单数据ID（可选，编辑时传入）
 *   "flowStepId": "userTask_1",
 *   "flowInstId": "inst_xxx",
 *   "formId": 123,
 *   "formVersion": 1,
 *   "formName": "费用报销单",
 *   "dataJson": "{...表单字段值JSON...}"
 * }
 * ```
 *
 * @author 2026-07-22 参照旧后端 srjeeping WorkFlowMoreFormParam 实现
 */
@Data
@Schema(description = "关联表单保存请求参数")
public class MoreFormSaveRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 流程定义ID（模型标识）
     * 对应前端 props.flowId
     */
    @Schema(description = "流程定义ID（模型标识）")
    private String flowId;

    /**
     * 业务表单数据ID（编辑时传入，新增时为空）
     * 如果不为空则表示更新现有数据，为空则新增
     */
    @Schema(description = "业务表单数据ID（编辑时传入，新增时为空）")
    private String id;

    /**
     * 步骤定义Key（Flowable taskDefinitionKey）
     * 对应前端 params.stepId
     */
    @Schema(description = "步骤定义Key")
    private String flowStepId;

    /**
     * 流程实例ID
     * 对应前端 props.instId
     */
    @Schema(description = "流程实例ID")
    private String flowInstId;

    /**
     * 业务表单ID（来自表单设计器）
     * 对应前端 params.formId
     */
    @Schema(description = "业务表单ID")
    private Long formId;

    /**
     * 业务表单版本号
     * 对应前端 params.formVersion
     */
    @Schema(description = "业务表单版本号")
    private Integer formVersion;

    /**
     * 业务表单名称（用于 Tab 显示标题）
     * 对应前端 params.formName
     */
    @Schema(description = "业务表单名称")
    private String formName;

    /**
     * 表单数据JSON。
     * 由 formCommon.getdataJson(data, dataForm) 构造，
     * 格式为 { fieldName: fieldValue, ... } 的扁平化 JSON 字符串。
     * 实际业务数据存储在业务系统各自的动态表中（不在流程库中）。
     */
    @Schema(description = "表单数据JSON（业务系统存储，此处仅记录引用）")
    private String dataJson;
}
