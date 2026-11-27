package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 任务VO —— 对齐旧流程 的 TaskVO（来自 ProcInst）。
 * <p>
 * 字段命名兼容原则：
 * ①新业务字段采用 camelCase（如 instId/taskId/stepId），符合 Java 规范；
 * ②旧 API 字段采用 lowercase（如 instid/stepid/taskid/userid），通过 @JsonProperty 兼容。
 * 这样新前端可使用 camelCase 字段，旧前端/接口调用方仍能使用 lowercase 字段。
 * </p>
 *
 * <h3>字段对齐说明</h3>
 * <ul>
 *   <li><b>旧</b>：{@code instid, procid, name, urgency, sn, startuser, userId, userName, userPhoto, startdate,
 *        status, holdUpStatus, timeOutStatus, deleteStatus, taskid, stepid, curhandler, curstep,
 *        transferTime, formid, frmver, abstractInFo, ccTime, readTime, backTime, urgeTime, dealTime,
 *        consumeTime, assigneeIds, timingSubmitValue, takeBack, isru, deletePower}</li>
 *   <li><b>新</b>：在 camelCase 基础上保留上述全部字段的别名（@JsonProperty），
 *        并补充 taskVo 的语义字段（userType/dealStatus/createTime/receiveTime/deadline）。</li>
 * </ul>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "任务")
public class TaskVO {
    // ==================== 基础任务字段 ====================
    @Schema(description = "任务ID")
    @com.fasterxml.jackson.annotation.JsonProperty("taskId")
    private String taskId;

    @Schema(description = "步骤ID")
    @com.fasterxml.jackson.annotation.JsonProperty("stepId")
    private String stepId;

    @Schema(description = "步骤名称")
    @com.fasterxml.jackson.annotation.JsonProperty("stepName")
    private String stepName;

    @Schema(description = "实例ID")
    @com.fasterxml.jackson.annotation.JsonProperty("instId")
    private String instId;

    @Schema(description = "实例名称")
    @com.fasterxml.jackson.annotation.JsonProperty("instName")
    private String instName;

    /**
     * 20260723-新增：业务流程名称（fe_wf_inst_info.process_name）。
     * 与 instName 的区别：processName 是面向用户的"流程标题"（优先取 BPMN <bpmn:process name>，
     * 兜底取 model_name，再兜底 dto.title）；instName 是兼容老接口的别名。详情页/导出只读 processName。
     */
    @Schema(description = "业务流程名称")
    @com.fasterxml.jackson.annotation.JsonProperty("processName")
    private String processName;

    @Schema(description = "流程Key")
    @com.fasterxml.jackson.annotation.JsonProperty("procKey")
    private String procKey;

    @Schema(description = "流程定义ID")
    @com.fasterxml.jackson.annotation.JsonProperty("procId")
    private String procId;

    @Schema(description = "用户ID")
    @com.fasterxml.jackson.annotation.JsonProperty("userId")
    private String userId;

    @Schema(description = "用户名称")
    @com.fasterxml.jackson.annotation.JsonProperty("userName")
    private String userName;

    @Schema(description = "用户类型: 1-主办人 2-经办人")
    @com.fasterxml.jackson.annotation.JsonProperty("userType")
    private Integer userType;

    @Schema(description = "办理状态: 0-待办 1-已办")
    @com.fasterxml.jackson.annotation.JsonProperty("dealStatus")
    private Integer dealStatus;

    @Schema(description = "创建时间")
    @com.fasterxml.jackson.annotation.JsonProperty("createTime")
    private String createTime;

    @Schema(description = "接收时间")
    @com.fasterxml.jackson.annotation.JsonProperty("receiveTime")
    private String receiveTime;

    @Schema(description = "截止时间")
    @com.fasterxml.jackson.annotation.JsonProperty("deadline")
    private String deadline;

    // ==================== 旧 ProcInst 字段对齐 ====================
    /**
     * 当前步骤办理人（多人用逗号分隔），来自 inst_step.curhandler
     */
    @Schema(description = "当前办理人")
    @com.fasterxml.jackson.annotation.JsonProperty("curhandler")
    private String curhandler;

    /**
     * 20260717-新增：当前步骤名称（来自 inst_info.currentStepName 或 act_ru_task.NAME_）
     */
    @Schema(description = "当前步骤名称")
    @com.fasterxml.jackson.annotation.JsonProperty("curstep")
    private String curstep;

    /**
     * 20260717-新增：发起人 userId（来自 inst_info.starter）
     */
    @Schema(description = "发起人 userId")
    @com.fasterxml.jackson.annotation.JsonProperty("starter")
    private String starter;

