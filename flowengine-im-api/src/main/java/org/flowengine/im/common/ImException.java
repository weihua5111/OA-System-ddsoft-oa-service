package org.flowengine.im.common;

/**
 * IM 模块统一业务异常
 */
public class ImException extends RuntimeException {
    
    private final String code;
    
    public ImException(String message) {
        super(message);
        this.code = "IM_ERROR";
    }
    
    public ImException(String code, String message) {
        super(message);
        this.code = code;
    }
    
    public ImException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }
    
    public String getCode() {
        return code;
    }
}
