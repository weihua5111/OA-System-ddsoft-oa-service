package org.flowengine.community.config;

import org.flowengine.common.core.domain.R;
import org.flowengine.community.common.exception.CommunityBusinessException;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 社区模块专属异常处理器。
 *
 * <p>只处理 {@link CommunityBusinessException}，通用兜底统一由
 * {@code org.flowengine.common.web.handler.GlobalExceptionHandler} 承担（ADR-0007 §3）。
 *
 * <p>此前本类是无 {@code basePackages}、无 {@code @Order} 的全局 advice，且自带
 * {@code RuntimeException}/{@code Exception} 等六个通用兜底，与公共 GlobalExceptionHandler
 * 同处最低优先级、由 bean 注册顺序决定谁命中，等于让社区的错误口径作用到无关域；
 * 其兜底还把 {@code e.getMessage()} 拼进响应（"系统繁忙: " + 内部异常细节），
 * 违反 ADR-0007「技术细节不暴露给用户」。限定作用域并删掉通用兜底后，
 * 社区控制器的未知异常回落到公共 handler 的脱敏口径。
 */
@RestControllerAdvice(basePackages = "org.flowengine.community")
// 100：与 MybatisExceptionHandler / workflow 三个 advice 同档，
// 必须优于无序（=最低优先级）的公共 GlobalExceptionHandler，否则专属分支不可达。
@Order(100)
public class CommunityGlobalExceptionHandler {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CommunityGlobalExceptionHandler.class);

    /**
     * 社区业务异常：预期内失败，只记一行 warn，不输出堆栈（ADR-0007 §5）。
     */
    @ExceptionHandler(CommunityBusinessException.class)
    @ResponseStatus(HttpStatus.OK)
    public R<Void> handleCommunityBusinessException(CommunityBusinessException e) {
        log.warn("[Community] 业务异常: code={}, message={}", e.getCode(), e.getMessage());
        return R.fail(500, e.getMessage());
    }
}