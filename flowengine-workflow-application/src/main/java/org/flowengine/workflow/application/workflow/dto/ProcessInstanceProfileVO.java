package org.flowengine.workflow.application.workflow.dto;
import org.flowengine.workflow.domain.model.definition.StepSetting;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 流程实例Profile概要VO
 * 用于返回流程实例的聚合信息
 *
 */
@Data
@Builder
@Schema(description = "流程实例Profile概要")
public class ProcessInstanceProfileVO {
    
    @Schema(description = "实例ID")
    private String instId;

    @Schema(description = "实例名称")
    private String name;

    @Schema(description = "流水号")
    private String sn;

    @Schema(description = "状态: 1-申请, 2-执行中, 3-已办理, 9-已终结")
    private Integer status;

    @Schema(description = "状态名称")
    private String statusName;

    @Schema(description = "紧急程度: general-通用, urgent-紧急, very_urgent-非常紧急")
    private String urgency;

    @Schema(description = "紧急程度名称")
    private String urgencyName;

    @Schema(description = "发起人ID")
    private String starter;

    @Schema(description = "发起人名称")
    private String starterName;

    @Schema(description = "发起人用户ID（冗余字段，用于前端展示）")
    private Long userId;

    @Schema(description = "发起人用户名称（冗余字段，用于前端展示，兼容 trunk userName）")
    private String userName;

    @Schema(description = "发起人头像")
    private String userPhoto;

    @Schema(description = "发起部门名称")
    private String deptName;

    @Schema(description = "是否为发起人本人（用于前端判断是否显示紧急程度编辑下拉框）")
    private Boolean startFlag;

    /**
     * 当前登录人是否为本次生效步骤的主办人/经办人。
     * 按钮显示由步骤按钮配置决定，本字段只决定已显示按钮能否操作；
     * 判权口径与提交/委托接口同源，避免前端放开而后端拒绝。
     */
    @Schema(description = "当前登录人是否为当前步骤主办人/经办人")
    private Boolean currentStepHandler;

    /**
     * 当前登录人在本步骤命中的按钮配置角色：sponsor / signUser / tempSignUser /
     * ccSignUser / assignUser；未命中为空。详情页据此只渲染该角色对应那套按钮。
     */
    @Schema(description = "当前登录人在当前步骤的按钮配置角色")
    private String currentStepRole;

    /** 当前登录人在本步骤是否已办（true=done 配置，false=do 配置）。 */
    @Schema(description = "当前登录人在当前步骤是否已办")
    private Boolean currentStepDone;

    @Schema(description = "开始时间")
    private String startTime;

    @Schema(description = "结束时间")
    private String endTime;

    @Schema(description = "当前步骤ID")
    private String currentStepId;

    @Schema(description = "当前步骤名称")
    private String currentStepName;

    @Schema(description = "流程定义Key")
    private String procKey;

    @Schema(description = "流程定义ID")
    private String procId;

    /**
     * 流程模型ID（fe_wf_inst_info.modelid）。
     * 业务图前端要用它调 /flow/model/{modelId}/xml 取 BPMN 画布，
     * 而请求参数 procId 在部分入口传的并不是模型ID（例如审批列表用 formId 顶替），
     * 因此这里回填实例自身记录、且与模型严格同源的 modelid。
     */
    @Schema(description = "流程模型ID")
    private String modelId;

    @Schema(description = "流程定义名称")
    private String procName;

    @Schema(description = "业务Key")
    private String businessKey;

    @Schema(description = "业务类型")
    private String businessType;

    @Schema(description = "流程变量")
    private Map<String, Object> variables;

    @Schema(description = "时间戳")
    private Long timestamp;

    @Schema(description = "步骤ID（兼容旧接口）")
    private String stepId;

    @Schema(description = "任务ID（兼容旧接口）")
    private String taskId;

    /**
     * 前端 detail.vue 依赖 profile.steps[] 加载意见/附件/相关数据，
     * 原实现未查 fe_wf_inst_step 表，导致 steps 为空，所有关联数据加载失败。
     * 用 List<Map> 而非 List<InstStepPO> 是因为前端 FlowStep 字段名与 InstStepPO 不同，
     * 由 ProcessInstanceApplicationService.getProfileDetail() 查询后做字段映射再填充。
     */
    @Schema(description = "流程实例步骤列表（用于前端步骤切换 + 关联数据过滤），字段与前端 FlowStep 对齐")
    private List<Map<String, Object>> steps;

    /**
     * 按钮列表（funList），由 enrichProfileLayoutConfig 填充。
     * 每项结构：{ key, label, foldFlag, position, disabled }
     * - key: 按钮唯一标识（print/saveDraft/submit/sendBack/procImage/instLog/copyTo/holdUp/freeSubmit/instEnd/instInfo/entrust/withdraw/urge/addTempSignUser）
     * - label: 显示文本
     * - foldFlag: 是否折叠到"更多"下拉
     * - position: 位置（0=主按钮区，2=折叠区）
     * - disabled: 是否禁用
     */
    @Schema(description = "按钮列表（funList），前端 detail.vue 依赖此字段渲染操作按钮")
    private List<Map<String, Object>> funList;

