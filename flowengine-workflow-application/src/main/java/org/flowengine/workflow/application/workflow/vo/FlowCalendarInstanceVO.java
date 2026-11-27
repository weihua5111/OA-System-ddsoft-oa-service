package org.flowengine.workflow.application.workflow.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261026-chenweihua-流程实例日历条目 VO
 *
 * <p>日历视图要把流程实例画成「有起止的时间条」：
 * <ul>
 *   <li>{@link #startTime} = 实例新建（发起）时间 —— 日历条目的起点；</li>
 *   <li>{@link #endTime} = 审核结束时间 —— 日历条目的终点；实例尚未办结时为 {@code null}，
 *       前端按「进行中」把色条延伸到当前时刻。</li>
 * </ul>
 *
 * <p>状态字段沿用流程实例表 {@code fe_wf_inst_info} 的原始语义，不另造枚举：
 * <ul>
 *   <li>{@code status}：1-进行中 / 2-已挂起 / 3-已完成 / 9-已退回 / 99-已作废；</li>
 *   <li>{@code timeOutStatus}：0-未超时 / 1-即将超时（预警）/ 2-已超时。</li>
 * </ul>
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Schema(description = "流程实例日历条目")
public class FlowCalendarInstanceVO {

    @Schema(description = "流程实例ID")
    private String instId;

    /**
     * 实例标题：fe_wf_inst_info.name（「工作名称配置」生成的标题，与流程详情页 profile.name 同源），
     * 未配置标题表达式时为流程定义名。
     */
    @Schema(description = "实例标题（与流程详情页标题同源）")
    private String title;

    @Schema(description = "流水号")
    private String sn;

    @Schema(description = "发起人姓名")
    private String starterName;

    @Schema(description = "当前办理人")
    private String curhandler;

    @Schema(description = "当前步骤名称")
    private String stepName;

    @Schema(description = "紧急程度")
    private String urgency;

    @Schema(description = "业务类型")
    private String businessType;

    @Schema(description = "实例状态: 1-进行中 2-已挂起 3-已完成 9-已退回 99-已作废")
    private Integer status;

    @Schema(description = "挂起状态: 0-未挂起 1-已挂起")
    private Integer holdUpStatus;

    @Schema(description = "超时状态: 0-未超时 1-即将超时(预警) 2-已超时")
    private Integer timeOutStatus;

    @Schema(description = "实例新建（发起）时间")
    private String startTime;

    @Schema(description = "审核结束时间；未办结时为 null")
    private String endTime;

    @Schema(description = "当前任务ID（用于跳转审批详情）")
    private String taskId;

    @Schema(description = "表单ID（用于跳转审批详情）")
    private String formId;

    /**
     * 流程键（对应 fe_wf_model.model_key）
     *
     * <p>20261027-chenweihua-补：前端「点击日历上的流程条 → 新窗口打开流程详情」要用它当
     * {@code definitionId}。审批列表页的「查看详情」也是用
     * {@code definitionId = procKey ?? procId} 拼 {@code /workflow/form-detail/{instId}/{definitionId}}，
     * 这里必须给同一个值，否则详情页取不到表单定义。
     */
    @Schema(description = "流程键（跳转流程详情用，充当 definitionId）")
    private String procKey;
}
