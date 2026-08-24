package org.flowengine.common.core.domain.result;

import java.io.Serial;
import java.io.Serializable;

/**
 * 统一响应结果
 *
 * @author 陈伟华
 */
public class AppResult<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private int code;
    private String msg;
    private T data;

    public static <T> AppResult<T> ok() {
        AppResult<T> result = new AppResult<>();
        result.setCode(200);
        result.setMsg("success");
        return result;
    }

    public static <T> AppResult<T> ok(T data) {
        AppResult<T> result = new AppResult<>();
        result.setCode(200);
        result.setMsg("success");
        result.setData(data);
        return result;
    }

    public static <T> AppResult<T> fail(int code, String msg) {
        AppResult<T> result = new AppResult<>();
        result.setCode(code);
        result.setMsg(msg);
        return result;
    }

    public static <T> AppResult<T> fail(String msg) {
        return fail(500, msg);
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
}
