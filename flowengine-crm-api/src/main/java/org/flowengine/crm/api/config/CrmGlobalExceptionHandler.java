package org.flowengine.crm.api.config;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.beans.TypeMismatchException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * CRM 模块的参数绑定异常处理。
 *
 * <p>20261101-chenweihua（BP-04 回归时发现）：
 * CRM 的统计 / 列表端点都用「查询对象 + {@code @ModelAttribute} 绑定」收参数，
 * 而 CRM api 模块此前**没有自己的异常处理器**（market / admin / form 等模块都有，
 * 见各自的 {@code *GlobalExceptionHandler}），于是参数绑定失败会落到
 * common-web 的全局兜底分支：{@code R.fail(message)} —— code 是 500，
 * message 是 Spring 拼的英文原文。
 *
 * <p>实测表现：{@code GET /crm/stat/commission?dateStart=2026-11-01&dateEnd=2026-11-31}
 * （11 月没有 31 号）返回
 * {@code code=500, msg="Failed to convert property value of type 'java.lang.String'
 * to required type 'java.time.LocalDate' for property 'dateEnd'"}。
 *
 * <p>两个问题：
 * <ul>
 *   <li><b>状态码不对</b>：参数写错是客户端错误（400），不是服务端错误（500）——
 *       挂 500 会让「用户手滑输错日期」和「服务器真的坏了」在监控上混成同一类。</li>
 *   <li><b>文案没人看得懂</b>：这段英文是框架拼的，不是写给人看的业务提示。</li>
 * </ul>
 *
 * <p>所以这里只接管 {@code BindException}（参数绑定失败，含类型转换失败），
 * 其余异常仍然交给 common-web 的全局处理器 —— 本类不吞业务异常，
 * 避免把 CRM 的业务错误提示改成通用文案。
 *
 * <p><b>20261103-chenweihua 补充</b>：另接管 {@code ServiceException}，
 * 但**不是**改成通用文案 —— 文案原样回显，只把「日志级别 / 业务码」修正过来
 * （详见 {@link #handleServiceException(ServiceException)}）。
 *
 * <p>{@code @Order(HIGHEST_PRECEDENCE)} 是必需的：common-web 的全局处理器没有 @Order
 * （默认 LOWEST_PRECEDENCE），若不加这里显式排序，谁先被问到是不确定的，
 * 本类有可能整类成为死代码。
 *
 * @author 陈伟华
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "org.flowengine.crm.api")
public class CrmGlobalExceptionHandler {

    /**
     * 常见入参类型 → 本项目的格式口径。
     *
     * <p>日期类参数在本项目里固定是 {@code yyyy-MM-dd}（带时刻的是 {@code yyyy-MM-dd HH:mm:ss}），
     * 直接把口径写出来，使用者照着改就能过。
     */
    private static final Map<Class<?>, String> TYPE_HINTS = Map.of(
            LocalDate.class, "日期（yyyy-MM-dd）",
            LocalDateTime.class, "日期时间（yyyy-MM-dd HH:mm:ss）",
            Long.class, "数字",
            Integer.class, "数字");

    /**
     * 业务异常（{@code ServiceException}）。
     *
     * <p>20261103-chenweihua（BP-06 收尾时发现）：
     * 批量导入对**未接入的域**抛的「「商机」的批量导入尚未接入，请先使用新增功能录入数据」
     * 是**预期内的业务分支**，不是系统故障。但 common-web 的全局处理器把它按
     * {@code log.error(e.getMessage(), e)} 记 ERROR + 整页堆栈
     * ⇒ sys-error.log 里堆了几十条这种噪音，真正的故障反而被淹没；
     * 而且响应体 code 是 500（服务端故障语义），前端只能把它当「请求失败」处理。
     *
     * <p>所以在 CRM 域内接管：
     * <ul>
     *   <li><b>日志</b>：WARN 一行，不打堆栈 —— 堆栈对「这个模块没接入」没有任何排查价值；</li>
     *   <li><b>业务码</b>：自带 code 的原样保留（如越权守卫用的 403）；
     *       没有 code 的兜成 <b>400</b>（业务侧错误），不再是 500；</li>
     *   <li><b>HTTP 状态码</b>：仍为 200 —— 它是**业务结果**，
     *       不是请求格式错误（请求格式错误走下面的 {@code BindException} 分支，返回 HTTP 400）；</li>
     *   <li><b>文案</b>：原样回显 {@code getMessage()}，一个字不改。</li>
     * </ul>
     *
     * <p>只影响 CRM 端点（{@code basePackages = "org.flowengine.crm.api"}），
     * common-web 的全局处理器与其它模块的行为完全不动。
     */
    @ExceptionHandler(ServiceException.class)
    public R<Void> handleServiceException(ServiceException e) {
        Integer code = e.getCode();
        int businessCode = code != null ? code : HttpStatus.BAD_REQUEST.value();
        log.warn("[CRM] 业务异常（已拦截，不按 ERROR 记）: code={}, message={}", businessCode, e.getMessage());
        return R.fail(businessCode, e.getMessage());
    }

    /**
     * 参数绑定失败（含日期 / 数字等类型转换失败）。
     *
     * <p>20261101-chenweihua：把框架拼的英文原文换成「哪个参数、期望什么格式、收到了什么」，
     * 这样页面弹出的提示直接能让人知道是自己填错了。
     */
    @ExceptionHandler(BindException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public R<Void> handleBindException(BindException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(CrmGlobalExceptionHandler::describe)
                .collect(Collectors.joining("; "));
        log.warn("[CRM] 参数绑定失败: message={}", message);
        return R.fail(HttpStatus.BAD_REQUEST.value(), "参数格式不正确: " + message);
    }

    /** 单个字段错误 → 人话描述 */
    private static String describe(FieldError error) {
        Object rejected = error.getRejectedValue();
        return String.format("%s（期望 %s，实际收到 %s）",
                error.getField(),
                expectedOf(error),
                rejected == null ? "空" : String.valueOf(rejected));
    }

    /**
     * 这个字段本来该是什么格式。
     *
     * <p>20261101-chenweihua：直接用 {@code FieldError.getCode()} 会得到
     * 「typeMismatch」这种框架内部代号，对使用者没有任何指导意义。
     *
     * <p>Spring 7 的 {@code DefaultBindingErrorProcessor} 会把原始的
     * {@code PropertyAccessException} 挂到 {@code ObjectError} 上（{@code wrap}），
     * 所以这里用 {@code unwrap(TypeMismatchException.class)} 能把**目标类型**取回来，
     * 再翻译成本模块的入参口径。
     */
    private static String expectedOf(FieldError error) {
        if (error.contains(TypeMismatchException.class)) {
            TypeMismatchException mismatch = error.unwrap(TypeMismatchException.class);
            Class<?> required = mismatch == null ? null : mismatch.getRequiredType();
            if (required != null) {
                String hint = TYPE_HINTS.get(required);
                return hint != null ? hint : required.getSimpleName();
            }
        }
        // 拿不到目标类型时退回错误码 / 默认文案，总比什么都不说强。
        String code = error.getCode();
        if (code == null || code.isBlank()) {
            code = error.getDefaultMessage();
        }
        return code == null ? "合法值" : code;
    }
}
