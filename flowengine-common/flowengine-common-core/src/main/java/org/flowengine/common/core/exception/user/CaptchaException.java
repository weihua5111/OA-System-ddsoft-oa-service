package org.flowengine.common.core.exception.user;

/**
 * 验证码异常
 *
 * @author 陈伟华
 */
public class CaptchaException extends UserException {

    private static final long serialVersionUID = 1L;

    public CaptchaException() {
        super("user.jcaptcha.error");
    }

    public CaptchaException(String message) {
        super("user.jcaptcha.error", message);
    }
}
