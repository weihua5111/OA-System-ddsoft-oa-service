package org.flowengine.domain.cqrs.query;

/**
 * CQRS 查询对象标记接口
 * <p>
 * 所有查询对象必须实现此接口。
 * 查询对象是不可变的（Immutable），仅包含查询条件，不包含任何业务逻辑。
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务105
 */
public interface IQuery {
}
