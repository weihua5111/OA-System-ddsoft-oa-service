package org.flowengine.workflow.application.workflow.dto;

/**
 * 定时提交响应
 */
public record TimingSubmitResponse(
    boolean success,
    String message,
    Long data
) {
    public static TimingSubmitResponse success(Long data) {
        return new TimingSubmitResponse(true, "success", data);
    }

    public static TimingSubmitResponse success(String message, Long data) {
        return new TimingSubmitResponse(true, message, data);
    }

    public static TimingSubmitResponse success(Long data, String message) {
        return new TimingSubmitResponse(true, message, data);
    }

    public static TimingSubmitResponse success(String message, String data) {
        return new TimingSubmitResponse(true, message, data != null ? Long.parseLong(data) : null);
    }

    public static TimingSubmitResponse success(String data) {
        return new TimingSubmitResponse(true, "success", Long.parseLong(data));
    }

    public static TimingSubmitResponse fail(String message) {
        return new TimingSubmitResponse(false, message, null);
    }

    public static TimingSubmitResponse cancelled() {
        return new TimingSubmitResponse(true, "已取消", null);
    }
}
