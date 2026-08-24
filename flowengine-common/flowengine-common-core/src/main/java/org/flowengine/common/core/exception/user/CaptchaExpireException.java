package org.flowengine.common.core.exception.user;

/**
 * 验证码过期异常
 *
 * @author 陈伟华
 */
public class CaptchaExpireException extends UserException {

    private static final long serialVersionUID = 1L;

    public CaptchaExpireException() {
        super("user.jcaptcha.expire");
    }

    public CaptchaExpireException(String message) {
        super("user.jcaptcha.expire", message);
    }
}
