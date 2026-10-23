package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 任务汇报创建/更新入参
 *
 * <p>20261023-chenweihua：扩展结构化汇报字段，参与人每次汇报需说明
 * 完成了什么工作事项、是否完成（未完成填完成百分比）、实际投入工时、
 * 遇到的问题、如何解决、需要什么支持、下一步工作；content 保留为富文本「说明」，
 * 前端必填校验以 content 为准，其余字段允许为空以兼容历史调用方。
 *
 * @param taskId     任务 id
 * @param content    汇报说明（富文本 HTML）
 * @param reportType 汇报类型 daily/week/stage/custom，为空按 daily
 * @param workDate   汇报归属日期(YYYY-MM-DD 或 YYYY-Www)，为空取当天
 * @param workItems  本期完成的工作事项
 * @param finished   是否完成任务 NULL未表态 0未完成 1已完成
 * @param finishProgress 未完成时的完成百分比 0-100
 * @param actualHours 本期实际投入工时（小时）
 * @param problems   遇到的问题
 * @param solutions  如何解决
 * @param supports   需要的支持
 * @param nextPlan   下一步工作
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskReportCreateDTO(
        @NotNull Long taskId,
        @NotBlank String content,
        String reportType,
        String workDate,
        String workItems,
        Integer finished,
        @Min(0) @Max(100) Integer finishProgress,
        @Min(0) Integer actualHours,
        String problems,
        String solutions,
        String supports,
        String nextPlan
) {
}
