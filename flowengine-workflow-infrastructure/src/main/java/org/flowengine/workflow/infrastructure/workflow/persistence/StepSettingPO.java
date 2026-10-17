package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 步骤配置持久化对象 —— 对应表 {@code fe_wf_step_setting}（2026-07-07 按 Tab 分列重构后的 legacy 表）。
 *
 * <p>本表是当前真实生产数据的所在表；v3 重构引入的 {@code fe_wf_step_setting_v3} 至今 0 行，
 * 故整改方案明确：所有 step-setting 读写一律走本表，详见 docs/step-setting-remediation.md §6。
 *
 * <p>字段映射（与前端 StepSettingVO 14 Tab 对齐）：
 * <ul>
 *   <li>标量列 → {@code basicOptions} / {@code visibilityConfig} / {@code timeLimitConfig} 字段</li>
 *   <li>JSON 列（{@code *_config}）→ 字符串字段由 Service 层用 Jackson 反/序列化</li>
 * </ul>
 *
 * @author weihua
 * @since 2026-08-05
 */
@Data
// 20261016-chenweihua：原值是 "fe_wf_step_setting"，但生产库里根本没有这张表（只有 _legacy）。
// 此前一直没出事，是因为 StepSettingLegacyMapper 的每个方法都写了显式 @Select/@Insert/@Update，
// 从未落到 MyBatis-Plus 的自动 SQL 生成上——属于典型的「靠巧合正确」。
// 一旦有人给这个 Mapper 调一个 BaseMapper 继承方法（selectById / selectList / deleteById…），
// 就会打到不存在的表上，报一个和真实原因完全无关的错误。
// 这里直接改成真表名，让「靠巧合」变成「本来就对」。
@TableName("fe_wf_step_setting_legacy")
public class StepSettingPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程模型 ID（model_id 或 proc_id，前端两者通常一致） */
    @TableField("model_id")
    private String modelId;

    /** 流程定义 ID（冗余，等价于 model_id） */
    @TableField("proc_id")
    private String procId;

    /**
     * 业务版本号字段。
     * <p>历史遗留列（fe_wf_step_setting_legacy.version）。
     * <p>实际语义：与 procVersion 同值（流程版本号），PR #5 之前一直用这个字段做版本隔离，
     * 但 mapper 中 PRO VERSION 漏写该列导致版本不隔离。PR #5 修复后新增 procVersion 字段并填到 ON CONFLICT 三元组中。
     * <p>【20260806-P1-fix #12】彻底统一为 procVersion，本字段在 SELECT 中保留以兼容历史 mapper，
     * 写路径（insert/update）只写 procVersion，不再写 version。删除 DB 列会破坏历史数据迁移，因此保留。
     *
     * @see #procVersion
     */
    @Deprecated
    @TableField("version")
    private Integer version;

    /**
     * 流程定义版本号（v3 三元组主键之一：model_id + proc_version + step_id）。
     * <p>与 {@code version} 的差异（务必区分）：
     * <ul>
     *   <li>{@link #version} —— 历史遗留字段，对应"业务版本号"，可能为 null（老数据兼容）。</li>
     *   <li>{@code procVersion} —— 现行字段，对应 fe_wf_step_setting_legacy.proc_version NOT NULL DEFAULT 1，
     *       是 v3 三元组主键 (model_id, proc_version, step_id) 中关键的一维。</li>
     * </ul>
     *
     * <p>所有代码应统一读写 procVersion，version 仅在历史 mapper 兼容需要时使用。
     */
    @TableField("proc_version")
    private Integer procVersion;

    /** 逻辑删除：0=未删 / 1=已删 */
    @TableField("del_flag")
    private Integer delFlag;

    @TableField("create_by")
    private String createBy;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_by")
    private String updateBy;

    @TableField("update_time")
    private LocalDateTime updateTime;

    /** BPMN 节点 ID（业务主键之一） */
    @TableField("step_id")
    private String stepId;

    // ===== 表单基础（basicOptions.defaultForm / defaultVersion）=====
    @TableField("default_form")
    private String defaultForm;

    @TableField("default_version")
    private String defaultVersion;

    // ===== 【20260806-P1-fix #15/#16/#17】3 个前端 UI 字段，但 DB 列此前缺失 =====
    /** 评价名称（UI：BasicOptionsPanel "评价名称"），对应 evaluate_name VARCHAR(200) */
    @TableField("evaluate_name")
    private String evaluateName;

    /** 反馈文案（UI：BasicOptionsPanel "反馈文案"），对应 feedback_copywriting VARCHAR(500) */
    @TableField("feedback_copywriting")
    private String feedbackCopywriting;

    /** 通知时间（单位小时；UI：BasicOptionsPanel "通知时间"），对应 notice_time INTEGER */
    @TableField("notice_time")
    private Integer noticeTime;

    /** 是否首节点：0=否 / 1=是 */
    @TableField("first_step")
    private Integer firstStep;

    // ===== Tab 1 - 意见框配置（opinionConfig）=====
    @TableField("opinion_name")
    private String opinionName;

    @TableField("opinion_tip")
    private String opinionTip;

    @TableField("opinion_style")
    private String opinionStyle;

    // ===== Tab 1 - 基本选项（basicOptions）=====
    @TableField("show_quick")
    private Integer showQuick;

    @TableField("show_agree")
    private Integer showAgree;

    @TableField("show_evaluate")
    private Integer showEvaluate;

    @TableField("show_feedback_time")
    private Integer showFeedbackTime;

    @TableField("enable_notice")
    private Integer enableNotice;

    @TableField("show_custom_label")
    private Integer showCustomLabel;

    @TableField("show_process_step_chart")
    private Integer showProcessStepChart;

    @TableField("show_public_att")
    private Integer showPublicAtt;

    @TableField("show_opinion_edit")
    private Integer showOpinionEdit;

    @TableField("backup_opinion_abled")
    private Integer backupOpinionAbled;

    @TableField("show_related_data")
    private Integer showRelatedData;

    @TableField("show_autograph_photo")
    private Integer showAutographPhoto;

    @TableField("show_start_time")
    private Integer showStartTime;

    @TableField("show_consume_time")
    private Integer showConsumeTime;

    @TableField("show_edit_del_option")
    private Integer showEditDelOption;

    @TableField("opinion_position")
    private Integer opinionPosition;

    @TableField("user_select_in_detail")
    private Integer userSelectInDetail;

    @TableField("required_option")
    private Integer requiredOption;

    @TableField("required_opinion")
    private Integer requiredOpinion;

    @TableField("agree_required")
    private Integer agreeRequired;

    @TableField("disagree_required")
    private Integer disagreeRequired;

    @TableField("menu_type_id")
    private String menuTypeId;

    // ===== Tab 1 - PC 步骤条样式（basicOptions.pcStep*）=====
    @TableField("pc_step_position")
    private String pcStepPosition;

    @TableField("pc_step_style")
    private String pcStepStyle;

    // ===== Tab 1 - 可见性（visibilityConfig）=====
    @TableField("step_show")
    private String stepShow;

    @TableField("step_att_show")
    private String stepAttShow;

    @TableField("opinion_show")
    private String opinionShow;

    /** JSON 数组（stepId 列表） */
    @TableField("show_step_list")
    private String showStepList;

    @TableField("show_att_step_list")
    private String showAttStepList;

    @TableField("show_opinion_step_list")
    private String showOpinionStepList;

    // ===== Tab 1 - 限时设置（timeLimitConfig）=====
    @TableField("limit_time")
    private Integer limitTime;

    @TableField("limit_time_cal_mode")
    private String limitTimeCalMode;

    @TableField("reminder_time")
    private Integer reminderTime;

    @TableField("reminder_number")
    private Integer reminderNumber;

    @TableField("reminder_interval")
    private Integer reminderInterval;

    @TableField("next_step_user")
    private Integer nextStepUser;

    @TableField("all_step_user")
    private Integer allStepUser;

    @TableField("flow_sponsor")
    private Integer flowSponsor;

    @TableField("assign_step_user")
    private Integer assignStepUser;

    @TableField("assign_user")
    private Integer assignUser;

    @TableField("assign_step_user_model")
    private String assignStepUserModel;

    @TableField("assign_user_list")
    private String assignUserList;

    @TableField("week_day_exclude")
    private String weekDayExclude;

    @TableField("auto_user_list")
    private String autoUserList;

    @TableField("timeout_feedback_user_list")
    private String timeoutFeedbackUserList;

    @TableField("notice_expression")
    private String noticeExpression;

    @TableField("timeout_notice_expression")
    private String timeoutNoticeExpression;

    // ===== Tab 1 - 效率评价（efficiencyConfig）=====
    @TableField("efficiency_config")
    private String efficiencyConfig;

    // ===== Tab 1 - 公共附件权限（publicAttAuthority）=====
    @TableField("public_att_authority")
    private String publicAttAuthority;

    // ===== Tab 1 - 图标设置（stepIconConfig）=====
    @TableField("icon_type")
    private Integer iconType;

    @TableField("icon_imgurl")
    private String iconImgurl;

    @TableField("icon_imgurl2")
    private String iconImgurl2;

    @TableField("icon_imgurl3")
    private String iconImgurl3;

    // ===== Tab 2 - 按钮配置（buttonConfig）=====
    @TableField("button_config")
    private String buttonConfig;

    // ===== Tab 3 - 用户设置（userConfig）=====
    @TableField("user_config")
    private String userConfig;

    // ===== Tab 4 - 表单管理（formConfig）=====
    @TableField("form_config")
    private String formConfig;

    // ===== Tab 5 - 自动化（automationConfig）=====
    @TableField("automation_config")
    private String automationConfig;

    // ===== Tab 6 - 附加操作（attachConfig）=====
    @TableField("attach_config")
    private String attachConfig;

    // ===== Tab 7 - 协同工作（collaborationConfig）=====
    @TableField("collaboration_config")
    private String collaborationConfig;

    // ===== Tab 8 - 存储配置（storageConfig）=====
    @TableField("storage_config")
    private String storageConfig;

    // ===== Tab 9 - 数据操作（dataOperationConfig）=====
    @TableField("data_operation_config")
    private String dataOperationConfig;

    // ===== Tab 10 - 数据台账（ledgerConfig）=====
    @TableField("ledger_config")
    private String ledgerConfig;

    // ===== Tab 11 - 联动操作（operationConfig）=====
    @TableField("operation_config")
    private String operationConfig;

    // ===== Tab 12 - 应用看板（kanbanConfig）=====
    @TableField("kanban_config")
    private String kanbanConfig;

    // ===== Tab 13 - 拼接设置（splicingConfig）=====
    @TableField("splicing_config")
    private String splicingConfig;

    // ===== 开始事件子配置（2026-10-16 新增）=====
    /**
     * 开始事件面板三项子配置的整体 JSON：{@code {conditionSubmit, eventSubmit, apiSubmit}}。
     * <p>此前这三项只存在于前端内存，无落库入口，保存后刷新即丢失（详见迁移
     * V20261016__step_setting_start_event_config.sql）。
     */
    @TableField("start_event_config")
    private String startEventConfig;
}