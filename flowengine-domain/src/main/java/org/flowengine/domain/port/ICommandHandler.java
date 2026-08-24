package org.flowengine.domain.port;

import java.util.concurrent.CompletableFuture;

/**
 * 命令处理器端口接口（输入端口 - 主端口）
 *
 * 六边形架构设计：
 * - 位于领域层（flowengine-domain），不依赖任何外部框架
 * - 定义命令处理的标准化接口
 * - 采用 CQRS 模式的 Command 端
 *
 * 设计原则：
 * - 命令是不可变的，代表一个意图而非状态
 * - 命令处理器负责执行具体的业务操作
 * - 支持同步和异步两种处理模式
 * - 命令处理结果通过 CompletableFuture 返回，便于异步调用
 *
 * 使用示例：
 * ```java
 * public class CreateUserCommandHandler implements ICommandHandler<CreateUserCommand, User> {
 *     @Override
 *     public CompletableFuture<User> handle(CreateUserCommand command) {
 *         // 执行业务逻辑
 *         return CompletableFuture.completedFuture(user);
 *     }
 * }
 * ```
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
public interface ICommandHandler<C, R> {

    /**
     * 处理命令
     *
     * @param command 命令对象（不可变）
     * @return 处理结果（异步）
     */
    default CompletableFuture<R> handle(C command) {
        return CompletableFuture.completedFuture(execute(command));
    }

    /**
     * 同步执行命令
     *
     * @param command 命令对象
     * @return 处理结果
     */
    R execute(C command);

    /**
     * 获取命令类型
     * 用于日志追踪和监控
     *
     * @return 命令类型名称
     */
    default String getCommandType() {
        return this.getClass().getSimpleName().replace("CommandHandler", "");
    }
}