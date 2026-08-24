package org.flowengine.workflow.domain.ports.out;

import java.time.Duration;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Workflow 缓存抽象端口（ACL）
 * 
 * <p>遵循 DDD 依赖倒置原则：Domain 层定义接口，Infrastructure 层（Redis）实现。
 *
 * @author 陈伟华
 * @since 2026-04-12
 */
public interface WorkflowCachePort {

    /** 原子递增 */
    long incr(String key);

    /** 原子递减 */
    long decr(String key);

    /** 设置值（带 TTL） */
    void set(String key, Object value, Duration ttl);

    /** 设置原子值 */
    void setAtomicValue(String key, long value);

    /** 获取原子值 */
    Long getAtomicValue(String key);

    /** 删除 Key */
    void delete(String key);

    /** 判断 Key 是否存在 */
    boolean hasKey(String key);

    /** 按 Pattern 删除 Keys */
    void deleteByPattern(String pattern);

    /** 按 Pattern 统计 Keys 数量 */
    long countByPattern(String pattern);

    /** 获取 Keys（慎用，适合小数据集） */
    Set<String> keys(String pattern);

    /** Cache-Aside 模式：获取或加载 */
    <T> T getOrLoad(String key, Class<T> type, Supplier<T> loader, Duration ttl);
}
