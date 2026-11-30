package org.flowengine.domain.cqrs.query;

/**
 * CQRS 查询对象标记接口
 * <p>
 * 所有查询对象必须实现此接口。
 * 查询对象是不可变的（Immutable），仅包含查询条件，不包含任何业务逻辑。
 *
 */
public interface IQuery {
}
