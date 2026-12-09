package org.flowengine.common.satoken.handler;

import cn.dev33.satoken.exception.NotRoleException;
import cn.hutool.http.HttpStatus;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * SaToken 角色异常处理器。
 *
 * <p>只保留 {@link NotRoleException}——它是公共 GlobalExceptionHandler 没有覆盖的类型。
 *
 * <p>此前本类还处理 NotLoginException / NotPermissionException，与公共 handler 重复且口径不同：
 * 本类无 {@code @ResponseStatus}（HTTP 200）+ {@code log.error}，
 * 公共 handler 是 {@code @ResponseStatus(401/403)} + {@code log.warn/info}。
 * 两者都无 {@code @Order}，同处最低优先级，谁命中由 bean 注册顺序决定 ——
 * 认证失败的 HTTP 状态码与日志级别因此不确定，而前端依赖 401 触发续期。
 * 删掉重复分支后，这两类异常确定性地由公共 handler 处理（401/403 + 正确日志级别）。
 */
@Slf4j
@RestControllerAdvice
// 100：与 MybatisExceptionHandler 同档，优于全局兜底（300）。
// 本类只覆盖 NotRoleException，与任何域 advice 都无类型重叠。
@Order(100)
public class SaTokenExceptionHandler {

    /**
     * 角色权限异常
     */
    @ExceptionHandler(NotRoleException.class)
    public R<Void> handleNotRoleException(NotRoleException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        log.warn("请求地址'{}',角色权限校验失败'{}'", requestURI, e.getMessage());
        return R.fail(HttpStatus.HTTP_FORBIDDEN, "没有访问权限，请联系管理员授权");
    }

}