package org.flowengine.common.core.exception.user;

import org.flowengine.common.core.exception.base.BaseException;

import java.io.Serial;

/**
 * 用户信息异常类
 *
 * @author 陈伟华
 */
public class UserException extends BaseException {

    @Serial
    private static final long serialVersionUID = 1L;

    public UserException(String code, Object... args) {
        super("user", code, args, null);
    }

    /**
     * 构造用户异常，指定错误码和默认消息（ defaultMessage 作为 i18n 查不到时的回退文案）
     *
     * @param code           错误码
     * @param defaultMessage 默认消息（直接展示给用户的文案）
     */
    public UserException(String code, String defaultMessage) {
        super("user", code, null, defaultMessage);
    }

    /**
     * 构造用户异常，指定错误码和单个 int 参数
     *
     * @param code 错误码
     * @param arg1 参数值（如剩余重试次数）
     */
    public UserException(String code, int arg1) {
        super("user", code, new Object[]{arg1}, null);
    }

    /**
     * 构造用户异常，指定错误码和两个 int 参数
     *
     * @param code 错误码
     * @param arg1 第一个参数（如最大重试次数）
     * @param arg2 第二个参数（如锁定时长）
     */
    public UserException(String code, int arg1, int arg2) {
        super("user", code, new Object[]{arg1, arg2}, null);
    }
}
