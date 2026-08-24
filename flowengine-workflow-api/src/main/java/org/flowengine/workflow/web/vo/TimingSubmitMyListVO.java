package org.flowengine.workflow.web.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 定时提交列表项VO - 用于用户自己的定时提交列表
 *
 * @author 陈伟华 Developer
 * @since JDK 25
 */
@Schema(description = "定时提交列表项")
public record TimingSubmitMyListVO(
        @Schema(description = "定时提交ID")
        Long timingId,

        @Schema(description = "流程实例ID")
        String instId,

        @Schema(description = "任务ID")
        String taskId,

        @Schema(description = "流程名称")
        String procName,

        @Schema(description = "工作名称/标题")
        String title,

        @Schema(description = "当前步骤名称")
        String stepName,

        @Schema(description = "定时提交时间")
        LocalDateTime timingSubmitTime,

        @Schema(description = "状态: pending=待执行, executed=已执行, cancelled=已取消, failed=失败")
        String status,

        @Schema(description = "审批意见")
        String opinion,

        @Schema(description = "创建时间")
        LocalDateTime createTime
) {}
