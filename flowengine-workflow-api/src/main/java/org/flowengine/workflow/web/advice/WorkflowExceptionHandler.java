package org.flowengine.workflow.web.advice;

import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.common.core.domain.R;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

/**
 * v3.0 工作流全局异常映射
 *
 * <p>把 {@link WorkflowBusinessException} 映射到合适的 HTTP 状态码：
 * <ul>
 *   <li>ETAG_MISMATCH              → 412 Precondition Failed</li>
 *   <li>PROC_VERSION_NOT_FOUND     → 404 Not Found</li>
 *   <li>STEP_SETTING_NOT_FOUND     → 404 Not Found（PR #1）</li>
 *   <li>PROC_VERSION_NOT_DRAFT     → 409 Conflict</li>
 *   <li>PATCH_PATH_CONFLICT        → 409 Conflict</li>
 *   <li>STEP_LOCKED_BY_OTHER       → 409 Conflict</li>
 *   <li>PROC_CONTENT_UNCHANGED     → 409 Conflict</li>
 *   <li>PROC_VERSION_FROZEN        → 409 Conflict（PR #2）</li>
 *   <li>STEP_HAS_NO_APPROVER       → 400 Bad Request（PR #3）</li>
 *   <li>BPMN_STEP_NOT_FOUND        → 400 Bad Request</li>
 *   <li>PROC_NO_STEPS              → 400 Bad Request</li>
 *   <li>INTERNAL_ERROR             → 500 Internal Server Error</li>
 * </ul>
 *
 * <p>响应体统一格式：
 * <pre>
 * {
 *   "code": 412,
 *   "msg": "If-Match etag 已过期，请刷新后再试",
 *   "data": { "errorCode": "ETAG_MISMATCH", "expected": "...", "actual": "..." }
 * }
 * </pre>
 *
 * <p><b>本类刻意不加 {@code @Order}，因此当前不可达 —— 不要「顺手修好」，也不要删。</b>
 * {@code ExceptionHandlerExceptionResolver} 按 advice 顺序命中即停、不看异常类型特异性，
 * 无 {@code @Order} 一律按最低优先级处理，于是 workflow 的
 * {@code WorkflowGlobalExceptionHandler} / {@code WorkflowBusinessExceptionHandler}（
 * 原 {@code WorkflowApplicationExceptionHandler} 与 {@code WorkflowDomainExceptionHandler} 已合并进它，均 {@code @Order(100)}）会先命中。
 * 本类的 errorCode→HTTP 状态映射（412 / 404 / 409 / 410 / 403 / 400）是这份独有能力
 * 目前唯一的实现处：激活它会让 workflow 全部接口在这些错误码上从 HTTP 200 集体变 4xx，
 * 前端 axios 拦截器按请求失败处理，属大面积行为变更；删掉则丢掉将来激活的选项。
 * ADR-0007 Trade-offs 亦已明确「放弃 HTTP 状态码直接映射，统一 200 + 业务错误码」。
 * 解除条件与存量登记见 {@code scripts/arch/exception-advice-baseline.txt}。
 *
 * @see WorkflowApplicationExceptionHandler 为什么新建一个而不激活本类
 */
@RestControllerAdvice
public class WorkflowExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(WorkflowExceptionHandler.class);

    @ExceptionHandler(WorkflowBusinessException.class)
    public ResponseEntity<R<Map<String, Object>>> handleBusiness(WorkflowBusinessException e) {
        HttpStatus status = mapStatus(e.getErrorCode());
        log.warn("WorkflowBusinessException: code={}, msg={}", e.getErrorCode(), e.getMessage());

        Map<String, Object> data = new HashMap<>();
        data.put("errorCode", e.getErrorCode());
        if (e.getData() != null) {
            data.put("detail", e.getData());
        }
        return ResponseEntity.status(status).body(new R<>(status.value(), e.getMessage(), data));
    }

    private HttpStatus mapStatus(String code) {
        if (code == null) return HttpStatus.INTERNAL_SERVER_ERROR;
        return switch (code) {
            case "ETAG_MISMATCH"          -> HttpStatus.PRECONDITION_FAILED;       // 412
            case "PROC_VERSION_NOT_FOUND",
                 "STEP_SETTING_NOT_FOUND",
                 // 详情页实例查不到时新增的业务码，语义就是「资源不存在」，
                 // 走 500 会让监控看板把它当服务端故障报警。
                 "INSTANCE_NOT_FOUND"      -> HttpStatus.NOT_FOUND;                  // 404
            case "PROC_VERSION_NOT_DRAFT",
                 "PATCH_PATH_CONFLICT",
                 "STEP_LOCKED_BY_OTHER",
                 "PROC_CONTENT_UNCHANGED",
                 "PROC_NOT_ALL_DRAFT",
                 "PROC_VERSION_FROZEN"    -> HttpStatus.CONFLICT;                   // 409
            // 实例已结束还来改业务数据，是状态冲突而非服务故障。
            case "INSTANCE_ALREADY_ENDED",
                 // 流程已挂起冻结：状态冲突，不是服务端故障
                 "INSTANCE_FROZEN"        -> HttpStatus.CONFLICT;                   // 409
            // 软删除的实例对普通用户等同于已消失，但保留可诊断的 410 语义
            case "INSTANCE_DELETED"      -> HttpStatus.GONE;                       // 410
            // 越权访问必须是 403。用 500 会让监控看板把它当服务端故障，
            // 而且前端会走「未知错误」提示，用户不知道自己只是没权限。
            case "INSTANCE_ACCESS_DENIED" -> HttpStatus.FORBIDDEN;                  // 403
            case "PROC_NO_STEPS",
                 "STEP_HAS_NO_APPROVER",
                 // 目标步骤办理人为空属提交参数问题，400 而非 500
                 "STEP_HANDLER_EMPTY",
                 "BPMN_STEP_NOT_FOUND"    -> HttpStatus.BAD_REQUEST;                // 400
            default                       -> HttpStatus.INTERNAL_SERVER_ERROR;     // 500
        };
    }
}