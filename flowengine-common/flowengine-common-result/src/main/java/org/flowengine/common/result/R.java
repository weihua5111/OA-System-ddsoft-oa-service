package org.flowengine.common.result;

import java.io.Serializable;

/**
 * 统一响应结果
 *
 * @param <T> 数据类型
 * @author 陈伟华
 * @since JDK 25
 */
public class R<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final int SUCCESS_CODE = 200;
    public static final int FAIL_CODE = 500;

    private int code;
    private String msg;
    private T data;

    public R() {}

    public R(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }

    public R(int code, String msg, T data) {
        this.code = code;
        this.msg = msg;
        this.data = data;
    }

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

    public static <T> R<T> fail() {
        return new R<>(FAIL_CODE, "operation failed");
    }

    public static <T> R<T> fail(String msg) {
        return new R<>(FAIL_CODE, msg);
    }

    public static <T> R<T> fail(int code, String msg) {
        return new R<>(code, msg);
    }

    public static <T> R<T> warn(String msg) {
        return new R<>(301, msg);
    }

    public static <T> R<T> unauthorized(String msg) {
        return new R<>(401, msg);
    }

    public static <T> R<T> forbidden(String msg) {
        return new R<>(403, msg);
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMsg() {
        return msg;
    }

    public void setMsg(String msg) {
        this.msg = msg;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    public R<T> code(int code) {
        this.code = code;
        return this;
    }

    public R<T> msg(String msg) {
        this.msg = msg;
        return this;
    }

    public R<T> data(T data) {
        this.data = data;
        return this;
    }

    public boolean isSuccess() {
        return code == SUCCESS_CODE;
    }
}
