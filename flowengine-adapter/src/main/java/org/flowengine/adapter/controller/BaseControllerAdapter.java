package org.flowengine.adapter.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 基础 Controller 适配器抽象类
 *
 * 六边形架构设计：
 * - Controller 作为主端口（输入适配器），负责接收 HTTP 请求
 * - 只做参数接收、参数校验、调用应用服务、返回结果
 * - 不含任何业务逻辑
 *
 * 设计原则：
 * - 所有 Controller 继承此类，获取通用功能
 * - 提供统一的响应格式和异常处理
 * - 提供当前用户信息获取方法
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Slf4j
@Validated
@RequiredArgsConstructor
@Tag(name = "基础控制器", description = "提供通用 Controller 功能")
public abstract class BaseControllerAdapter {

    /**
     * 获取当前登录用户ID
     *
     * @return 用户ID
     */
    protected Long getCurrentUserId() {
        return LoginHelper.getUserId();
    }

    /**
     * 获取当前登录用户名
     *
     * @return 用户名
     */
    protected String getCurrentUserName() {
        return LoginHelper.getUsername();
    }

    /**
     * 获取当前租户ID
     *
     * @return 租户ID
     */
    protected String getCurrentTenantId() {
        return String.valueOf(LoginHelper.getTenantId());
    }

    /**
     * 检查是否已登录
     *
     * @return true=已登录
     */
    protected boolean isLogin() {
        return LoginHelper.isLogin();
    }

    /**
     * 返回成功响应
     *
     * @param data 数据
     * @param <T> 数据类型
     * @return 统一响应
     */
    protected <T> R<T> ok(T data) {
        return R.ok(data);
    }

    /**
     * 返回成功响应（无数据）
     *
     * @return 统一响应
     */
    protected R<Void> ok() {
        return R.ok();
    }

    /**
     * 返回失败响应
     *
     * @param msg 错误消息
     * @return 统一响应
     */
    protected <T> R<T> fail(String msg) {
        return R.fail(msg);
    }

    /**
     * 返回失败响应
     *
     * @param code 错误码
     * @param msg 错误消息
     * @return 统一响应
     */
    protected <T> R<T> fail(int code, String msg) {
        return R.fail(code, msg);
    }
}