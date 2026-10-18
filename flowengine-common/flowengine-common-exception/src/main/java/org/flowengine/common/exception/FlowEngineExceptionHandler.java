package org.flowengine.common.exception;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器
 * 20260404-重命名：避免与 ruoyi-common 的 GlobalExceptionHandler 冲突
 */
@Slf4j
@RestControllerAdvice("org.flowengine.common.exception")
public class FlowEngineExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    @ResponseStatus(HttpStatus.OK)
    public R<Void> handleBusinessException(BusinessException e) {
        log.warn("业务异常: {}", e.getMessage());
        return R.fail(e.getCode(), e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public R<Void> handleValidException(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldError().getDefaultMessage();
        log.warn("参数校验失败: {}", message);
        return R.fail(400, message);
    }

    @ExceptionHandler(BindException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public R<Void> handleBindException(BindException e) {
        String message = e.getBindingResult().getFieldError().getDefaultMessage();
        log.warn("参数绑定失败: {}", message);
        return R.fail(400, message);
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public R<Void> handleException(Exception e) {
        // 20261018-chenweihua-安全整改（M-14）：原先是 "系统异常: " + e.getMessage()，
        // 把任意异常的 message 原样回显。这条兜底分支会接到所有未被上面处理器接住的异常，
        // message 由底层库拼装，可能含 SQL 片段、表名列名、绝对路径、内部类名。
        // 完整堆栈仍在日志里，对外只回固定文案。
        log.error("系统异常", e);
        return R.fail(500, "系统处理异常，请联系管理员");
    }
}
