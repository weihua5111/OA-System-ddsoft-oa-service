package org.flowengine.common.mybatis.handler;

import cn.dev33.satoken.exception.NotLoginException;
import cn.hutool.http.HttpStatus;
import com.baomidou.dynamic.datasource.exception.CannotFindDataSourceException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.apache.ibatis.exceptions.PersistenceException;
import org.mybatis.spring.MyBatisSystemException;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Mybatis异常处理器
 *
 * @author 陈伟华
 */
@Slf4j
@Order(100)
@RestControllerAdvice
public class MybatisExceptionHandler {

    /**
     * 主键或UNIQUE索引，数据重复异常
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public R<Void> handleDuplicateKeyException(DuplicateKeyException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        log.error("请求地址'{}',数据库中已存在记录'{}'", requestURI, e.getMessage());
        return R.fail(HttpStatus.HTTP_CONFLICT, "数据库中已存在该记录，请联系管理员确认");
    }

    /**
     * Mybatis系统异常 通用处理
     */
    @ExceptionHandler(MyBatisSystemException.class)
    public R<Void> handleCannotFindDataSourceException(MyBatisSystemException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        Throwable root = getRootCause(e);
        if (root instanceof NotLoginException) {
            log.error("请求地址'{}',认证失败'{}',无法访问系统资源", requestURI, root.getMessage());
            return R.fail(HttpStatus.HTTP_UNAUTHORIZED, "认证失败，无法访问系统资源");
        }
        if (root instanceof CannotFindDataSourceException) {
            log.error("请求地址'{}', 未找到数据源", requestURI);
            return R.fail(HttpStatus.HTTP_INTERNAL_ERROR, "未找到数据源，请联系管理员确认");
        }
        log.error("请求地址'{}', Mybatis系统异常", requestURI, e);
        // 20261018-chenweihua-安全整改（M-14）：原先直接回显 e.getMessage()。
        // MyBatisSystemException 的 message 由底层 SQL 层拼装，含 SQL 文本、
        // 表名列名与约束名；把它交给前端等于开放一个可被反复试探的 schema 探针。
        // 完整堆栈仍在日志里，对外只回固定文案。
        return R.fail(HttpStatus.HTTP_INTERNAL_ERROR, "数据访问异常，请稍后重试");
    }

    /**
     * 通用数据访问异常（SQL 语法错、连接池耗尽、statement_timeout、连接中断等）。
     * <p>
     * 2026-10-17：workflow 步骤配置读路径改为不再吞 SQL 异常后，BadSqlGrammarException /
     * DataAccessResourceFailureException 这类会一路冒泡到 web 层。此前本类只处理
     * DuplicateKeyException 与 MyBatisSystemException，二者都盖不住通用 DataAccessException，
     * 于是它落到 {@code GlobalExceptionHandler} 的兜底分支。
     * <p>
     * 20261019-订正：上面这段注释写的是「落到 {@code GlobalExceptionHandler#handleRuntimeException}，
     * 那里是 {@code R.fail(e.getMessage())}」——<b>该描述已过时</b>。
     * {@code GlobalExceptionHandler#handleRuntimeException} 现在返回的是
     * {@code R.fail(SYSTEM_ERROR_MESSAGE)}（固定文案「系统处理异常，请联系管理员」），
     * 那里早已不外泄。本方法的兜底仍然要留着（{@code @Order(100)} 保证优先于无序的兜底分支，
     * 且它对 DuplicateKey / MyBatisSystemException 之外的数据访问异常给出更准确的文案）。
     * <p>
     * 这里补一个兜底：日志里保留完整堆栈便于排查，返回给前端的是固定文案。
     * 同时给本类加 {@code @Order(100)}，让 DAO 层异常的处理不再依赖多个无序
     * {@code @RestControllerAdvice} 的 bean 注册顺序（原先谁赢是不确定的）。
     */
    @ExceptionHandler({DataAccessException.class, PersistenceException.class})
    public R<Void> handleDataAccessException(Exception e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        log.error("请求地址'{}',数据访问异常", requestURI, e);
        return R.fail(HttpStatus.HTTP_INTERNAL_ERROR, "数据访问异常，请稍后重试");
    }

    /**
     * 获取异常的根因（递归查找）
     *
     * @param e 当前异常
     * @return 根因异常（最底层的 cause）
     * <p>
     * 逻辑说明：
     * 1. 如果 e 没有 cause，说明 e 本身就是根因，直接返回
     * 2. 如果 e 的 cause 和自身相同（防止循环引用），也返回 e
     * 3. 否则递归调用，继续向下寻找最底层的 cause
     */
    public static Throwable getRootCause(Throwable e) {
        Throwable cause = e.getCause();
        if (cause == null || cause == e) {
            return e;
        }
        return getRootCause(cause);
    }

    /**
     * 在异常链中查找指定类型的异常
     *
     * @param e     当前异常
     * @param clazz 目标异常类
     * @return 找到的指定类型异常，如果没有找到返回 null
     */
    public static Throwable findCause(Throwable e, Class<? extends Throwable> clazz) {
        Throwable t = e;
        while (t != null && t != t.getCause()) {
            if (clazz.isInstance(t)) {
                return t;
            }
            t = t.getCause();
        }
        return null;
    }

}
