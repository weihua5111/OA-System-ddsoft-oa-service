package org.flowengine.workflow.application.workflow.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 抄送任务VO - Application层使用
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(name = "CcTaskVO", description = "抄送任务VO")
public record CcTaskVO(
        @Schema(description = "抄送记录ID")
        Long id,

        @Schema(description = "流程实例ID")
        String instId,

        @Schema(description = "流程定义ID")
        String procId,

        @Schema(description = "流程名称")
        String procName,

        @Schema(description = "标题")
        String title,

        @Schema(description = "步骤ID")
        String stepId,

        @Schema(description = "步骤名称")
        String stepName,

        @Schema(description = "发起人ID")
        String starterId,

        @Schema(description = "发起人名称")
        String starterName,

        @Schema(description = "紧急程度")
        String urgency,

        @Schema(description = "抄送时间")
        LocalDateTime ccTime,

        @Schema(description = "阅读时间")
        LocalDateTime readTime,

        @Schema(description = "是否已读")
        boolean isRead
) {}
