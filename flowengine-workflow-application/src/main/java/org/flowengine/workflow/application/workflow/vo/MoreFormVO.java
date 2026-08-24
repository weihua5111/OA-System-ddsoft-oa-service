package org.flowengine.workflow.application.workflow.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 关联表单（MoreForm）视图对象。
 *
 * 用于 profile.moreForms 接口返回给前端，
 * 前端据此渲染关联表单 tab 列表和打开 FormDetail 抽屉。
 *
 * @author 2026-07-22 新增
 */
@Data
@Schema(description = "关联表单视图对象")
public class MoreFormVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 关联记录ID（主键）
     */
    @Schema(description = "关联记录ID")
    private Long id;

    /**
     * 流程实例ID
     */
    @Schema(description = "流程实例ID")
    private String instId;

    /**
     * 流程定义ID
     */
    @Schema(description = "流程定义ID")
    private String procId;

    /**
     * 步骤定义Key
     */
    @Schema(description = "步骤定义Key")
    private String stepId;

    /**
     * 业务表单ID
     */
    @Schema(description = "业务表单ID")
    private Long formId;

    /**
     * 业务表单版本号
     */
    @Schema(description = "业务表单版本号")
    private Integer formVersion;

    /**
     * 业务表单名称（Tab 显示标题）
     */
    @Schema(description = "业务表单名称")
    private String formName;

    /**
     * 创建人ID
     */
    @Schema(description = "创建人ID")
    private Long createUserId;

    /**
     * 创建人姓名
     */
    @Schema(description = "创建人姓名")
    private String createUserName;

    /**
     * 创建时间
     */
    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
