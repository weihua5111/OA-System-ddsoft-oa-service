package org.flowengine.community.domain.service;

import java.util.function.Supplier;

/**
 * 社区分布式锁端口。
 *
 * 接口在领域层定义，Redis 实现留在基础设施层。
 * 锁 key 的生成是纯字符串逻辑，放在领域层工具类中。
 */
public interface CommunityDistributedLockPort {

    <T> T executeWithLock(String lockKey, Supplier<T> supplier);
    void executeWithLock(String lockKey, Runnable runnable);
}
