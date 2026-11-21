package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 任务操作DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "任务操作")
public class TaskActionDTO {
    @NotBlank(message = "任务ID不能为空")
    @Schema(description = "任务ID")
    private String taskId;

    /** 办理人ID */
    @Schema(description = "办理人ID")
    private String userId;

    /** 兼容j前端：部分请求仅传 taskId */
    @Schema(description = "实例ID(兼容)")
    private String instId;

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "操作类型")
    private String actionType;

    @Schema(description = "审批意见")
    private String opinion;

    @Schema(description = "审批结果")
    private Integer approvalResult;

    @Schema(description = "表单数据")
    private Map<String, Object> formData;

    @Schema(description = "流程变量")
    private Map<String, Object> variables;

    @Schema(description = "下一步骤ID")
    private String nextStepId;

    @Schema(description = "目标用户ID")
    private String targetUserId;

    /**
     * 下一步骤的主办人（单个 userId）。
     * 对应旧流程 TaskVO.sponsor。
     */
    @Schema(description = "主办人 userId")
    private String sponsor;

    /**
     * 下一步骤的经办人（多个 userId，逗号分隔）。
     * 对应旧流程 TaskVO.participants。
     */
    @Schema(description = "经办人 userId 列表（逗号分隔）")
    private String participants;

    /**
     * 20261121-chenweihua：提交弹框最终选择的抄送人（多个 userId，逗号分隔）。
     * <p>产品规则（需求文档 1.3）：主办人/经办人/抄送人以提交时的最终选择为准。
     * 此前后端没有该字段，前端 StepSelector 回传的 ccUserIds 被 Jackson 直接丢弃，
     * 导致提交时增/删/改抄送人无效、后端仍按步骤预设 copyList 抄送。
     * <ul>
     *   <li>null（未传）：沿用目标步骤预设的 copyList（兼容接口调用 / 抄送选择被隐藏的场景）；</li>
     *   <li>空字符串：用户显式清空了抄送人 → 本次不抄送；</li>
     *   <li>非空：以该列表为最终抄送人，不再读预设。</li>
     * </ul>
     */
    @Schema(description = "抄送人 userId 列表（逗号分隔；空串=不抄送；不传=用步骤预设）")
    private String ccUserIds;

    /**
     * 当前步骤的 handleType（前端隐藏域）。
     * <ul>
     *   <li>1 = 指定人员</li>
     *   <li>2 = 退回提交人</li>
     *   <li>3 = 自动跳过</li>
     *   <li>4 = 禁止提交</li>
     *   <li>5 = 发给发起人</li>
     * </ul>
     */
    @Schema(description = "handleType（1-5）")
    private String handleType;

    /**
     * 20260731-新增：退回二级模式（仅当 actionType=reject 时有效）。
     * <ul>
     *   <li>source  退回上一步（单条）</li>
     *   <li>target  退回指定步（可多选，需配合 nextStepId 指定目标步骤）</li>
     * </ul>
     * <p>
     * 注：动作类型 next/reject/free 复用既有 actionType 字段（line 35），
     * 不另起字段，避免对调用方造成双字段歧义。
     */
    @Schema(description = "退回二级模式: source | target")
    private String rejectMode;
}