    /**
     * 表单配置（formConfig），由 enrichProfileLayoutConfig 填充。
     * 用于前端 DynamicForm 组件渲染步骤关联的表单。
     * 结构：{ formId, formName, formVersion, formType, fields, tabs, ... }
     */
    @Schema(description = "表单配置，前端 detail.vue 依赖此字段渲染步骤关联的表单")
    private Map<String, Object> formConfig;

    // ==================== ：布局/UI flag 字段集中区 ====================
    //
    // 【数据来源】本区域所有字段全部来自 fe_wf_step_setting 表（PO: StepSetting），
    // 由 ProcessInstanceApplicationService.enrichProfileLayoutConfig() 读取并 put 到
    // 一个临时 Map<String,Object>，再通过 copyLayoutFlags() 把每个 key 搬到本 VO 的 setter。
    //
    // 【为何需要在 VO 显式声明】
    // Jackson 只序列化带 setter 的字段，不会序列化游离 Map 里的 key。如果这里不声明，
    // 前端 detail.vue 通过 fetchInstProfile 拿到的 JSON 就少这些字段，UI 全部走前端
    // Number(profile.value?.xxx ?? 默认值) 兜底，用户在流程设计器 step_settings 表里
    // 配的"公共附件是否可见/意见必填/同意按钮是否显示"等就完全失效。
    //
    // 【保持集中的好处】
    // - 一眼看清"后端到前端哪些字段受 step_settings 控制"
    // - 加新 flag 时只需在 StepSetting/StepSettingController/此 VO/前端 FlowProfile 四处同步
    // - 不会被未来修改的其它字段冲散
    //
    // 数据来源映射（StepSetting → 本 VO 字段）：
    //   pcStepPosition           → pcStepShowPosition
    //   pcStepStyle              → pcStepShowStyle
    //   showProcessStepChart     → showStepFlag
    //   showPublicAtt            → showPublicAttFlag
    //   showRelatedData          → showRelatedDataFlag
    //   showOpinionEdit          → showOpinionFlag
    //   showCustomLabel          → pcFormTitleShowFlag
    //   showAutographPhoto       → showAutographPhoto
    //   showQuick / showAgree    → showQuick / showAgree
    //   requiredOption           → requiredOption
    //   agreeRequired            → agreeRequired
    //   disagreeRequired         → disagreeRequired
    //   requiredOpinion          → opinionRequired
    //   opinionStyle/Name/Tip    → opinionStyle/Name/Tip
    //   backupOpinionAbled       → backupOpinionAbled
    //   formWith/flowWith/
    //   publicFileWith/opinionWith→ formWith/flowWith/publicFileWith/opinionWith
    //   （showHoldUpFlag/headPosition/showWithdrawFlag/showEvaluate 是写死的兜底值或前端按 status 推导）

    /** PC 端步骤展示位置：left/right/up/down（数据源：step_settings.pcStepPosition） */
    @Schema(description = "PC 端步骤展示位置：left/right/up/down")
    private String pcStepShowPosition;

    /** PC 端步骤展示样式：1=纵向步骤条 / 3=左侧Tab（数据源：step_settings.pcStepStyle） */
    @Schema(description = "PC 端步骤展示样式：1=纵向步骤条 / 3=左侧Tab")
    private String pcStepShowStyle;

    /** 是否显示步骤条（数据源：step_settings.showProcessStepChart） */
    @Schema(description = "是否显示步骤条")
    private Boolean showStepFlag;

    /** 是否显示挂起按钮（前端按 status 推导 + 后端兜底 true） */
    @Schema(description = "是否显示挂起按钮")
    private Boolean showHoldUpFlag;

    /** 头部对齐：left/center/right（前端 headPosition 配置；后端兜底 left） */
    @Schema(description = "头部对齐：left/center/right")
    private String headPosition;

    /** 公共附件是否可见（数据源：step_settings.showPublicAtt） */
    @Schema(description = "公共附件是否可见")
    private Boolean showPublicAttFlag;

    /** 相关数据是否可见（数据源：step_settings.showRelatedData） */
    @Schema(description = "相关数据是否可见")
    private Boolean showRelatedDataFlag;

    /** 意见反馈是否可见（数据源：step_settings.showOpinionEdit） */
    @Schema(description = "意见反馈是否可见")
    private Boolean showOpinionFlag;

    /** 20261201-chenweihua：当前步骤是否配置了拼接项；前端据此跳过必然为空的 /step/splicing 请求 */
    @Schema(description = "当前步骤是否配置了拼接项")
    private Boolean hasSplicing;

    /** PC 表单标题是否可见（数据源：step_settings.showCustomLabel） */
    @Schema(description = "PC 表单标题是否可见")
    private Boolean pcFormTitleShowFlag;

