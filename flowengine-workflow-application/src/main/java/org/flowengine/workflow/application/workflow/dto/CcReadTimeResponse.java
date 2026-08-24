package org.flowengine.workflow.application.workflow.dto;

import java.time.LocalDateTime;

/**
 * CC阅读时间响应
 */
public record CcReadTimeResponse(
    boolean success,
    String message,
    LocalDateTime readTime
) {
    public static CcReadTimeResponse ok(LocalDateTime readTime) {
        return new CcReadTimeResponse(true, "success", readTime);
    }

    public static CcReadTimeResponse fail(String message) {
        return new CcReadTimeResponse(false, message, null);
    }
}
