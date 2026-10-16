package org.flowengine.workflow.application.workflow.vo;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 步骤配置视图对象（read 方向）—— 与前端 StepSettingVO 字段一一对应。
 *
 * <p>字段来源：
 * <ul>
 *   <li>标量列 → 物理列原样透传</li>
 *   <li>JSON 列 → 由 Service 层反序列化为 {@link JsonNode} 返回，前端可直接消费</li>
 * </ul>
 *
 * <p>写入端点的 VO（带可写字段副本）见 PR #2，本 VO 只用于 GET / GET-batch。
 *
 * @author weihua
 * @since 2026-08-05
 */
@Data
@Schema(description = "步骤配置视图对象（只读）")
public class StepSettingVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键（fe_wf_step_setting.id）")
    private Long id;

    @Schema(description = "流程模型 ID")
    private String modelId;

    @Schema(description = "业务版本号")
    private Integer version;

    @Schema(description = "BPMN 节点 ID")
    private String stepId;

    // ===== Tab 1 - 意见框配置 =====
    @Schema(description = "意见框名")
    private String opinionName;
    @Schema(description = "意见提示")
    private String opinionTip;
    @Schema(description = "意见样式 1=默认 2=简洁 3=卡片")
    private String opinionStyle;

    // ===== 【20260806-P1-fix #15/#16/#17】前端 BasicOptionsPanel UI 字段 =====
    /** 评价名称 */
    @Schema(description = "评价名称（对应 DB fe_wf_step_setting_legacy.evaluate_name）")
    private String evaluateName;
    /** 反馈文案 */
    @Schema(description = "反馈文案（对应 DB fe_wf_step_setting_legacy.feedback_copywriting）")
    private String feedbackCopywriting;
    /** 通知时间（单位小时） */
    @Schema(description = "通知时间，单位小时（对应 DB fe_wf_step_setting_legacy.notice_time）")
    private Integer noticeTime;

    // ===== Tab 1 - 基本选项 =====
    private Integer firstStep;
    private Integer showQuick;
    private Integer showAgree;
    private Integer showEvaluate;
    private Integer showFeedbackTime;
    private Integer enableNotice;
    private Integer showCustomLabel;
    private Integer showProcessStepChart;
    private Integer showPublicAtt;
    private Integer showOpinionEdit;
    private Integer backupOpinionAbled;
    private Integer showRelatedData;
    private Integer showAutographPhoto;
    private Integer showStartTime;
    private Integer showConsumeTime;
    private Integer showEditDelOption;
    private Integer opinionPosition;
    private Integer userSelectInDetail;
    private Integer requiredOption;
    private Integer requiredOpinion;
    private Integer agreeRequired;
    private Integer disagreeRequired;
    private String menuTypeId;

    // ===== Tab 1 - PC 步骤条样式 =====
    private String pcStepPosition;
    private String pcStepStyle;

    // ===== Tab 1 - 可见性 =====
    private String stepShow;
    private String stepAttShow;
    private String opinionShow;
    private JsonNode showStepList;
    private JsonNode showAttStepList;
    private JsonNode showOpinionStepList;

    // ===== Tab 1 - 限时设置 =====
    private Integer limitTime;
    private String limitTimeCalMode;
    private Integer reminderTime;
    private Integer reminderNumber;
    private Integer reminderInterval;
    private Integer nextStepUser;
    private Integer allStepUser;
    private Integer flowSponsor;
    private Integer assignStepUser;
    private Integer assignUser;
    private JsonNode assignStepUserModel;
    private JsonNode assignUserList;
    private String weekDayExclude;
    private JsonNode autoUserList;
    private JsonNode timeoutFeedbackUserList;
    private String noticeExpression;
    private String timeoutNoticeExpression;

    // ===== Tab 1 - 效率评价 =====
    private JsonNode efficiencyConfig;

    // ===== Tab 1 - 公共附件权限 =====
    private JsonNode publicAttAuthority;

    // ===== Tab 1 - 图标设置 =====
    private Integer iconType;
    private String iconImgurl;
    private String iconImgurl2;
    private String iconImgurl3;

    // ===== Tab 2 - 按钮配置 =====
    private JsonNode buttonConfig;

    // ===== Tab 3 - 用户设置（主办人/经办人）=====
    private JsonNode userConfig;

    // ===== Tab 4 - 表单管理 =====
    private String defaultForm;
    private String defaultVersion;
    private JsonNode formConfig;

    // ===== Tab 5 - 自动化 =====
    private JsonNode automationConfig;

    // ===== Tab 6 - 附加操作 =====
    private JsonNode attachConfig;

    // ===== Tab 7 - 协同工作 =====
    private JsonNode collaborationConfig;

    // ===== Tab 8 - 存储配置 =====
    private JsonNode storageConfig;

    // ===== Tab 9 - 数据操作 =====
    private JsonNode dataOperationConfig;

    // ===== Tab 10 - 数据台账 =====
    private JsonNode ledgerConfig;

    // ===== Tab 11 - 联动操作 =====
    private JsonNode operationConfig;

    // ===== Tab 12 - 应用看板 =====
    private JsonNode kanbanConfig;

    // ===== Tab 13 - 拼接设置 =====
    private JsonNode splicingConfig;

    // ===== 开始事件子配置（2026-10-16 新增）=====
    /** {conditionSubmit, eventSubmit, apiSubmit}；未配置时为 NullNode，与既有 *_config 列一致 */
    @Schema(description = "开始事件子配置（触发条件/事件配置/接口提交）")
    private JsonNode startEventConfig;

    // ===== 审计字段 =====
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;

    /**
     * 乐观锁 token —— 服务端从 (updateTime, updateBy, stepId) 派生。
     * 前端保存时通过 {@code If-Match} 头回传；不匹配返回 412（见 PR #2）。
     */
    private String etag;
}