    /**
     * 20260717-新增：发起人姓名（来自 sys_user.nick_name）
     */
    @Schema(description = "发起人姓名")
    @com.fasterxml.jackson.annotation.JsonProperty("starterName")
    private String starterName;

    /**
     * 20260717-新增：发起人头像
     */
    @Schema(description = "发起人头像")
    @com.fasterxml.jackson.annotation.JsonProperty("starterPhoto")
    private String starterPhoto;

    /**
     * 20260717-新增：流水号
     */
    @Schema(description = "流水号")
    @com.fasterxml.jackson.annotation.JsonProperty("sn")
    private String sn;

    /**
     * 20260717-新增：紧急程度（普通/紧急/加急）
     */
    @Schema(description = "紧急程度")
    @com.fasterxml.jackson.annotation.JsonProperty("urgency")
    private String urgency;

    /**
     * 20260717-新增：发起时间
     */
    @Schema(description = "发起时间")
    @com.fasterxml.jackson.annotation.JsonProperty("startdate")
    private String startdate;

    /**
     * 20260717-新增：实例状态 1-申请 2-执行中 3-已办结
     */
    @Schema(description = "实例状态: 1-申请 2-执行中 3-已办结")
    @com.fasterxml.jackson.annotation.JsonProperty("status")
    private Integer status;

    /**
     * 20260717-新增：挂起状态 0-未挂起 1-已挂起
     */
    @Schema(description = "挂起状态: 0-未挂起 1-已挂起")
    @com.fasterxml.jackson.annotation.JsonProperty("holdUpStatus")
    private Integer holdUpStatus;

    /**
     * 20260717-新增：超时状态 0-未超时 1-即将超时 2-已超时
     */
    @Schema(description = "超时状态: 0-未超时 1-即将超时 2-已超时")
    @com.fasterxml.jackson.annotation.JsonProperty("timeOutStatus")
    private Integer timeOutStatus;

    /**
     * 20260717-新增：删除状态 0-未删除 1-已删除
     */
    @Schema(description = "删除状态: 0-未删除 1-已删除")
    @com.fasterxml.jackson.annotation.JsonProperty("deleteStatus")
    private Integer deleteStatus;

    /**
     * 20260717-新增：转交时间（assignee 变化的时间戳）
     */
    @Schema(description = "转交时间")
    @com.fasterxml.jackson.annotation.JsonProperty("transferTime")
    private String transferTime;

    /**
     * 20260717-新增：催办次数
     */
    @Schema(description = "催办次数")
    @com.fasterxml.jackson.annotation.JsonProperty("urgeNum")
    private Integer urgeNum;

    /**
     * 20260717-新增：表单ID
     */
    @Schema(description = "表单ID")
    @com.fasterxml.jackson.annotation.JsonProperty("formId")
    private String formId;

    /**
     * 20260717-新增：表单版本
     */
    @Schema(description = "表单版本")
    @com.fasterxml.jackson.annotation.JsonProperty("frmVer")
    private String frmVer;

    /**
     * 20260717-新增：表单摘要信息
     */
    @Schema(description = "表单摘要信息")
    @com.fasterxml.jackson.annotation.JsonProperty("abstractInFo")
    private String abstractInFo;

    /**
     * 20260717-新增：耗时（人类可读：例如 "2小时30分"）
     */
    @Schema(description = "耗时（人类可读）")
    @com.fasterxml.jackson.annotation.JsonProperty("consumeTime")
    private String consumeTime;

    /**
     * 20260717-新增：业务主键
     */
    @Schema(description = "业务主键")
    @com.fasterxml.jackson.annotation.JsonProperty("businessKey")
    private String businessKey;

    /**
     * 20260717-新增：业务类型
     */
    @Schema(description = "业务类型")
    @com.fasterxml.jackson.annotation.JsonProperty("businessType")
    private String businessType;

    /**
     * 20260717-新增：租户ID
     */
    @Schema(description = "租户ID")
    @com.fasterxml.jackson.annotation.JsonProperty("tenantId")
    private Long tenantId;

    /**
     * 20260717-新增：是否有删除权限
     */
    @Schema(description = "是否有删除权限")
    @com.fasterxml.jackson.annotation.JsonProperty("deletePower")
    private Boolean deletePower;

    /**
     * 20260717-新增：是否是 RuTask（即任务在引擎中仍处于 active 状态）
     */
    @Schema(description = "是否是 RuTask")
    @com.fasterxml.jackson.annotation.JsonProperty("isru")
    private Boolean isru;

