package org.flowengine.domain.cqrs.query;

/**
 * CQRS 查询处理器标记接口
 * <p>
 * 所有查询处理器必须实现此接口，用于框架统一扫描注册。
 * 采用泛型约束 Query 和 Result 类型，确保类型安全。
 *
 * @param <Q> 查询对象类型
 * @param <R> 查询结果类型
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务105
 */
public interface IQueryHandler<Q extends IQuery, R> {

    /**
     * 处理查询请求
     *
     * @param query 查询条件
     * @return 查询结果
     */
    R handle(Q query);

    /**
     * 获取处理器支持的查询类型
     * <p>
     * 用于 Handler 注册和路由分发。
     */
    Class<Q> getQueryType();
}
