package org.flowengine.audit.api.controller;

import cn.dev33.satoken.exception.NotLoginException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.web.utils.ClientDisconnectUtils;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 内控审计模块异常语义：业务失败返回真实 HTTP 状态（400/403/404/409/422/503），消息带 AUD-* 错误码。
 * 仅作用于本模块控制器，不改全局处理器。
 */
@Slf4j
@Order(50)
@RestControllerAdvice(basePackages = "org.flowengine.audit.api.controller")
public class AuditExceptionAdvice {

    @ExceptionHandler(ServiceException.class)
    public ResponseEntity<R<Void>> handleService(ServiceException e) {
        int code = e.getCode() == null ? 500 : e.getCode();
        int http = switch (code) {
            case 400, 403, 404, 409, 422, 503 -> code;
            default -> 500;
        };
        return ResponseEntity.status(http).body(R.fail(code, e.getMessage()));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    public ResponseEntity<R<Void>> handleBadRequest(Exception e) {
        return ResponseEntity.status(400).body(R.fail(400, "AUD-400 请求参数格式错误"));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<R<Void>> handleDataAccess(DataAccessException e) {
        log.error("audit data access error", e);
        return ResponseEntity.status(500).body(R.fail(500, "AUD-500 数据访问异常，请稍后重试"));
    }

    /** 客户端在响应写完前断开（切页面/取消请求/客户端超时）导致的写失败：不是服务端异常，不再按 ERROR 刷堆栈 */
    @ExceptionHandler(HttpMessageNotWritableException.class)
    public void handleNotWritable(HttpMessageNotWritableException e, HttpServletRequest request) {
        if (ClientDisconnectUtils.isClientDisconnect(e)) {
            log.debug("audit 客户端已断开，响应写入中止: URI={}, cause={}",
                    request.getRequestURI(), e.getMostSpecificCause().getMessage());
            return;
        }
        log.error("audit 响应序列化失败: URI={}", request.getRequestURI(), e);
    }

    /** 未登录/登录已失效按 401 返回，避免被兜底成 500 并刷 ERROR */
    @ExceptionHandler(NotLoginException.class)
    public ResponseEntity<R<Void>> handleNotLogin(NotLoginException e) {
        return ResponseEntity.status(401).body(R.fail(401, "未登录或登录已失效，请重新登录"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<R<Void>> handleOther(Exception e) {
        log.error("audit unexpected error", e);
        return ResponseEntity.status(500).body(R.fail(500, "AUD-500 服务内部异常"));
    }
}