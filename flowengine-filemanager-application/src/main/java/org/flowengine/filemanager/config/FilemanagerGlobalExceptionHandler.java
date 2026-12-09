package org.flowengine.filemanager.config;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.core.annotation.Order;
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
import org.springframework.web.servlet.resource.NoResourceFoundException;

import jakarta.servlet.http.HttpServletRequest;
import java.util.stream.Collectors;

/**
 * Filemanager模块全局异常处理器
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》统一异常处理要求：
 * - 每个模块必须有独立的全局异常处理器
 * - 返回统一响应格式
 * - 不泄露系统内部细节
 * - 记录完整异常堆栈
 *
 * ：统一异常处理
 */
@Slf4j
@RestControllerAdvice(basePackages = "org.flowengine.filemanager.web")
// 100：域专属 advice 统一 100 档。
@Order(100)
public class FilemanagerGlobalExceptionHandler {

    /**
     * 业务异常处理
     */
    @ExceptionHandler(ServiceException.class)
    @ResponseStatus(HttpStatus.OK)
    public R<Void> handleServiceException(ServiceException e, HttpServletRequest request) {
        log.warn("[Filemanager] 业务异常: URI={}, code={}, message={}",
                request.getRequestURI(), e.getCode(), e.getMessage());
        return e.getCode() != 0 ? R.fail(e.getCode(), e.getMessage()) : R.fail(e.getMessage());
    }

    /**
     * 参数校验异常（JSR380）
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public R<Void> handleMethodArgumentNotValidException(MethodArgumentNotValidException e, HttpServletRequest request) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        log.warn("[Filemanager] 参数校验异常: URI={}, message={}", request.getRequestURI(), message);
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
        log.warn("[Filemanager] 参数绑定异常: URI={}, message={}", request.getRequestURI(), message);
        return R.fail(HttpStatus.BAD_REQUEST.value(), "参数绑定失败: " + message);
    }

    /**
     * 参数类型不匹配异常
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public R<Void> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException e, HttpServletRequest request) {
        String message = String.format("参数 '%s' 类型错误，期望类型: %s",
                e.getName(), e.getRequiredType() != null ? e.getRequiredType().getSimpleName() : "未知");
        log.warn("[Filemanager] 类型不匹配异常: URI={}, message={}", request.getRequestURI(), message);
        return R.fail(HttpStatus.BAD_REQUEST.value(), message);
    }

    /**
     * 404异常
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public R<Void> handleNoHandlerFoundException(NoHandlerFoundException e, HttpServletRequest request) {
        log.warn("[Filemanager] 接口不存在: URI={}", request.getRequestURI());
        return R.fail(HttpStatus.NOT_FOUND.value(), "接口不存在: " + request.getRequestURI());
    }

    /**
     * 静态资源不存在异常
     */
    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public R<Void> handleNoResourceFoundException(NoResourceFoundException e, HttpServletRequest request) {
        log.warn("[Filemanager] 静态资源不存在: URI={}", request.getRequestURI());
        return R.fail(HttpStatus.NOT_FOUND.value(), "文件不存在: " + request.getRequestURI());
    }

    /**
     * 请求方法不支持
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    @ResponseStatus(HttpStatus.METHOD_NOT_ALLOWED)
    public R<Void> handleHttpRequestMethodNotSupportedException(HttpRequestMethodNotSupportedException e, HttpServletRequest request) {
        log.warn("[Filemanager] 请求方法不支持: URI={}, method={}", request.getRequestURI(), e.getMethod());
        return R.fail(HttpStatus.METHOD_NOT_ALLOWED.value(), "请求方法不支持: " + e.getMethod());
    }

    /**
     * 通用运行时异常
     */
    @ExceptionHandler(RuntimeException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public R<Void> handleRuntimeException(RuntimeException e, HttpServletRequest request) {
        log.error("[Filemanager] 运行时异常: URI={}", request.getRequestURI(), e);
        return R.fail(HttpStatus.INTERNAL_SERVER_ERROR.value(), "系统繁忙，请稍后重试");
    }

    /**
     * 通用异常（兜底）
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public R<Void> handleException(Exception e, HttpServletRequest request) {
        log.error("[Filemanager] 系统异常: URI={}", request.getRequestURI(), e);
        return R.fail(HttpStatus.INTERNAL_SERVER_ERROR.value(), "系统异常，请稍后重试");
    }
}