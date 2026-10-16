package org.flowengine.workflow.domain.model.definition;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 步骤配置领域模型 —— 对应 fe_wf_step_setting_legacy 表的全部业务字段。
 *
 * <p>2026-07-07 按 Tab 分列重构后的物理表，前端 14 Tab 配置全部映射到此模型。
 * unique key = (modelId, procVersion, stepId)。
 *
 * <p>本模型取代 infrastructure 层的 StepSettingPO，application 层通过
 * StepSettingRepository 端口操作步骤配置，不再直接依赖 Mapper/PO。
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StepSetting {

    private Long id;

    /** 流程模型 ID（model_id 或 proc_id，前端两者通常一致） */
    private String modelId;

    /** 流程定义 ID（冗余，等价于 modelId） */
    private String procId;

    /** 历史遗留版本号字段，与 procVersion 同值，保留兼容历史 mapper */
    @Deprecated
    private Integer version;

    /** 流程定义版本号，三元组主键之一 */
    private Integer procVersion;

    /** 逻辑删除：0=未删 / 1=已删 */
    private Integer delFlag;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;

    /** BPMN 节点 ID（业务主键之一） */
    private String stepId;

    // ===== 表单基础 =====
    private String defaultForm;
    private String defaultVersion;
    private String evaluateName;
    private String feedbackCopywriting;
    private Integer noticeTime;
    private Integer firstStep;

    // ===== 意见框配置 =====
    private String opinionName;
    private String opinionTip;
    private String opinionStyle;

    // ===== 基本选项 =====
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

    // ===== PC 步骤条样式 =====
    private String pcStepPosition;
    private String pcStepStyle;

    // ===== 可见性 =====
    private String stepShow;
    private String stepAttShow;
    private String opinionShow;
    private String showStepList;
    private String showAttStepList;
    private String showOpinionStepList;

    // ===== 限时设置 =====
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
    private String assignStepUserModel;
    private String assignUserList;
    private String weekDayExclude;
    private String autoUserList;
    private String timeoutFeedbackUserList;
    private String noticeExpression;
    private String timeoutNoticeExpression;

    // ===== 效率评价 =====
    private String efficiencyConfig;

    // ===== 公共附件权限 =====
    private String publicAttAuthority;

    // ===== 图标设置 =====
    private Integer iconType;
    private String iconImgurl;
    private String iconImgurl2;
    private String iconImgurl3;

    // ===== Tab 2-13 各 Tab JSON 配置 =====
    private String buttonConfig;
    private String userConfig;
    private String formConfig;
    private String automationConfig;
    private String attachConfig;
    private String collaborationConfig;
    private String storageConfig;
    private String dataOperationConfig;
    private String ledgerConfig;
    private String operationConfig;
    private String kanbanConfig;
    private String splicingConfig;

    // ===== 开始事件子配置（2026-10-16 新增）=====
    /** {conditionSubmit, eventSubmit, apiSubmit} 整体 JSON；此前无落库入口，保存后刷新即丢失 */
    private String startEventConfig;
}
