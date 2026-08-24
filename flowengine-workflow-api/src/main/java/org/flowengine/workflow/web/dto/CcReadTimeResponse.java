package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 抄送阅读时间响应DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(name = "CcReadTimeResponse", description = "抄送阅读时间响应")
public record CcReadTimeResponse(
        @Schema(description = "是否成功")
        boolean success,

        @Schema(description = "阅读时间")
        LocalDateTime readTime
) {
    public static CcReadTimeResponse success(LocalDateTime readTime) {
        return new CcReadTimeResponse(true, readTime);
    }

    public static CcReadTimeResponse fail() {
        return new CcReadTimeResponse(false, null);
    }
}
