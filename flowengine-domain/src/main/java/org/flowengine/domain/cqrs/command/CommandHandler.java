package org.flowengine.domain.cqrs.command;

/**
 * 命令处理器接口
 * CQRS模式中的命令处理基类
 *
 * @author 陈伟华
 * @note 20260410-新增：命令处理器接口
 */
public interface CommandHandler<C, R> {

    /**
     * 处理命令
     *
     * @param command 命令对象
     * @return 命令处理结果
     */
    R handle(C command);

    /**
     * 获取命令类型
     */
    Class<C> commandType();
}
