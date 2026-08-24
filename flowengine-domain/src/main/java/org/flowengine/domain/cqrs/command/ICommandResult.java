package org.flowengine.domain.cqrs.command;

/**
 * CQRS 命令结果标记接口
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务106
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
