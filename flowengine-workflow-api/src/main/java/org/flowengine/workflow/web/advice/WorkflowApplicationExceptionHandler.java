package org.flowengine.workflow.web.advice;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 20261029-chenweihua：application 层 {@link WorkflowBusinessException} 的专属异常处理器。
 *
 * <p><b>解决的问题</b>：流程详情页 {@code /workflow/process/instance/profile} 在步骤没配
 * 操作按钮时抛
 * {@code WorkflowBusinessException.instanceStepButtonConfigMissing("流程实例 xxx 的 V8 步骤 yyy
 * 未配置操作按钮（button_config 为空）")}。这类异常是<b>预期内的业务失败</b>，
 * 但因为没有任何 advice 接得住（原因见下），最终落到公共
 * {@code GlobalExceptionHandler.handleRuntimeException}，日志里打成
 * {@code ERROR ... 请求地址'...',发生未知异常.} + 整页堆栈，
 * 用户看到的只是一句「系统处理异常，请联系管理员」——真实原因被完全丢掉，
 * 运维侧还把业务失败误判成服务端故障。</p>
 *
 * <p><b>为什么已有的 {@code WorkflowExceptionHandler} 接不住</b>：它类上
 * {@code @RestControllerAdvice} <b>没有 {@code @Order}</b>。
 * {@code ExceptionHandlerExceptionResolver} 的匹配规则是「按 advice 顺序命中即停，
 * 不看异常类型的特异性」，无 {@code @Order} 的 bean 一律按最低优先级处理，
 * 同优先级时退化成 bean 注册顺序（{@code org.flowengine.common.web.handler} 字典序在前），
 * 于是公共 advice 的兜底 handler 永远抢先命中，本类的两个前辈
 * （{@code WorkflowExceptionHandler} 与 {@code WorkflowGlobalExceptionHandler}）
 * 里的专用分支今天都不可达。{@code @Order(100)} 是
 * {@code MybatisExceptionHandler} 解决同一问题的既有做法，这里沿用同一档位。</p>
 *
 * <p><b>为什么不给 {@code WorkflowExceptionHandler} 直接补 {@code @Order} 让它复活</b>：
 * 它按 errorCode 把响应映射成 412 / 404 / 409 / 403 / 400 并返回
 * {@code ResponseEntity}（真·非 2xx HTTP 状态）。一旦优先命中，workflow 全部接口
 * 在这些错误码上的 HTTP 状态会从现在的 200 集体变成 4xx，前端 axios 拦截器
 * 会把它当请求失败处理（走 catch 分支、可能弹「网络异常」），属于大面积行为变更。
 * 本次需求只要求「业务异常不再打 ERROR 堆栈、用户能看到真实原因」，
 * 所以新建本类、保持既有对外口径，原 advice 一行不动。</p>
 *
 * <p><b>响应口径（与线上现状逐字兼容）</b>：HTTP 200 + {@code R.fail(msg)}
 * 即 {@code {code:500, msg:"<具体业务原因>"}}。这里刻意<b>不</b>把 errorCode
 * 翻译成新的 body code 值：现网 body code 一直是 500，换成 403/404 之类
 * 等于在前端开新的分支，超出本次范围。errorCode 只进日志，便于按错误码检索。</p>
 *
 * <p><b>范围</b>：{@code basePackages} 与 {@link WorkflowDomainExceptionHandler} 一致，
 * 仅 {@code org.flowengine.workflow.web} 下的控制器生效；只覆盖单一异常类型、
 * 不带 {@code RuntimeException}/{@code Exception} 兜底，改动面严格限定在
 * 「应用层业务异常不再落全局堆栈」这一件事上。</p>
 *
 * @author ChenWeihua
 * @since 2026-10-29
 * @see WorkflowDomainExceptionHandler 同档位的 domain 层版本
 */
@Slf4j
@RestControllerAdvice(basePackages = "org.flowengine.workflow.web")
// 100：与 MybatisExceptionHandler / WorkflowDomainExceptionHandler 同档，
// 必须优于无序（=最低优先级）的公共 GlobalExceptionHandler
@Order(100)
public class WorkflowApplicationExceptionHandler {

    /**
     * 流程业务异常（application 层）：预期内的业务失败，只记一行 warn，不输出堆栈。
     *
     * <p>{@code @ResponseStatus(HttpStatus.OK)} 是显式声明「HTTP 200」这个既有口径，
     * 与 {@code GlobalExceptionHandler.handleRuntimeException}（同样无状态码注解 = 默认 200）
     * 保持一致，避免前端拦截器行为发生变化。</p>
     */
    @ExceptionHandler(WorkflowBusinessException.class)
    @ResponseStatus(HttpStatus.OK)
    public R<Void> handleWorkflowBusinessException(WorkflowBusinessException e, HttpServletRequest request) {
        // 业务异常不落堆栈：errorCode 足以定位场景，message 已含 instId/版本/步骤等关键上下文
        log.warn("[Workflow] 应用层业务异常: URI={}, errorCode={}, message={}",
                request.getRequestURI(), e.getErrorCode(), e.getMessage());
        // R.fail(String) 内部即 FAIL_CODE(500) + msg，与现网响应体形状完全一致
        return R.fail(e.getMessage());
    }
}
