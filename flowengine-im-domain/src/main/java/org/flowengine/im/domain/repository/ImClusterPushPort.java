package org.flowengine.im.domain.repository;

import java.util.List;
import java.util.Map;

/**
 * IM 集群推送桥端口（20261209 R6-2 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImClusterPushBridge}
 * （Redis Pub/Sub 跨实例桥，必须留在 infrastructure）。
 * 这里只抽应用层实际调用的 3 个方法。
 */
public interface ImClusterPushPort {

    /** 把群成员列表同步广播给集群其它实例。 */
    void publishGroupMembersSync(String groupId, List<String> memberIds);

    /** 续期该用户在集群侧的 presence。 */
    void refreshPresence(String userId);

    /** 集群桥运行统计（键值口径与实现类一致）。 */
    Map<String, Object> getStats();
}
