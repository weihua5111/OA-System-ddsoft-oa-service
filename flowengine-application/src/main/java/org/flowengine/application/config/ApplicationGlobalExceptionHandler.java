package org.flowengine.application.config;

import cn.dev33.satoken.exception.NotLoginException;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.stream.Collectors;

import org.flowengine.common.web.utils.ClientDisconnectUtils;
import org.springframework.http.converter.HttpMessageNotWritableException;

/**
 * Application模块全局异常处理器
 * <p>
 * 遵循《SpringBoot 大型企业后台高性能架构限制注解》统一异常处理要求：
 * - 每个模块必须有独立的全局异常处理器
 * - Application层作为编排层，异常处理器作为底座
 * - 返回统一响应格式
 * - 不与系统内部细节耦合
 * - 记录完整异常堆栈
 * <p>
 * 配置开关：flowengine.application.enabled（默认true）
 *
 * @author ChenWeihua
 * @note 20260402-新增：统一异常处理
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "flowengine.application", name = "enabled", havingValue = "true", matchIfMissing = true)
@RestControllerAdvice(basePackages = "org.flowengine.application")
@Order(200)
public class ApplicationGlobalExceptionHandler {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ApplicationGlobalExceptionHandler.class);

    /**
     * 业务异常处理
     */
    @ExceptionHandler(ServiceException.class)
    @ResponseStatus(HttpStatus.OK)
    public R<Void> handleServiceException(ServiceException e, HttpServletRequest request) {
        log.warn("[Application] 业务异常: URI={}, code={}, message={}",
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
        log.warn("[Application] 参数校验异常: URI={}, message={}", request.getRequestURI(), message);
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
        log.warn("[Application] 参数绑定异常: URI={}, message={}", request.getRequestURI(), message);
        return R.fail(HttpStatus.BAD_REQUEST.value(), "参数绑定失败: " + message);
    }

    /**
     * 参数类型不匹配异常
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public R<Void> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException e, HttpServletRequest request) {
        String message = String.format("参数 '%s' 类型错误，期望类型 %s",
                e.getName(), e.getRequiredType() != null ? e.getRequiredType().getSimpleName() : "未知");
        log.warn("[Application] 类型不匹配异常: URI={}, message={}", request.getRequestURI(), message);
        return R.fail(HttpStatus.BAD_REQUEST.value(), message);
    }

    /**
     * 404异常
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public R<Void> handleNoHandlerFoundException(NoHandlerFoundException e, HttpServletRequest request) {
        log.warn("[Application] 接口不存在: URI={}", request.getRequestURI());
        return R.fail(HttpStatus.NOT_FOUND.value(), "接口不存在 " + request.getRequestURI());
    }

    /**
     * 请求方法不支持
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    @ResponseStatus(HttpStatus.METHOD_NOT_ALLOWED)
    public R<Void> handleHttpRequestMethodNotSupportedException(HttpRequestMethodNotSupportedException e, HttpServletRequest request) {
        log.warn("[Application] 请求方法不支持: URI={}, method={}", request.getRequestURI(), e.getMethod());
        return R.fail(HttpStatus.METHOD_NOT_ALLOWED.value(), "请求方法不支持 " + e.getMethod());
    }

    /**
     * IO异常处理（主要是SSE/WebSocket断开连接的正常情况）
     * "你的主机中的软件中止了一个已建立的连接" 这类异常不需要记录为ERROR
     */
    @ExceptionHandler(IOException.class)
    @ResponseStatus(HttpStatus.OK)
    public R<Void> handleIOException(IOException e, HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (ClientDisconnectUtils.isClientDisconnect(e)
                || uri.contains("/sse/") || uri.contains("/sse") || uri.contains("/ws")) {
            log.debug("[SSE/WS/IO] 连接已断开: URI={}, error={}", uri, e.getMessage());
            return null;
        }
        log.warn("[IO] IO异常: URI={}, error={}", uri, e.getMessage());
        return R.ok();
    }

    /**
     * 客户端中断导致响应写失败（常见于 /fe/im/message/history 切换会话时取消上一次请求）
     */
    @ExceptionHandler(HttpMessageNotWritableException.class)
    public void handleHttpMessageNotWritable(HttpMessageNotWritableException e, HttpServletRequest request) {
        if (ClientDisconnectUtils.isClientDisconnect(e)) {
            log.debug("[Application] 客户端已断开，响应写入中止: URI={}, cause={}",
                    request.getRequestURI(), e.getMostSpecificCause().getMessage());
            return;
        }
        log.error("[Application] 响应序列化失败: URI={}", request.getRequestURI(), e);
    }

    /**
     * 【2026-08-08 新增】Sa-Token 未登录异常处理
     * <p>
     * 背景：{@code @SaCheckLogin} 注解由 SaInterceptor 拦截后抛 NotLoginException，
     * 该异常是 RuntimeException 子类，会被本类底部的 handleRuntimeException 兜底捕获，
     * 被错记为 ERROR 并返回 500。正确做法是识别为 401 Unauthorized 让前端 axios 拦截器
     * 自动跳登录页。
     * <p>
     * 触发场景：
     * - 前端 token 过期/被踢下线后仍在 IM / 业务接口发起请求
     * - 浏览器隐身模式或 localStorage 被清空，路由守卫放行了但是请求头没 Authorization
     * - 前端 WebSocket 健康探测（/fe/im/session/list 探测）未走 axios 拦截器，未带 token
     *
     * @param e        sa-token 抛出的 NotLoginException
     * @param request  当前请求，用于日志
     * @return 401 响应，body 用 R.fail 包业务码 401，让前端能识别并跳登录页
     */
    @ExceptionHandler(NotLoginException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public R<Void> handleNotLoginException(NotLoginException e, HttpServletRequest request) {
        // 【2026-08-08 修复】WARN 级别而非 ERROR：401 是预期的鉴权失败，不应该刷 ERROR 日志
        log.warn("[Application] 未登录/登录已失效: URI={}, type={}, message={}",
                request.getRequestURI(), e.getType(), e.getMessage());
        return R.fail(HttpStatus.UNAUTHORIZED.value(), "未登录或登录已失效，请重新登录");
    }

    /**
     * 通用运行时异常
     */
    @ExceptionHandler(RuntimeException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public R<Void> handleRuntimeException(RuntimeException e, HttpServletRequest request) {
        if (ClientDisconnectUtils.isClientDisconnect(e)) {
            log.debug("[Application] 客户端已断开: URI={}, msg={}", request.getRequestURI(), e.getMessage());
            return null;
        }
        log.error("[Application] 运行时异常: URI={}", request.getRequestURI(), e);
        return R.fail(HttpStatus.INTERNAL_SERVER_ERROR.value(), "系统繁忙，请稍后重试");
    }

    /**
     * 通用异常（兜底）
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public R<Void> handleException(Exception e, HttpServletRequest request) {
        if (ClientDisconnectUtils.isClientDisconnect(e)) {
            log.debug("[Application] 客户端已断开: URI={}, msg={}", request.getRequestURI(), e.getMessage());
            return null;
        }
        log.error("[Application] 系统异常: URI={}", request.getRequestURI(), e);
        return R.fail(HttpStatus.INTERNAL_SERVER_ERROR.value(), "系统异常，请稍后重试");
    }
}