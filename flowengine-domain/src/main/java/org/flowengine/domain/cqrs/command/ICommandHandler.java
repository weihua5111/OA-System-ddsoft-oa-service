package org.flowengine.domain.cqrs.command;

/**
 * CQRS 命令处理器标记接口
 *
 * @param <C> 命令类型
 * @param <R> 结果类型
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务106
 */
public interface ICommandHandler<C extends ICommand, R extends ICommandResult> {

    /**
     * 处理命令
     *
     * @param command 命令对象
     * @return 命令结果
     */
    R handle(C command);

    /**
     * 获取支持的命令类型
     */
    Class<C> getCommandType();
}
