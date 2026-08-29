package org.flowengine.workflow.config;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.common.exception.IdempotentException;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

import jakarta.servlet.http.HttpServletRequest;
import java.util.stream.Collectors;

/**
 * Workflow模块全局异常处理器。
 * <p>
 * 对齐「SpringBoot 大型企事业后台高性能结构约束文档」统一异常处理要求：
 * - 每个模块必须有自己的全局异常处理器；
 * - 返回统一响应格式；
 * - 不混淆系统内外部细节；
 * - 记录完整异常堆栈。
 *
 * @author ChenWeihua
 * @note 20260402-新增：统一异常处理
 */
@Slf4j
@RestControllerAdvice(basePackages = "org.flowengine.workflow.web")
public class WorkflowGlobalExceptionHandler {

    /**
     * 流程业务异常
     */
    @ExceptionHandler(WorkflowBusinessException.class)
    @ResponseStatus(HttpStatus.OK)
    public R<Void> handleWorkflowBusinessException(WorkflowBusinessException e, HttpServletRequest request) {
        log.warn("[Workflow] 业务异常: URI={}, code={}, message={}",
                request.getRequestURI(), e.getCode(), e.getMessage());
        return R.fail(e.getCode(), e.getMessage());
    }

    /**
     * 幂等性冲突异常。
     * <p>
     * 当检测到重复请求时返回：429 Too Many Requests
     */
    @ExceptionHandler(IdempotentException.class)
    @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
    public R<Void> handleIdempotentException(IdempotentException e, HttpServletRequest request) {
        log.warn("[Workflow] 幂等性冲突: URI={}, message={}", request.getRequestURI(), e.getMessage());
        return R.fail(429, e.getMessage());
    }

    /**
     * 通用业务异常
     */
    @ExceptionHandler(ServiceException.class)
    @ResponseStatus(HttpStatus.OK)
    public R<Void> handleServiceException(ServiceException e, HttpServletRequest request) {
        log.warn("[Workflow] 业务异常: URI={}, code={}, message={}",
                request.getRequestURI(), e.getCode(), e.getMessage());
        return e.getCode() != null ? R.fail(e.getCode(), e.getMessage()) : R.fail(e.getMessage());
    }

    /**
     * 参数校验异常（JSR380）。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public R<Void> handleMethodArgumentNotValidException(MethodArgumentNotValidException e, HttpServletRequest request) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        log.warn("[Workflow] 参数校验异常: URI={}, message={}", request.getRequestURI(), message);
        return R.fail(HttpStatus.BAD_REQUEST.value(), "参数校验失败: " + message);
    }

    /**
     * 参数绑定异常
     */
    @ExceptionHandler(BindException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public R<Void> handleBindException(BindException e, HttpServletRequest request) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        log.warn("[Workflow] 参数绑定异常: URI={}, message={}", request.getRequestURI(), message);
        return R.fail(HttpStatus.BAD_REQUEST.value(), "参数绑定失败: " + message);
    }

    /**
     * 参数类型不匹配异常。
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public R<Void> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException e, HttpServletRequest request) {
        String message = String.format("参数 '%s' 类型错误，期望类型 %s",
                e.getName(), e.getRequiredType() != null ? e.getRequiredType().getSimpleName() : "未知");
        log.warn("[Workflow] 类型不匹配异常: URI={}, message={}", request.getRequestURI(), message);
        return R.fail(HttpStatus.BAD_REQUEST.value(), message);
    }

    /**
     * 404异常
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public R<Void> handleNoHandlerFoundException(NoHandlerFoundException e, HttpServletRequest request) {
        log.warn("[Workflow] 接口不存在: URI={}", request.getRequestURI());
        return R.fail(HttpStatus.NOT_FOUND.value(), "接口不存在: " + request.getRequestURI());
    }

    /**
     * 请求方法不支持。
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    @ResponseStatus(HttpStatus.METHOD_NOT_ALLOWED)
    public R<Void> handleHttpRequestMethodNotSupportedException(HttpRequestMethodNotSupportedException e, HttpServletRequest request) {
        log.warn("[Workflow] 请求方法不支持: URI={}, method={}", request.getRequestURI(), e.getMethod());
        return R.fail(HttpStatus.METHOD_NOT_ALLOWED.value(), "请求方法不支持: " + e.getMethod());
    }

    /**
     * 通用运行时异常。
     */
    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.OK)
    public R<Void> handleIllegalStateException(IllegalStateException e, HttpServletRequest request) {
        // IllegalStateException 用于"持久化校验失败"的业务语义：事务已回滚，数据未真存。
        // 返回 200 + code=500 + 原始消息，让前端能精准提示，避免被吞成"系统繁忙"。
        log.warn("[Workflow] 状态异常(业务): URI={}, message={}", request.getRequestURI(), e.getMessage());
        return R.fail(R.FAIL_CODE, e.getMessage() != null ? e.getMessage() : "操作失败");
    }

    /**
     * 通用运行时异常。
     */
    @ExceptionHandler(RuntimeException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public R<Void> handleRuntimeException(RuntimeException e, HttpServletRequest request) {
        log.error("[Workflow] 运行时异常: URI={}", request.getRequestURI(), e);
        return R.fail(HttpStatus.INTERNAL_SERVER_ERROR.value(), "系统繁忙，请稍后重试");
    }

    /**
     * 通用异常（兜底）
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public R<Void> handleException(Exception e, HttpServletRequest request) {
        log.error("[Workflow] 系统异常: URI={}", request.getRequestURI(), e);
        return R.fail(HttpStatus.INTERNAL_SERVER_ERROR.value(), "系统异常，请稍后重试");
    }
}
