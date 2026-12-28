package org.flowengine.im.domain.repository;

import java.util.Map;
import java.util.Set;

/**
 * IM WebSocket 会话注册表端口（20261209 R6-2 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImWebSocketSessionRegistry}。
 * 这里只抽应用层实际调用、且签名不含框架类型的方法；
 * {@code register} / {@code unregister} 的入参是 Spring 的 {@code WebSocketSession}，不进端口——
 * 唯一需要它们的调用方 {@code ImWebSocketHandler} 仍注入实现类（红线，先例保留）。
 * 第二十波 im9：{@code ImMessageReliabilityService} / {@code ImMqttService} 原来注入实现类只为
 * 拿 {@code get()} 后同步发送，改走本端口 {@link #sendTextViaFirstOpenSession}。
 */
public interface ImWebSocketSessionPort {

    /** 本机当前 WebSocket 连接总数。 */
    int onlineCount();

    /**
     * 20261227-chenweihua：握手前原子预占连接槽位，满额返回 false（由握手拦截器拒绝 429/503）。
     * 预占与 {@code register} 共用计数，避免 101 之后静默丢弃形成黑洞连接。
     */
    boolean tryReserveSlot(String userId);

    /** 释放握手预占但未完成登记的槽位（握手失败/连接建立前断开时调用）。 */
    void releaseReservedSlot(String userId);

    /** 本机在线用户 ID 集合（只读视图）。 */
    Set<String> onlineUserIds();

    /** 该用户当前是否有 WebSocket 连接。 */
    boolean isOnline(String userId);

    /** 心跳/活跃时续期集群 presence。 */
    void refreshPresence(String userId);

    /**
     * 向该用户的 WebSocket 连接发送一条 JSON 文本。
     *
     * @return 是否至少投递到一条连接
     */
    boolean send(String userId, String json);

    /**
     * 同步「取任一仍打开的连接并直接发送」——逐字复刻应用层
     * {@code get(userId) -> isOpen -> sendMessage(TextMessage)} 的旧三段式
     * （第二十波 im9 端口化：WebSocketSession 本身不上端口，只把动作整体下沉）。
     *
     * <p>与 {@link #send} 的区别必须保留：本方法只投递到第一条打开的连接、
     * 同步写且异常原样上抛（由调用方 catch），send 则是全连接异步扇出。</p>
     *
     * @return true=已发送；false=无打开连接（与旧代码 if 不成立分支等价）
     */
    boolean sendTextViaFirstOpenSession(String userId, String json) throws java.io.IOException;

    /** 本机 WebSocket 运行统计（键值口径与实现类一致）。 */
    Map<String, Object> getStats();
}
