package org.flowengine.workflow.domain.service;

import lombok.Getter;

/**
 * 工作流业务异常
 */
@Getter
public class WorkflowBusinessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int code;
    private final String errorCode;

    public WorkflowBusinessException(String message) {
        super(message);
        this.code = 400;
        this.errorCode = null;
    }

    public WorkflowBusinessException(int code, String message) {
        super(message);
        this.code = code;
        this.errorCode = null;
    }

    public WorkflowBusinessException(String message, Throwable cause) {
        super(message, cause);
        this.code = 400;
        this.errorCode = null;
    }

    public WorkflowBusinessException(WorkflowErrorCode errorCode) {
        super(errorCode.getMessage());
        this.code = Integer.parseInt(errorCode.getCode());
        this.errorCode = errorCode.getCode();
    }

    public WorkflowBusinessException(WorkflowErrorCode errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.code = Integer.parseInt(errorCode.getCode());
        this.errorCode = errorCode.getCode();
    }
}
