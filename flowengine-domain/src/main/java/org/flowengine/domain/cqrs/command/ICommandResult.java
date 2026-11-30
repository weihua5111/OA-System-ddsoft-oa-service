package org.flowengine.domain.cqrs.command;

/**
 * CQRS 命令结果标记接口
 *
 */
public interface ICommandResult {

    /** 是否成功 */
    boolean isSuccess();

    /** 获取消息 */
    String getMessage();

    /** 获取结果数据 */
    Object getData();

    /** 获取错误码 */
    String getErrorCode();
}
