package org.flowengine.im.domain.repository;

import java.util.List;
import java.util.Map;

/**
 * IM Redis Stream 离线消息端口（20261212 R6-6 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.service.ImStreamProducerService}。
 * 这里只抽应用层实际调用、且签名不含框架类型的方法子集：
 * {@code sendMessage} / {@code pushMessage} / {@code sendOfflineMessage} 等返回 Spring Data Redis
 * {@code RecordId} 的方法不进端口——{@code ImMessageQueueService} / {@code ImPushServiceImpl}
 * 仍注入实现类，属后续批次。
 */
public interface ImStreamProducerPort {

    /**
     * 读取用户的离线消息（过滤他人消息与已过期消息）。
     *
     * @return 消息键值表（msgId / userId / content / type / timestamp / recordId），口径与实现类一致
     */
    List<Map<String, String>> readOfflineMessages(String userId);

    /** 补发成功后从离线队列删除对应消息。 */
    void removeOfflineMessage(String userId, String msgId);
}