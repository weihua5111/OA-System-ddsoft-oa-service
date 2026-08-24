package org.flowengine.workflow.web.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 催办历史记录VO
 *
 * @author 陈伟华 Developer
 * @since JDK 25
 */
@Schema(description = "催办历史记录")
public record UrgeHistoryVO(
        @Schema(description = "催办记录ID")
        Long id,

        @Schema(description = "催办人ID")
        String fromUserId,

        @Schema(description = "催办人名称")
        String fromUserName,

        @Schema(description = "被催办人ID")
        String toUserId,

        @Schema(description = "被催办人名称")
        String toUserName,

        @Schema(description = "步骤ID")
        String stepId,

        @Schema(description = "步骤名称")
        String stepName,

        @Schema(description = "催办时间")
        LocalDateTime urgeTime,

        @Schema(description = "催办类型: SINGLE=单独催办, ALL=催办全部")
        String urgeType,

        @Schema(description = "催办结果: SUCCESS=成功, SKIPPED=跳过, FAILED=失败")
        String resultCode,

        @Schema(description = "催办备注")
        String remark
) {}
