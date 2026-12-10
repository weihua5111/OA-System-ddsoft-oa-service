package org.flowengine.common.idempotent;

import java.time.Duration;
import java.util.Collection;

/**
 * 全仓唯一的幂等锁原语（Redisson SETNX）。
 *
 * <p>历史上各域各写一份「SETNX + TTL + 异常时怎么办」，四份代码长得一样、
 * 行为却不同，差别全在两个策略位上：
 * <ul>
 *   <li><b>key 前缀</b>：{@code idempotent:} / {@code idempotent:command:} /
 *       {@code im:idempotency:} / 社区 token 前缀。<b>前缀是线上在途键的一部分</b>，
 *       收敛时统一它会直接作废已持有的锁，等于放开一段重复提交窗口，
 *       因此前缀留给调用方，本类不猜。</li>
 *   <li><b>Redis 不可用时的取向</b>：{@code failOpen=true} 放行（保可用、可能重复），
 *       {@code failOpen=false} 让异常上抛（保不重复、Redis 挂了接口就 500）。
 *       消息类写入选放行、审批提交类选拒绝，都是各业务已定的口径，
 *       收敛不能替它们改主意，所以做成显式参数而不是统一成一个。</li>
 * </ul>
 *
 * <p>把「实现」收敛成一份、把「策略」显式留在调用点，是本类的全部目的：
 * 换掉底层（比如 Redisson 升大版本、改 Lua）只改这里一处。
 */
public interface IdempotentSupport {

    /**
     * 尝试占位。
     *
     * @param fullKey    完整 Redis 键（含调用方自己的前缀，本方法不加前缀）
     * @param ttl        锁存活时间；null 或非正值表示不设过期（慎用）
     * @param failOpenOnRedisError Redis 异常时是否放行
     * @return true=首次占位成功，false=已存在（重复请求）
     */
    boolean tryAcquire(String fullKey, Duration ttl, boolean failOpenOnRedisError);

    /**
     * 读取已占位的值，用于「幂等 + 结果复用」场景。
     *
     * @param fullKey 完整 Redis 键
     * @return 占位时写入的值；键不存在或读失败返回 null
     */
    String peek(String fullKey);

    /**
     * 写入结果值并续期，用于业务完成后把结果缓存到同一把键上。
     *
     * @param fullKey 完整 Redis 键
     * @param value   结果值
     * @param ttl     存活时间
     */
    void putResult(String fullKey, String value, Duration ttl);

    /**
     * 释放键。删不掉不抛异常——键本身带 TTL，最坏退化成「保留到过期」，
     * 不会因为清理失败把业务异常盖掉。
     *
     * @param fullKey 完整 Redis 键
     */
    void release(String fullKey);

    /**
     * 批量释放。逐条删会退化成 N 次往返，消息侧一次清理上百个键时这个差别是可见的。
     *
     * @param fullKeys 完整 Redis 键集合，null 或空集合直接返回
     */
    void releaseAll(Collection<String> fullKeys);
}