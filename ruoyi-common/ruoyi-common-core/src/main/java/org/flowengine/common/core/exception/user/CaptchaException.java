package org.flowengine.common.core.exception.user;

import java.io.Serial;

/**
 * 验证码错误异常类
 *
 * @author 陈伟华
 */
public class CaptchaException extends UserException {

    @Serial
    private static final long serialVersionUID = 1L;

    public CaptchaException() {
        super("user.jcaptcha.error");
    }
}
