package org.flowengine.adapter.cache;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 缓存服务端口接口（输出端口 - 次端口）
 *
 * 六边形架构设计：
 * - 位于 flowengine-adapter 层（适配器层）
 * - 定义缓存操作的标准化接口
 * - 由 Redis 适配器实现
 *
 * 设计原则：
 * - 提供同步和异步两种缓存操作
 * - 支持过期时间和条件设置
 * - 支持批量操作
 * - 提供缓存穿透、击穿、雪崩防护
 *
 * 缓存 Key 命名规范：
 * 格式：{模块}:{业务域}:{主键}
 * 示例：workflow:instance:cache:12345
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
public interface ICacheService {

    // ==================== 基础操作 ====================

    /**
     * 设置缓存
     *
     * @param key 缓存键
     * @param value 缓存值
     */
    void set(String key, Object value);

    /**
     * 设置缓存（带过期时间）
     *
     * @param key 缓存键
     * @param value 缓存值
     * @param ttl 过期时间
     */
    void set(String key, Object value, Duration ttl);

    /**
     * 设置缓存（仅当键不存在时）
     *
     * @param key 缓存键
     * @param value 缓存值
     * @param ttl 过期时间
     * @return true=设置成功
     */
    boolean setIfAbsent(String key, Object value, Duration ttl);

    /**
     * 获取缓存
     *
     * @param key 缓存键
     * @return 缓存值
     */
    Object get(String key);

    /**
     * 获取缓存（泛型）
     *
     * @param key 缓存键
     * @param type 类型
     * @param <T> 类型参数
     * @return 缓存值
     */
    <T> T get(String key, Class<T> type);

    /**
     * 删除缓存
     *
     * @param key 缓存键
     */
    void delete(String key);

    /**
     * 删除多个缓存
     *
     * @param keys 缓存键列表
     */
    void delete(Collection<String> keys);

    /**
     * 检查键是否存在
     *
     * @param key 缓存键
     * @return true=存在
     */
    boolean exists(String key);

    // ==================== 过期操作 ====================

    /**
     * 设置过期时间
     *
     * @param key 缓存键
     * @param ttl 过期时间
     * @return true=设置成功
     */
    boolean expire(String key, Duration ttl);

    /**
     * 获取过期时间
     *
     * @param key 缓存键
     * @return 过期时间（秒），-1=永不过期，-2=键不存在
     */
    long getExpire(String key);

    // ==================== 计数器操作 ====================

    /**
     * 增加数值
     *
     * @param key 缓存键
     * @param delta 增加量
     * @return 增加后的值
     */
    long increment(String key, long delta);

    /**
     * 减少数值
     *
     * @param key 缓存键
     * @param delta 减少量
     * @return 减少后的值
     */
    long decrement(String key, long delta);

    // ==================== Hash 操作 ====================

    /**
     * 设置 Hash 字段
     *
     * @param key 缓存键
     * @param field 字段名
     * @param value 字段值
     */
    void hSet(String key, String field, Object value);

    /**
     * 获取 Hash 字段
     *
     * @param key 缓存键
     * @param field 字段名
     * @return 字段值
     */
    Object hGet(String key, String field);

    /**
     * 获取所有 Hash 字段
     *
     * @param key 缓存键
     * @return 所有字段值
     */
    Map<Object, Object> hGetAll(String key);

    /**
     * 删除 Hash 字段
     *
     * @param key 缓存键
     * @param fields 字段名列表
     */
    void hDel(String key, String... fields);

    // ==================== 异步操作 ====================

    /**
     * 异步设置缓存
     *
     * @param key 缓存键
     * @param value 缓存值
     * @return 异步结果
     */
    CompletableFuture<Void> setAsync(String key, Object value);

    /**
     * 异步获取缓存
     *
     * @param key 缓存键
     * @return 异步结果
     */
    CompletableFuture<Object> getAsync(String key);

    /**
     * 异步删除缓存
     *
     * @param key 缓存键
     * @return 异步结果
     */
    CompletableFuture<Void> deleteAsync(String key);

    // ==================== 批量操作 ====================

    /**
     * 批量获取缓存
     *
     * @param keys 缓存键列表
     * @return 缓存值列表
     */
    List<Object> multiGet(Collection<String> keys);

    /**
     * 批量设置缓存
     *
     * @param map 缓存键值对
     */
    void multiSet(Map<String, Object> map);
}