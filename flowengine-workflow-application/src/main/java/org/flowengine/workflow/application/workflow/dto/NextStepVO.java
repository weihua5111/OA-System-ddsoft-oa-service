package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.Builder;

import java.io.Serializable;
import java.util.List;

/**
 * 下一步骤VO - 前端 StepSelector 组件需要的数据结构
 * 包含步骤信息和用户选择数据（主办人、经办人、抄送人）
 */
@Data
@Builder
@Schema(description = "下一步骤信息")
public class NextStepVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "步骤名称")
    private String stepName;

    @Schema(description = "步骤类型: UserTask, ServiceTask, ExclusiveGateway等")
    private String stepType;

    @Schema(description = "是否为默认步骤")
    private Boolean defaultStep;

    @Schema(description = "是否显示主办人选择")
    private Boolean showSponsor;

    @Schema(description = "是否显示经办人选择")
    private Boolean showParticipant;

    @Schema(description = "是否显示抄送人选择")
    private Boolean showCopyUser;

    @Schema(description = "是否允许自选办理人")
    private Boolean allowSelectUser;

    /**
     * 20261121-chenweihua：D3 会签标志 —— 当前登录用户本次提交是否"仅记录会签意见、不推进流程"。
     * true 时前端无需选择下一步人员，直接提交（后端按协同工作配置记录意见）。
     */
    @Schema(description = "本次提交是否仅记录会签意见（不推进流程）")
    private boolean recordOnly;

    @Schema(description = "审批不弹窗（免选步骤）")
    private Boolean noDialog;

    @Schema(description = "自动下一步（步骤跳过）")
    private Boolean autoNextStep;

    @Schema(description = "找不到经办人处理策略: skip-跳过, alert-提示, error-报错")
    private String noParticipantStrategy;

    @Schema(description = "主办人机构分组列表")
    private List<OfficeGroupVO> sponsorsOffice;

    @Schema(description = "经办人机构分组列表")
    private List<OfficeGroupVO> participantsOffice;

    @Schema(description = "抄送人机构分组列表")
    private List<OfficeGroupVO> copyUserOffice;

    @Schema(description = "主办人用户ID列表（扁平）")
    private List<String> sponsorUserIds;

    @Schema(description = "经办人用户ID列表（扁平）")
    private List<String> participantUserIds;

    @Schema(description = "抄送人用户ID列表（扁平）")
    private List<String> copyUserIds;

    @Schema(description = "候选用户总数")
    private Integer totalCandidateCount;

    @Schema(description = "步骤描述")
    private String description;
}
