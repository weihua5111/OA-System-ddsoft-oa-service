package org.flowengine.common.core.exception.user;

/**
 * 用户认证相关异常
 *
 * @author 陈伟华
 */
public class UserException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private String module = "user";

    private String code;

    private Object[] args;

    private String defaultMessage;

    public UserException(String code) {
        this.code = code;
    }

    public UserException(String code, Object[] args) {
        this.code = code;
        this.args = args;
    }

    public UserException(String code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }

    public UserException(String code, Object[] args, String defaultMessage) {
        this.code = code;
        this.args = args;
        this.defaultMessage = defaultMessage;
    }

    public UserException(String code, int... intArgs) {
        this.code = code;
        this.args = new Object[intArgs.length];
        for (int i = 0; i < intArgs.length; i++) {
            this.args[i] = intArgs[i];
        }
    }

    public UserException(String code, int arg1) {
        this.code = code;
        this.args = new Object[]{arg1};
    }

    public UserException(String code, int arg1, int arg2) {
        this.code = code;
        this.args = new Object[]{arg1, arg2};
    }

    @Override
    public String getMessage() {
        String message = null;
        if (defaultMessage != null) {
            message = defaultMessage;
        }
        return message != null ? message : super.getMessage();
    }

    public String getCode() {
        return code;
    }

    public Object[] getArgs() {
        return args;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }
}
