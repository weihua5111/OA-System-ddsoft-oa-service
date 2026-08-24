package org.flowengine.common.tenant.exception;

/**
 * 租户异常
 *
 * @author 陈伟华
 */
public class TenantException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private String code;

    public TenantException() {
        super();
    }

    public TenantException(String message) {
        super(message);
    }

    public TenantException(String code, String message) {
        super(message);
        this.code = code;
    }

    public TenantException(String message, Throwable cause) {
        super(message, cause);
    }

    public TenantException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
