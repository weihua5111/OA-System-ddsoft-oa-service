package org.flowengine.indicator.api.controller;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 20261115-chenweihua
 * 指标模块异常语义（任务书 §4：业务失败必须返回非 2xx）。
 *
 * 为什么需要模块级 advice：全局 ApplicationGlobalExceptionHandler 把 ServiceException
 * 映射成 HTTP 200 + code=500（RuoYi 惯例），而本模块前端 DS 依赖 HTTP 状态区分
 * 「读降级 / 写报错」——200 会被当成成功。故用 basePackages 限定本模块控制器，
 * @Order(100) 优先于全局 advice 命中，把 ServiceException.code 映射为真实 HTTP 状态。
 * 不改全局处理器（范围外，问题报告第 7 节留档）。
 */
@Slf4j
@Order(100)
@RestControllerAdvice(basePackages = "org.flowengine.indicator.api.controller")
public class IndicatorExceptionAdvice {

    /** 业务异常：code 即 HTTP 状态（400/403/404/409/422），其余兜底 500 */
    @ExceptionHandler(ServiceException.class)
    public ResponseEntity<R<Void>> handleServiceException(ServiceException e) {
        int code = e.getCode() != null ? e.getCode() : 500;
        int http = switch (code) {
            case 400, 403, 404, 409, 422 -> code;
            default -> 500;
        };
        return ResponseEntity.status(http).body(R.fail(code, e.getMessage()));
    }

    /** 兜底：未预期异常一律 500，明细只进日志不外泄 */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<R<Void>> handleRuntimeException(RuntimeException e) {
        log.error("[指标监测] 系统异常", e);
        return ResponseEntity.status(500).body(R.fail(500, "系统异常，请稍后重试"));
    }
}