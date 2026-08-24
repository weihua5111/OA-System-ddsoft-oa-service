package org.flowengine.wiki.common.exception;

/**
 * 知识库业务异常
 */
public class WikiBusinessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String code;

    public WikiBusinessException(String message) {
        super(message);
        this.code = "WIKI_ERROR";
    }

    public WikiBusinessException(String code, String message) {
        super(message);
        this.code = code;
    }

    public WikiBusinessException(String message, Throwable cause) {
        super(message, cause);
        this.code = "WIKI_ERROR";
    }

    public String getCode() {
        return code;
    }
}
