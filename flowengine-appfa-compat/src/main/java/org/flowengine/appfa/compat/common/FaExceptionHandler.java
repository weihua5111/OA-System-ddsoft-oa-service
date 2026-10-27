package org.flowengine.appfa.compat.common;

import cn.dev33.satoken.exception.NotLoginException;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.web.utils.ClientDisconnectUtils;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 20261027-chenweihua-appfa兼容层异常出口（仅覆盖 org.flowengine.appfa.compat 包，
 * 不影响全局 GlobalExceptionHandler 对 PC 端接口的处理）。
 * 未登录必须回 FaResult{code:"040000"}：appfa 拦截器据此触发自动重登链路；
 * 全局 handler 的 R{code:401,msg:"认证失败"} 不在 appfa 的未登录关键词表里，会误判为业务错误。
 */
@Slf4j
@Order(1)
@RestControllerAdvice(basePackages = "org.flowengine.appfa.compat")
public class FaExceptionHandler {

    @ExceptionHandler(NotLoginException.class)
    public FaResult handleNotLogin(NotLoginException e) {
        log.debug("[FaException] 未登录: {}", e.getMessage());
        return FaResult.notLogin("登录已过期，请重新登录");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public FaResult handleIllegalArgument(IllegalArgumentException e) {
        return FaResult.fail("110000", e.getMessage() == null ? "参数非法" : e.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public FaResult handleIllegalState(IllegalStateException e) {
        return FaResult.fail("110000", e.getMessage() == null ? "服务状态异常" : e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public FaResult handleOther(Exception e) {
        // 20261027-chenweihua：客户端断开（切路由/关页面/网络抖动）不是业务异常。
        // SSE 与长轮询是常驻连接，EventSource 关闭后容器向 WebAsyncManager 发出 error 通知，
        // Spring 抛 AsyncRequestNotUsableException（堆栈落在 startDeferredResultProcessing）。
        // 此时响应早已提交，无法再写 JSON 报文，返回 null 表示「已处理、无响应体」，
        // 只留 DEBUG 日志，避免把正常断连刷成 ERROR 堆栈。
        if (ClientDisconnectUtils.isClientDisconnect(e)) {
            log.debug("[FaException] 客户端已断开，忽略: {}", e.getMessage());
            return null;
        }
        log.error("[FaException] 兼容层未预期异常", e);
        return FaResult.fail("110000", "服务器开小差了：" + e.getMessage());
    }
}
