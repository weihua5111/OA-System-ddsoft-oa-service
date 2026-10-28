package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;

/**
 * 综合数据统计出参。
 * 20261026-chenweihua：字段名与前端 src/types/api/cmrs.ts 的 CrmSummaryVO 逐字段对齐。
 *
 * <p><b>attendanceCount 恒为 null</b>：fe_crm_* 的 27 张表里没有任何考勤数据源
 * （没有打卡表、没有考勤明细表，日程表也不承载考勤语义）。
 * 库里查不出考勤记录时填 0 等于对外宣称「本期没有人打卡」，
 * 与「本期没有考勤数据」是两回事，前端据此渲染说明卡而不是一个假的 0。
 * 补齐口径需要新增考勤明细表（user_id + 考勤日期 + 状态），由主控决定是否加表。
 */
@Data
@Schema(description = "综合数据统计")
public class CrmSummaryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 审批单总数 */
    @Schema(description = "审批单总数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer approvalCount;

    /** 任务总数 */
    @Schema(description = "任务总数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer taskCount;

    /** 工作报告总数 */
    @Schema(description = "工作报告总数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer workReportCount;

    /** 考勤数：当前数据模型下无考勤数据源，恒为 null */
    @Schema(description = "考勤数（当前无数据源，恒为 null）")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer attendanceCount;

    /** 工单总数 */
    @Schema(description = "工单总数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer workOrderCount;

    /** 短信群发已发送条数 */
    @Schema(description = "短信已发送条数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer smsSentCount;

    /** 邮件群发已发送条数 */
    @Schema(description = "邮件已发送条数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer emailSentCount;

    /** 通话记录总数 */
    @Schema(description = "通话记录总数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer callCount;
}