    /**
     * 20260717-新增：是否已结束（alias of isru，0=未结束=isru true，1=已结束=isru false）
     */
    @Schema(description = "是否已结束: 0-未结束 1-已结束")
    @com.fasterxml.jackson.annotation.JsonProperty("isEnd")
    private Integer isEnd;

    /**
     * 20260717-新增：当前步骤名称（alias of curstep，用于某些接口直接返回该字段的场景）
     */
    @Schema(description = "当前步骤名称（alias）")
    @com.fasterxml.jackson.annotation.JsonProperty("currentStepName")
    private String currentStepName;

    /**
     * 20260717-新增：当前步骤办理人（与 curhandler 字段名不同，前端/旧接口用该字段名）
     */
    @Schema(description = "当前办理人（字段别名）")
    @com.fasterxml.jackson.annotation.JsonProperty("currentHandler")
    private String currentHandler;

    /**
     * 20261112-chenweihua-当前办理人「姓名」。
     *
     * <p>{@code curhandler} / {@code currentHandler} 是引擎原始口径
     * （{@code fe_wf_inst_step.deal_user}，实为登录态复合标示「用户类型:用户ID」，多人逗号分隔），
     * 前端要用它跟当前用户 ID 比对判断「是否本人待办」，不能被改写成姓名；
     * 所以姓名单独放本字段，只供「当前办理人」列展示，
     * 由 {@code TaskFrontendCompatQueryService#enrichTaskDisplay} 批量解析后回填。</p>
     */
    @Schema(description = "当前办理人姓名（多人顿号分隔，仅展示用）")
    @com.fasterxml.jackson.annotation.JsonProperty("currentHandlerName")
    private String currentHandlerName;

    /**
     * 20260717-新增：抄送时间（来自 inst_cc.cc_time）
     */
    @Schema(description = "抄送时间")
    @com.fasterxml.jackson.annotation.JsonProperty("ccTime")
    private String ccTime;

    /**
     * 20260717-新增：已读时间（来自 inst_cc.read_time）
     */
    @Schema(description = "已读时间")
    @com.fasterxml.jackson.annotation.JsonProperty("readTime")
    private String readTime;

    /**
     * 20260717-新增：收回标记（0-可收回 1-不可收回），来自旧端 ProcInst.takeBack
     */
    @Schema(description = "收回标记: 0-可收回 1-不可收回")
    @com.fasterxml.jackson.annotation.JsonProperty("takeBack")
    private Integer takeBack;

    /**
     * 20261127-chenweihua（收回功能规则变更）：本行所属实例当前登录用户能否收回。
     *
     * <p>规则：提交后、下一步骤主办人/经办人<b>未阅读</b>前，只有
     * <b>实际把流程从上一环节下推到当前环节的人</b>能把流程收回到上一步骤；
     * 同一步骤的其他经办人、流程已结束、下一步骤已读，都不能收回。</p>
     *
     * <p>由 {@code TaskFrontendCompatQueryService#enrichTaskDisplay} 批量计算后回填。
     * 前端只在 {@code canWithdraw === true} 时渲染【收回】按钮（按实例判断，各 Tab 一致）；
     * 这只是显示口径，最终以后端 {@code /workflow/task/withdraw} 的强校验为准。</p>
     */
    @Schema(description = "是否可收回（按实例判断，true 才显示收回按钮）")
    @com.fasterxml.jackson.annotation.JsonProperty("canWithdraw")
    private Boolean canWithdraw;

    /**
     * 20260717-新增：定时提交时间（来自 inst_timing_submit_rule）
     */
    @Schema(description = "定时提交时间")
    @com.fasterxml.jackson.annotation.JsonProperty("timingSubmitValue")
    private String timingSubmitValue;

    /**
     * 20260717-新增：联动操作按钮（JSONArray，来自步骤配置）
     */
    @Schema(description = "联动操作按钮")
    @com.fasterxml.jackson.annotation.JsonProperty("linkageButton")
    private String linkageButton;

    /**
     * 20260717-新增：常规操作按钮（办理/加签/委托/收回/查看）
     */
    @Schema(description = "常规操作按钮")
    @com.fasterxml.jackson.annotation.JsonProperty("appConventionButton")
    private String appConventionButton;

    /**
     * 20260717-新增：自定义配置按钮
     */
    @Schema(description = "自定义配置按钮")
    @com.fasterxml.jackson.annotation.JsonProperty("appConfigurationButton")
    private String appConfigurationButton;
}