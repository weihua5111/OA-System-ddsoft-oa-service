package org.flowengine.domain.cqrs.command;

/**
 * CQRS 命令对象标记接口
 * <p>
 * 所有命令对象必须实现此接口。
 * 命令对象代表用户的写操作意图，是不可变的（Immutable）。
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务106
 */
public interface ICommand {

    /**
     * 获取命令ID（用于幂等校验）
     */
    String getCommandId();
}