    /** 是否显示签名图（数据源：step_settings.showAutographPhoto） */
    @Schema(description = "是否显示签名图")
    private Boolean showAutographPhoto;

    /** 是否显示快速意见：1=显示 / 0=隐藏（数据源：step_settings.showQuick） */
    @Schema(description = "是否显示快速意见：1=显示 / 0=隐藏")
    private Integer showQuick;

    /** 是否显示同意/不同意：1=显示 / 0=隐藏（数据源：step_settings.showAgree） */
    @Schema(description = "是否显示同意/不同意：1=显示 / 0=隐藏")
    private Integer showAgree;

    /** 同意/不同意是否必选（数据源：step_settings.requiredOption） */
    @Schema(description = "同意/不同意是否必选")
    private Integer requiredOption;

    /** 同意是否必填（数据源：step_settings.agreeRequired） */
    @Schema(description = "同意是否必填")
    private Integer agreeRequired;

    /** 不同意是否必填（数据源：step_settings.disagreeRequired） */
    @Schema(description = "不同意是否必填")
    private Integer disagreeRequired;

    /** 意见是否必填（数据源：step_settings.requiredOpinion） */
    @Schema(description = "意见是否必填")
    private Integer opinionRequired;

    /** 意见展示样式：1=步骤后 / 2=步骤前（数据源：step_settings.opinionStyle） */
    @Schema(description = "意见展示样式：1=步骤后 / 2=步骤前")
    private String opinionStyle;

    /** 意见框自定义名称（数据源：step_settings.opinionName） */
    @Schema(description = "意见框自定义名称")
    private String opinionName;

    /** 意见框提示（数据源：step_settings.opinionTip） */
    @Schema(description = "意见框提示")
    private String opinionTip;

    /** 是否允许补交意见：1=允许 / 0=不允许（数据源：step_settings.backupOpinionAbled） */
    @Schema(description = "是否允许补交意见：1=允许 / 0=不允许")
    private Integer backupOpinionAbled;

    /** 表单区宽度（px），0 表示 100%（数据源：step_settings.formWith） */
    @Schema(description = "表单区宽度（px），0 表示 100%")
    private Integer formWith;

    /** 顶部步骤条宽度（px），0 表示 100%（数据源：step_settings.flowWith） */
    @Schema(description = "顶部步骤条宽度（px），0 表示 100%")
    private Integer flowWith;

    /** 公共附件宽度（px），0 表示 100%（数据源：step_settings.publicFileWith） */
    @Schema(description = "公共附件宽度（px），0 表示 100%")
    private Integer publicFileWith;

    /** 意见区宽度（px），0 表示 100%（数据源：step_settings.opinionWith） */
    @Schema(description = "意见区宽度（px），0 表示 100%")
    private Integer opinionWith;

    /** 撤回按钮是否可见（前端按 status 推导；后端无对应 step_settings 字段，兜底 true） */
    @Schema(description = "撤回按钮是否可见")
    private Boolean showWithdrawFlag;

    /** 是否显示评分（星评）（数据源：step_settings.showEvaluate） */
    @Schema(description = "是否显示评分（星评）")
    private Integer showEvaluate;

    // ==================== end 布局/UI flag 字段集中区 ====================

    @Schema(description = "挂起状态：0=正常 / 1=挂起（数据源：fe_wf_inst_info.holdUpStatus）")
    private Integer holdUpStatus;

    @Schema(description = "挂起人姓名（数据源：fe_wf_inst_info 相关字段；当前 PO 无此列，留空给前端兜底）")
    private String holdUpUserName;

    // ==================== ：流程当前步骤对齐字段 ====================
    //
    // 【数据来源】fe_wf_inst_info.current_step_id / current_step_name / taskid
    // (PO: InstInfoPO.getCurrentStepId/getCurrentStepName/getTaskid)
    //
    // 【为何需要】前端 FlowProfile 接口命名为 curStepId/curStepName/curTaskId，
    // 原 VO 字段命名为 currentStepId/currentStepName（驼峰不一致），Jackson
    // 序列化后前端 profile.value?.curStepName 取不到值。

    /** 当前步骤ID（数据源：InstInfoPO.currentStepId） */
    @Schema(description = "当前步骤ID（对齐 FlowProfile.curStepId）")
    private String curStepId;

    /** 当前步骤名称（数据源：InstInfoPO.currentStepName） */
    @Schema(description = "当前步骤名称（对齐 FlowProfile.curStepName）")
    private String curStepName;

    /** 当前任务ID（数据源：InstInfoPO.taskid） */
    @Schema(description = "当前任务ID（对齐 FlowProfile.curTaskId）")
    private String curTaskId;

    /**
     * 创建空的Profile
     */
    public static ProcessInstanceProfileVO empty() {
        return ProcessInstanceProfileVO.builder()
                .timestamp(System.currentTimeMillis())
                .build();
    }
}
