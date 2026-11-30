package org.flowengine.domain.cqrs.command;

/**
 * CQRS 命令对象标记接口
 * <p>
 * 所有命令对象必须实现此接口。
 * 命令对象代表用户的写操作意图，是不可变的（Immutable）。
 *
 */
public interface ICommand {

    /**
     * 获取命令ID（用于幂等校验）
     */
    String getCommandId();
}
