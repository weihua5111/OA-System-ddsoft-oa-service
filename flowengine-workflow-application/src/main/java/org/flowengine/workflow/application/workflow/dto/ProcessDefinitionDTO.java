package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程定义DTO
 * 用于流程定义列表和详情展示
 */
@Data
@Schema(description = "流程定义")
public class ProcessDefinitionDTO {

    @Schema(description = "流程定义ID")
    private String id;

    @Schema(description = "流程KEY")
    private String key;

    @Schema(description = "流程名称")
    private String name;

    @Schema(description = "版本号")
    private Integer version;

    @Schema(description = "流程描述")
    private String description;

    @Schema(description = "分类ID")
    private String category;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "创建人ID（来自 fe_wf_model.create_by，可能是 SaToken 风格字符串）")
    private String createBy;

    @Schema(description = "创建人名称（由 createBy 反查 sys_user 得出）")
    private String creatorName;

    @Schema(description = "外部使用: 0-否, 1-是（来自 fe_wf_model.external_use）")
    private Integer externalUse;

    @Schema(description = "管理部门ID(逗号分隔,来自 fe_wf_model.dept)")
    private String deptId;

    @Schema(description = "管理部门名称(逗号分隔,已用 sys_dept.dept_name 解析)")
    private String deptName;

    @Schema(description = "部署ID")
    private String deploymentId;

    @Schema(description = "是否挂起: true-挂起 false-激活")
    private boolean suspended;

    @Schema(description = "BPMN资源名称")
    private String resourceName;

    @Schema(description = "流程图资源名称")
    private String diagramResourceName;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "实例数量")
    private Integer instanceCount;

    @Schema(description = "状态: draft-草稿, deployed-已部署, suspended-已挂起")
    private String status;

    @Schema(description = "是否已删除")
    private Boolean isDeleted;

    @Schema(description = "是否已收藏(当前用户)")
    private Boolean collection;

    /**
     * 20260801-bug-fix：数据来源标识，用于开源项目的接口语义清晰化。
     * <ul>
     *   <li>{@code flowable} — 来自 act_re_procdef（权威：Flowable 引擎）</li>
     *   <li>{@code model}    — 来自 fe_wf_model（业务表，可能是草稿/历史）</li>
     * </ul>
     * 同一 modelKey 不会出现在两个 source 里（前端合并时按 modelKey 去重即可）。
     */
    @Schema(description = "数据来源: flowable-已部署, model-业务草稿")
    private String source;
}
