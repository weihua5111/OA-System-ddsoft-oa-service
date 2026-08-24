package org.flowengine.workflow.application.workflow.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 抄送历史记录VO - Application层使用
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(name = "CcHistoryVO", description = "抄送历史记录VO")
public record CcHistoryVO(
        @Schema(description = "抄送记录ID")
        Long id,

        @Schema(description = "抄送人ID")
        String ccFromUserId,

        @Schema(description = "抄送人名称")
        String ccFromUserName,

        @Schema(description = "被抄送人ID")
        String ccToUserId,

        @Schema(description = "被抄送人名称")
        String ccToUserName,

        @Schema(description = "步骤ID")
        String stepId,

        @Schema(description = "步骤名称")
        String stepName,

        @Schema(description = "抄送意见")
        String opinion,

        @Schema(description = "抄送时间")
        LocalDateTime ccTime,

        @Schema(description = "阅读时间")
        LocalDateTime readTime,

        @Schema(description = "是否已读")
        boolean isRead
) {}
