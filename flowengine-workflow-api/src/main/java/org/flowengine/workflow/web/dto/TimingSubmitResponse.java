package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 定时提交响应DTO
 *
 * @author 陈伟华 Developer
 * @since JDK 25
 */
@Schema(description = "定时提交响应")
public record TimingSubmitResponse(
        @Schema(description = "是否成功")
        boolean success,

        @Schema(description = "定时提交ID")
        Long timingId,

        @Schema(description = "定时提交时间")
        String timingSubmitTime,

        @Schema(description = "状态: pending=待执行, executed=已执行, cancelled=已取消, failed=失败")
        String status,

        @Schema(description = "错误消息")
        String message
) {
    public static TimingSubmitResponse success(Long timingId, String timingSubmitTime) {
        return new TimingSubmitResponse(true, timingId, timingSubmitTime, "pending", null);
    }

    public static TimingSubmitResponse fail(String message) {
        return new TimingSubmitResponse(false, null, null, null, message);
    }

    public static TimingSubmitResponse cancelled() {
        return new TimingSubmitResponse(true, null, null, "cancelled", null);
    }
}
