package org.flowengine.common.result;

import java.io.Serial;

/**
 * 迁移期兼容响应类型：保留历史 API 与默认文案，同时把类型统一到
 * {@link org.flowengine.common.core.domain.R}。
 *
 * <p>20261208-chenweihua：本类原有 215 个使用文件，直接删除或全局替换 import 会改变
 * 成功文案（success → 操作成功）和 warn 状态码（301 → 601）。这里改为继承统一 R，
 * 并覆写静态方法保持历史行为；新代码禁止再 import 本类，由静态门禁冻结存量。</p>
 *
 * @param <T> 数据类型
 * @deprecated 迁移期兼容类，新代码请使用 {@link org.flowengine.common.core.domain.R}
 */
@Deprecated
public class R<T> extends org.flowengine.common.core.domain.R<T> {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 兼容历史常量名。 */
    public static final int SUCCESS_CODE = org.flowengine.common.core.domain.R.SUCCESS;
    /** 兼容历史常量名。 */
    public static final int FAIL_CODE = org.flowengine.common.core.domain.R.FAIL;
    /** 历史 warn 状态码与统一 R 的 HttpStatus.WARN(601) 不同，必须保留。 */
    private static final int LEGACY_WARN_CODE = 301;

    public R() {
        super();
    }

    public R(int code, String msg) {
        super(code, msg);
    }

    public R(int code, String msg, T data) {
        super(code, msg, data);
    }

    // ==================== 成功响应 ====================

    public static <T> R<T> ok() {
        return new R<>(SUCCESS_CODE, "success");
    }

    public static <T> R<T> ok(T data) {
        return new R<>(SUCCESS_CODE, "success", data);
    }

    public static <T> R<T> ok(String msg) {
        return new R<>(SUCCESS_CODE, msg);
    }

    public static <T> R<T> ok(String msg, T data) {
        return new R<>(SUCCESS_CODE, msg, data);
    }

    public static R<Void> okMsg(String msg) {
        return ok(msg);
    }

    public static <T> R<T> okMsg(String msg, T data) {
        return ok(msg, data);
    }

    // ==================== 失败响应 ====================

    public static <T> R<T> fail() {
        return new R<>(FAIL_CODE, "operation failed");
    }

    public static <T> R<T> fail(String msg) {
        return new R<>(FAIL_CODE, msg);
    }

    public static <T> R<T> fail(T data) {
        return new R<>(FAIL_CODE, "operation failed", data);
    }

    public static <T> R<T> fail(String msg, T data) {
        return new R<>(FAIL_CODE, msg, data);
    }

    public static <T> R<T> fail(int code, String msg) {
        return new R<>(code, msg);
    }

    public static <T> R<T> fail(String code, String msg) {
        return new R<>(Integer.parseInt(code), msg);
    }

    // ==================== 警告/特殊状态响应 ====================

    public static <T> R<T> warn(String msg) {
        return new R<>(LEGACY_WARN_CODE, msg);
    }

    public static <T> R<T> warn(String msg, T data) {
        return new R<>(LEGACY_WARN_CODE, msg, data);
    }

    public static <T> R<T> unauthorized(String msg) {
        return new R<>(401, msg);
    }

    public static <T> R<T> forbidden(String msg) {
        return new R<>(403, msg);
    }

    // ==================== 状态判断与流式 API ====================

    /** 历史实例方法；统一 R 提供的是静态方法 isSuccess(R)，签名不同不冲突。 */
    public boolean isSuccess() {
        return getCode() == SUCCESS_CODE;
    }

    @Override
    public R<T> code(int code) {
        super.code(code);
        return this;
    }

    @Override
    public R<T> msg(String msg) {
        super.msg(msg);
        return this;
    }

    @Override
    public R<T> data(T data) {
        super.data(data);
        return this;
    }
}
