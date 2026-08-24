package org.flowengine.workflow.web.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 定时提交状态VO
 *
 * @author 陈伟华 Developer
 * @since JDK 25
 */
@Schema(description = "定时提交状态")
public record TimingSubmitStatusVO(
        @Schema(description = "定时提交ID")
        Long timingId,

        @Schema(description = "流程实例ID")
        String instId,

        @Schema(description = "任务ID")
        String taskId,

        @Schema(description = "步骤ID")
        String stepId,

        @Schema(description = "步骤名称")
        String stepName,

        @Schema(description = "定时提交时间")
        LocalDateTime timingSubmitTime,

        @Schema(description = "状态: pending=待执行, executed=已执行, cancelled=已取消, failed=失败")
        String status,

        @Schema(description = "审批意见")
        String opinion,

        @Schema(description = "审批结果: 1=同意, 2=不同意")
        Integer approvalResult,

        @Schema(description = "创建时间")
        LocalDateTime createTime,

        @Schema(description = "执行时间")
        LocalDateTime executeTime,

        @Schema(description = "执行结果")
        String executeResult
) {}
