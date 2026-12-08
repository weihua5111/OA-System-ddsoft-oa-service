package org.flowengine.common.core.domain;

import org.flowengine.common.core.constant.HttpStatus;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 响应信息主体
 * <p>
 * 合并 flowengine 与 ruoyi 两版本：以 ruoyi 版为基座（Lombok @Data），
 * 补充 flowengine 独有方法（okMsg/unauthorized/forbidden/fail(String,String)/fluent API）。
 *
 */
@Data
@NoArgsConstructor
public class R<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 成功
     */
    public static final int SUCCESS = 200;

    /**
     * 失败
     */
    public static final int FAIL = 500;

    private int code;

    private String msg;

    private T data;

    // ==================== 构造器 ====================

    public R(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }

    public R(int code, String msg, T data) {
        this.code = code;
        this.msg = msg;
        this.data = data;
    }

    // ==================== 成功响应 ====================

    public static <T> R<T> ok() {
        return restResult(null, SUCCESS, "操作成功");
    }

    public static <T> R<T> ok(T data) {
        return restResult(data, SUCCESS, "操作成功");
    }

    /**
     * 仅成功消息、无 data。
     * <p>
     * 返回字符串业务数据（如雪花 ID）时不要写 {@code R.ok(String.valueOf(id))}，
     * 会命中本重载把 ID 放进 msg、data 仍为 null；应写 {@code R.ok("操作成功", String.valueOf(id))}。
     */
    public static <T> R<T> ok(String msg) {
        return restResult(null, SUCCESS, msg);
    }

    public static <T> R<T> ok(String msg, T data) {
        return restResult(data, SUCCESS, msg);
    }

    /**
     * 仅返回成功消息（无数据）
     *
     * @param msg 消息内容
     * @return 成功响应
     */
    public static R<Void> okMsg(String msg) {
        return restResult(null, SUCCESS, msg);
    }

    /**
     * 返回成功消息及数据
     *
     * @param msg  消息内容
     * @param data 数据对象
     * @return 成功响应
     */
    public static <T> R<T> okMsg(String msg, T data) {
        return restResult(data, SUCCESS, msg);
    }

    // ==================== 失败响应 ====================

    public static <T> R<T> fail() {
        return restResult(null, FAIL, "操作失败");
    }

    public static <T> R<T> fail(String msg) {
        return restResult(null, FAIL, msg);
    }

    public static <T> R<T> fail(T data) {
        return restResult(data, FAIL, "操作失败");
    }

    public static <T> R<T> fail(String msg, T data) {
        return restResult(data, FAIL, msg);
    }

    public static <T> R<T> fail(int code, String msg) {
        return restResult(null, code, msg);
    }

    /**
     * 根据字符串 code 创建失败响应（code 会被解析为 int）
     *
     * @param code 字符串形式的状态码
     * @param msg  消息内容
     * @return 失败响应
     */
    public static <T> R<T> fail(String code, String msg) {
        return restResult(null, Integer.parseInt(code), msg);
    }

    // ==================== 警告/特殊状态响应 ====================

    /**
     * 返回警告消息
     *
     * @param msg 返回内容
     * @return 警告消息
     */
    public static <T> R<T> warn(String msg) {
        return restResult(null, HttpStatus.WARN, msg);
    }

    /**
     * 返回警告消息
     *
     * @param msg  返回内容
     * @param data 数据对象
     * @return 警告消息
     */
    public static <T> R<T> warn(String msg, T data) {
        return restResult(data, HttpStatus.WARN, msg);
    }

    /**
     * 返回未授权响应（401）
     *
     * @param msg 消息内容
     * @return 未授权响应
     */
    public static <T> R<T> unauthorized(String msg) {
        return restResult(null, 401, msg);
    }

    /**
     * 返回禁止访问响应（403）
     *
     * @param msg 消息内容
     * @return 禁止访问响应
     */
    public static <T> R<T> forbidden(String msg) {
        return restResult(null, 403, msg);
    }

    // ==================== 状态判断 ====================

    /**
     * 20261208-chenweihua：历史 common.result.R 有同名实例方法，Jackson 会序列化为 success 字段。
     * 两套 R 迁移后必须保持响应 JSON 一致，因此统一 R 也暴露该实例方法；
     * 新代码判断成功请优先用静态 isSuccess(R)。
     */
    public boolean isSuccess() {
        return code == SUCCESS;
    }

    public static <T> Boolean isError(R<T> ret) {
        return !isSuccess(ret);
    }

    public static <T> Boolean isSuccess(R<T> ret) {
        return R.SUCCESS == ret.getCode();
    }

    // ==================== Fluent Builder（链式设置） ====================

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

    // ==================== 内部工具 ====================

    private static <T> R<T> restResult(T data, int code, String msg) {
        R<T> r = new R<>();
        r.setCode(code);
        r.setData(data);
        r.setMsg(msg);
        return r;
    }
}
