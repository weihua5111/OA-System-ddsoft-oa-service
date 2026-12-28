package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.ai.vision.VisionConstants;
import org.flowengine.studio.application.ai.vision.VisionException;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-21：视觉接口错误码映射（仅作用于视觉控制器）。
 * <p>
 * 说明：{@code R.fail(String code, String msg)} 会把字符串解析为 int，无法承载 VISION_* 字符串错误码，
 * 因此统一以 {@code R.fail(msg, data)} 返回，并在 data 中给出稳定结构
 * {@code { errorCode: "VISION_*", retryable: boolean }}；不改变既有全局异常处理器。
 */
@Order(100)
@RestControllerAdvice(assignableTypes = {StudioAiVisionController.class, StudioAiVisionPreviewController.class})
public class StudioAiVisionExceptionHandler {

    @ExceptionHandler(VisionException.class)
    public R<Map<String, Object>> handleVisionException(VisionException e) {
        return failure(e.code(), e.getMessage(), e.retryable());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public R<Map<String, Object>> handleIllegalArgument(IllegalArgumentException e) {
        return failure(VisionConstants.ERR_BAD_REQUEST,
                e.getMessage() == null ? "请求参数不合法" : e.getMessage(), false);
    }

    private static R<Map<String, Object>> failure(String errorCode, String message, boolean retryable) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("errorCode", errorCode);
        data.put("retryable", retryable);
        return R.fail(message, data);
    }
}
