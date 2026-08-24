package org.flowengine.workflow.application.workflow.dto;

/**
 * CC响应
 */
public record CcResponse(
    boolean success,
    String message,
    int count,
    java.util.List<CcUserInfo> data
) {
    public static CcResponse ok() {
        return new CcResponse(true, "success", 0, java.util.List.of());
    }

    public static CcResponse ok(int count, java.util.List<CcUserInfo> data) {
        return new CcResponse(true, "success", count, data);
    }

    public static CcResponse ok(String message) {
        return new CcResponse(true, message, 0, java.util.List.of());
    }

    public static CcResponse fail(String message) {
        return new CcResponse(false, message, 0, java.util.List.of());
    }

    public static CcResponse fail() {
        return new CcResponse(false, "操作失败", 0, java.util.List.of());
    }

    public record CcUserInfo(String userId, String userName, Long ccId) {}
}
