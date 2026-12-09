package org.flowengine.im.domain.repository;

import java.util.Set;

/**
 * IM 群成员缓存端口（20261209 R6-5 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImGroupMemberCacheService}
 * （Redis 缓存实现，必须留在 infrastructure）。
 * 这里只抽应用层实际调用的 3 个方法。
 */
public interface ImGroupMemberCachePort {

    /** 取群成员 userId 集合；缓存未命中返回 {@code null}。 */
    Set<String> getGroupMembers(String groupId);

    /** 写入群成员缓存。 */
    void cacheGroupMembers(String groupId, Set<String> memberIds);

    /** 失效该群成员缓存。 */
    void invalidateGroupMembers(String groupId);
}
