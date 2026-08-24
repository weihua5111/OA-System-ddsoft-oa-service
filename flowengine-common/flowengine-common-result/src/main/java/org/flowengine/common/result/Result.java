package org.flowengine.common.result;

/**
 * 统一响应结果（Result 类型别名，对齐 RuoYi-Vue-Plus 规范）
 *
 * @param <T> 数据类型
 * @author 陈伟华
 * @see R
 */
public class Result<T> {

    private final R<T> delegate;

    public Result() {
        this.delegate = new R<>();
    }

    public Result(int code, String msg) {
        this.delegate = new R<>(code, msg);
    }

    public Result(int code, String msg, T data) {
        this.delegate = new R<>(code, msg, data);
    }

    private Result(R<T> delegate) {
        this.delegate = delegate;
    }

    public static <T> Result<T> success() {
        return new Result<>(R.ok());
    }

    public static <T> Result<T> success(T data) {
        return new Result<>(R.ok(data));
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(R.ok(data));
    }

    public static Result<Void> success(String msg) {
        return new Result<>(R.ok(msg));
    }

    public static <T> Result<T> ok(String msg, T data) {
        return new Result<>(R.ok(msg, data));
    }

    public static <T> Result<T> fail() {
        return new Result<>(R.fail());
    }

    public static <T> Result<T> fail(String msg) {
        return new Result<>(R.fail(msg));
    }

    public static <T> Result<T> fail(int code, String msg) {
        return new Result<>(R.fail(code, msg));
    }

    public static <T> Result<T> unauthorized(String msg) {
        return new Result<>(R.unauthorized(msg));
    }

    public static Result<Void> forbidden(String msg) {
        Result<Void> result = new Result<>();
        result.setCode(403);
        result.setMsg(msg);
        return result;
    }

    public int getCode() {
        return delegate.getCode();
    }

    public void setCode(int code) {
        delegate.setCode(code);
    }

    public String getMsg() {
        return delegate.getMsg();
    }

    public void setMsg(String msg) {
        delegate.setMsg(msg);
    }

    public T getData() {
        return delegate.getData();
    }

    public void setData(T data) {
        delegate.setData(data);
    }

    public boolean isSuccess() {
        return delegate.getCode() == R.SUCCESS_CODE;
    }

    public R<T> toR() {
        return delegate;
    }
}
