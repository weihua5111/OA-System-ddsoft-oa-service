package org.flowengine.workflow.web.advice;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 20261029-chenweihua：domain 层 {@link WorkflowBusinessException} 的专属异常处理器。
 *
 * <p><b>背景（线上报错）</b>：日志里出现
 * <pre>
 * ERROR o.f.c.w.h.GlobalExceptionHandler - 请求地址'/workflow/task/list',发生未知异常.
 * org.flowengine.workflow.domain.service.WorkflowBusinessException: 任务不存在: list
 * </pre>
 * 一次业务预期内的「查不到」被当成服务端故障，打了整页堆栈，监控看板也跟着误报。
 *
 * <p><b>为什么已有的 {@code WorkflowGlobalExceptionHandler} 没接住</b>：该类里本来就有
 * 同类型的 handler，但它与公共模块的 {@code GlobalExceptionHandler} <b>都没有 {@code @Order}</b>。
 * {@code ExceptionHandlerExceptionResolver} 是「按 advice 顺序命中即停」，
 * <b>不看异常类型的特异性</b>；无 {@code @Order} 的 bean 一律按最低优先级处理，
 * 同优先级时退化成 bean 注册顺序 —— {@code org.flowengine.common.web.handler} 字典序在前，
 * 于是它的 {@code handleRuntimeException} 抢先命中，模块 advice 那段代码今天完全不可达
 * （该结论见 {@code docs/20261017-流程步骤配置改造复审报告.md} P0-2，
 * 以及 {@code MybatisExceptionHandler} 用 {@code @Order(100)} 解决同类问题的先例）。
 *
 * <p><b>为什么不给那个模块 advice 直接加 {@code @Order}</b>：它还带着
 * {@code RuntimeException} / {@code Exception} 兜底，且这两个 handler 返回
 * {@code @ResponseStatus(INTERNAL_SERVER_ERROR)} +「系统繁忙，请稍后重试」。
 * 一旦它整体优先命中，workflow 所有控制器的运行时异常响应会从「HTTP 200 + R.fail」
 * 变成「HTTP 500 + 统一文案」，属于大面积无关行为变更。因此本类<b>只覆盖单一异常类型</b>、
 * 不带任何兜底，改动面严格限定在「业务异常不再落全局堆栈」这一件事上。
 *
 * <p><b>范围</b>：{@code basePackages} 与模块 advice 保持一致（仅 {@code org.flowengine.workflow.web}
 * 下的控制器），不扩大成全局生效。响应口径沿用 {@code GlobalExceptionHandler} 处理
 * {@code BaseException} 的方式：HTTP 200 + 一行 {@code log.warn} + {@code R.fail(code, msg)}，
 * 前端按 code 提示，用户能看到「任务不存在」这类真实原因。
 *
 * @author ChenWeihua
 * @since 2026-10-29
 */
@Slf4j
@RestControllerAdvice(basePackages = "org.flowengine.workflow.web")
// 100：与 MybatisExceptionHandler 同档，必须优于无序（=最低优先级）的 GlobalExceptionHandler
@Order(100)
public class WorkflowDomainExceptionHandler {

    /**
     * 流程业务异常（domain 层）：预期内的业务失败，只记一行 warn，不输出堆栈。
     */
    @ExceptionHandler(WorkflowBusinessException.class)
    @ResponseStatus(HttpStatus.OK)
    public R<Void> handleWorkflowBusinessException(WorkflowBusinessException e, HttpServletRequest request) {
        log.warn("[Workflow] 业务异常: URI={}, code={}, message={}",
                request.getRequestURI(), e.getCode(), e.getMessage());
        return R.fail(e.getCode(), e.getMessage());
    }
}
