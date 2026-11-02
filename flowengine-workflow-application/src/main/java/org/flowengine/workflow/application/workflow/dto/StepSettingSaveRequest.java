package org.flowengine.workflow.application.workflow.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 批量保存步骤配置的请求体（POST /workflow/step/setting/save）。
 *
 * <p>设计取舍：
 * <ul>
 *   <li>用批量端点而非单 step 端点：流程设计器一次保存多 Tab，避免 N 次往返</li>
 *   <li>{@code modelId} / {@code procVersion}：定位目标版本，校验版本冻结</li>
 *   <li>{@code steps} 内每个元素支持"全字段覆盖"，前端按 Tab 编辑后整体提交</li>
 * </ul>
 *
 * <p>并发控制：
 * <ul>
 *   <li>前端必须传 {@code If-Match: <modelEtag>} 头（model 维度 etag）</li>
 *   <li>不匹配 → 412 ETAG_MISMATCH，前端走 diff 合并</li>
 *   <li>首次保存（无 etag）→ 传 {@code If-Match: *} 表示"无条件写入"</li>
 * </ul>
 *
 * @author weihua
 * @since 2026-08-05
 */
@Data
@Schema(description = "批量保存步骤配置请求")
public class StepSettingSaveRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "modelId 不能为空")
    @Schema(description = "流程模型 ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private String modelId;

    @NotNull(message = "procVersion 不能为空")
    @JsonProperty("procVersion")
    @Schema(description = "业务版本号（必填；用于校验版本是否冻结）")
    private Integer procVersion;

    // 【20261102-chenweihua】删除顶层 procId 字段。
    // 该字段原本只服务于 StepSettingCommandApplicationService 里
    // `po.setProcId(request.getProcId() != null ? getProcId() : getModelId())`，
    // 即让客户端决定 fe_wf_step_setting_legacy.proc_id 的值。而 proc_id 在本表没有任何读取依赖
    // （mapper 全部 WHERE 走 model_id + proc_version + step_id），语义就是 PO 注释所写的
    // 「冗余，等价于 model_id」，故服务端已统一改为 proc_id := model_id，客户端入参不再有去处。
    // 老前端仍会在顶层带 procId：全局 Jackson 配置 FAIL_ON_UNKNOWN_PROPERTIES=false
    // （见 flowengine-common-json JacksonConfig），未知键被静默丢弃，不会报错。

    @NotEmpty(message = "steps 不能为空")
    @Valid
    @Schema(description = "本次保存的步骤配置列表", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<StepPayload> steps;

    /**
     * 单个 step 的可写负载（与 PR #1 的 StepSettingVO 同构，但字段语义聚焦"可被前端编辑"）。
     * <p>保留 14 Tab 字段名以保证前端模型零修改。
     */
    @Data
    @Schema(description = "单 step 可写负载")
    public static class StepPayload implements Serializable {

        private static final long serialVersionUID = 1L;

        /** 已存在的 step 配置 id（首次保存可空） */
        @Schema(description = "已存在 step 配置的主键（首次保存可空）")
        private Long id;

        @NotBlank(message = "stepId 不能为空")
        @Schema(description = "BPMN 节点 ID", requiredMode = Schema.RequiredMode.REQUIRED)
        private String stepId;

        @Schema(description = "步骤名（仅审计，无业务规则）")
        private String stepName;

        // Tab 1 - 意见框
        private String opinionName;
        private String opinionTip;
        private String opinionStyle;

        // 【20260806-P1-fix #15/#16/#17】前端 BasicOptionsPanel UI 字段，DB 列已就绪
        /** 评价名称 */
        private String evaluateName;
        /** 反馈文案 */
        private String feedbackCopywriting;
        /** 通知时间（小时） */
        private Integer noticeTime;

        // Tab 1 - 基本选项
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

        // Tab 1 - PC 样式
        private String pcStepPosition;
        private String pcStepStyle;

        // Tab 1 - 可见性（JSON 字符串，由 Service 端校验合法性）
        private String stepShow;
        private String stepAttShow;
        private String opinionShow;
        private String showStepList;
        private String showAttStepList;
        private String showOpinionStepList;

        // Tab 1 - 限时设置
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

        // Tab 1 - 效率评价
        private String efficiencyConfig;

        // Tab 1 - 公共附件权限
        private String publicAttAuthority;

        // Tab 1 - 图标
        private Integer iconType;
        private String iconImgurl;
        private String iconImgurl2;
        private String iconImgurl3;

        // Tab 2 - 按钮
        private String buttonConfig;

        // Tab 3 - 用户设置（PR #3 硬阻塞规则读取这里）
        private String userConfig;

        // Tab 4 - 表单
        private String defaultForm;
        private String defaultVersion;
        private String formConfig;

        // Tab 5 - 自动化
        private String automationConfig;

        // Tab 6 - 附加
        private String attachConfig;

        // Tab 7 - 协同
        private String collaborationConfig;

        // Tab 8 - 存储
        private String storageConfig;

        // Tab 9 - 数据操作
        private String dataOperationConfig;

        // Tab 10 - 数据台账
        private String ledgerConfig;

        // Tab 11 - 联动操作
        private String operationConfig;

        // Tab 12 - 看板
        private String kanbanConfig;

        // Tab 13 - 拼接
        private String splicingConfig;

        // 【20261016】开始事件子配置：{conditionSubmit, eventSubmit, apiSubmit} 整体 JSON 字符串。
        // 三项同属开始事件面板且整体读写，故用单列承载，不拆三列。
        @Schema(description = "开始事件子配置 JSON：{conditionSubmit, eventSubmit, apiSubmit}")
        private String startEventConfig;
    }
}