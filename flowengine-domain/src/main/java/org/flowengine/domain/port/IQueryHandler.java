package org.flowengine.domain.port;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * 查询处理器端口接口（输入端口 - 主端口）
 *
 * 六边形架构设计：
 * - 位于领域层（flowengine-domain），不依赖任何外部框架
 * - 定义查询处理的标准化接口
 * - 采用 CQRS 模式的 Query 端
 *
 * 设计原则：
 * - 查询是只读的，不产生副作用
 * - 查询处理器负责从仓储获取数据
 * - 支持同步和异步两种处理模式
 * - 查询结果可以是单个对象、列表或分页
 *
 * 使用示例：
 * ```java
 * public class GetUserByIdQueryHandler implements IQueryHandler<GetUserByIdQuery, Optional<User>> {
 *     @Override
 *     public Optional<User> execute(GetUserByIdQuery query) {
 *         return userRepository.findById(query.getUserId());
 *     }
 * }
 * ```
 *
 * @param <Q> 查询类型
 * @param <R> 结果类型
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
public interface IQueryHandler<Q, R> {

    /**
     * 异步查询
     *
     * @param query 查询对象
     * @return 查询结果（异步）
     */
    default CompletableFuture<R> handle(Q query) {
        return CompletableFuture.completedFuture(execute(query));
    }

    /**
     * 同步执行查询
     *
     * @param query 查询对象
     * @return 查询结果
     */
    R execute(Q query);

    /**
     * 获取查询类型
     * 用于日志追踪和监控
     *
     * @return 查询类型名称
     */
    default String getQueryType() {
        return this.getClass().getSimpleName().replace("QueryHandler", "");
    }
}