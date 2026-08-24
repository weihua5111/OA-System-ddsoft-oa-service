package org.flowengine.domain.cqrs.command;

/**
 * CQRS command result.
 */
public record CommandResult(
        boolean success,
        String message,
        Object data,
        String errorCode
) implements ICommandResult {

    public static CommandResult ok() { return new CommandResult(true, "success", null, null); }
    public static CommandResult ok(Object data) { return new CommandResult(true, "success", data, null); }
    public static CommandResult ok(String message) { return new CommandResult(true, message, null, null); }
    public static CommandResult ok(String message, Object data) { return new CommandResult(true, message, data, null); }
    public static CommandResult fail(String message) { return new CommandResult(false, message, null, null); }
    public static CommandResult fail(String errorCode, String message) { return new CommandResult(false, message, null, errorCode); }
    public static CommandResult fail(String errorCode, String message, Object data) { return new CommandResult(false, message, data, errorCode); }

    @Override public boolean isSuccess() { return success; }
    @Override public String getMessage() { return message; }
    @Override public Object getData() { return data; }
    @Override public String getErrorCode() { return errorCode; }
}

