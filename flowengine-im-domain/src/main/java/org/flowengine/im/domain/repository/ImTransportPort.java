package org.flowengine.im.domain.repository;

import java.util.List;
import java.util.Map;

/**
 * IM 长轮询传输端口（20261209 R6-2 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImTransportService}。
 * 这里只抽应用层实际调用的 4 个方法。
 */
public interface ImTransportPort {

    /** 把消息投递到该用户的长轮询待取队列。 */
    void pushToLongPolling(String userId, Map<String, Object> message);

    /** 把消息投递到该用户的待取队列（入参为任意可转 Map 的对象）。 */
    void pushMessage(String userId, Object message);

    /** 立即取走该用户队列中的全部消息（不等待）。 */
    List<Map<String, Object>> poll(String userId, String lastMessageId);

    /** 长轮询：队列为空时挂起等待，直到有消息或超时。 */
    List<Map<String, Object>> longPoll(String userId, String lastMessageId);
}
