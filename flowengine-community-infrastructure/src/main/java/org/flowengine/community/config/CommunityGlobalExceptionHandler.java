package org.flowengine.community.config;

import org.flowengine.common.core.domain.R;
import org.flowengine.community.common.exception.CommunityBusinessException;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.util.stream.Collectors;

/**
 * 社区模块全局异常处理器
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第五章5.1节要求：
 * - 每个模块必须有独立的全局异常处理器
 * - 自定义本模块业务异常
 * </p>
 */
@RestControllerAdvice
public class CommunityGlobalExceptionHandler {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CommunityGlobalExceptionHandler.class);

    /**
     * 社区业务异常
     */
    @ExceptionHandler(CommunityBusinessException.class)
    @ResponseStatus(HttpStatus.OK)
    public R<Void> handleCommunityBusinessException(CommunityBusinessException e) {
        log.warn("[Community] 业务异常: code={}, message={}", e.getCode(), e.getMessage());
        return R.fail(500, e.getMessage());
    }

    /**
     * 参数校验异常（JSR380）
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public R<Void> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        log.warn("[Community] 参数校验异常: {}", message);
        return R.fail(HttpStatus.BAD_REQUEST.value(), "参数校验失败: " + message);
    }

    /**
     * 参数绑定异常
     */
    @ExceptionHandler(BindException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public R<Void> handleBindException(BindException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        log.warn("[Community] 参数绑定异常: {}", message);
        return R.fail(HttpStatus.BAD_REQUEST.value(), "参数绑定失败: " + message);
    }

    /**
     * 404异常
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public R<Void> handleNoHandlerFoundException(NoHandlerFoundException e) {
        log.warn("[Community] 接口不存在: {}", e.getRequestURL());
        return R.fail(HttpStatus.NOT_FOUND.value(), "接口不存在: " + e.getRequestURL());
    }

    /**
     * 请求方法不支持
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    @ResponseStatus(HttpStatus.METHOD_NOT_ALLOWED)
    public R<Void> handleHttpRequestMethodNotSupportedException(HttpRequestMethodNotSupportedException e) {
        log.warn("[Community] 请求方法不支持: {}", e.getMessage());
        return R.fail(HttpStatus.METHOD_NOT_ALLOWED.value(), "请求方法不支持: " + e.getMethod());
    }

    /**
     * 通用运行时异常
     */
    @ExceptionHandler(RuntimeException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public R<Void> handleRuntimeException(RuntimeException e) {
        log.error("[Community] 运行时异常", e);
        return R.fail(HttpStatus.INTERNAL_SERVER_ERROR.value(), "系统繁忙: " + e.getMessage());
    }

    /**
     * 通用异常（兜底）
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public R<Void> handleException(Exception e) {
        log.error("[Community] 系统异常", e);
        return R.fail(HttpStatus.INTERNAL_SERVER_ERROR.value(), "系统异常: " + e.getMessage());
    }
}
