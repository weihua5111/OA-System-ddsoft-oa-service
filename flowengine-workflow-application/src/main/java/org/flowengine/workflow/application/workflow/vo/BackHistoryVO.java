package org.flowengine.workflow.application.workflow.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

/**
 * 退回历史VO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(description = "退回历史VO")
public record BackHistoryVO(
    @Schema(description = "退回记录ID")
    Long id,

    @Schema(description = "来源步骤名称")
    String fromStepName,

    @Schema(description = "退回人ID")
    String fromUserId,

    @Schema(description = "退回人姓名")
    String fromUserName,

    @Schema(description = "目标步骤名称")
    String toStepName,

    @Schema(description = "目标用户ID")
    String toUserId,

    @Schema(description = "目标用户姓名")
    String toUserName,

    @Schema(description = "退回时间")
    LocalDateTime backTime,

    @Schema(description = "退回类型: 1-退回发起人, 2-退回上一步, 3-退回指定步骤")
    Integer backType,

    @Schema(description = "退回意见")
    String opinion
) {}
