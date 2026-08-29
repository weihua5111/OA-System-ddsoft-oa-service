package org.flowengine.common.tenant.exception;

import org.flowengine.common.core.exception.base.BaseException;

import java.io.Serial;

/**
 * 租户异常类
 *
 * @author 陈伟华
 */
public class TenantException extends BaseException {

    @Serial
    private static final long serialVersionUID = 1L;

    public TenantException(String code, Object... args) {
        super("tenant", code, args, null);
    }

    /**
     * 构造租户异常，直接指定默认消息（ code 为 null 时跳过 i18n 直接返回 defaultMessage ）
     *
     * @param defaultMessage 默认消息（直接展示给用户的文案）
     */
    public TenantException(String defaultMessage) {
        super("tenant", null, null, defaultMessage);
    }

    /**
     * 构造租户异常，指定错误码和默认消息（先走 i18n 查 code，查不到回退 defaultMessage ）
     *
     * @param code           错误码
     * @param defaultMessage 默认消息
     */
    public TenantException(String code, String defaultMessage) {
        super("tenant", code, null, defaultMessage);
    }
}
