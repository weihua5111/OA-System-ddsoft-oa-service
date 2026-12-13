package org.flowengine.im.domain.repository;

/**
 * WebTransport 会话登记端口（第二十波 im9 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImWebTransportSessionRegistry}。
 * {@code register(String, Outbound)} 的 Outbound 是 infra 侧嵌套回调接口（承载 QUIC 流对象），
 * 按 §2.6 框架类型不进端口；应用层实际只用到 {@code send} 与
 * {@code unregister(userId, null)}（清空该用户全部会话），后者收敛为 {@link #dropAllSessions(String)}。</p>
 */
public interface ImWebTransportSessionPort {

    /** 向该用户全部在线 WebTransport 会话投递 JSON 文本。 */
    boolean send(String userId, String json);

    /** 注销该用户全部会话（等价 unregister(userId, null) 的原语义）。 */
    void dropAllSessions(String userId);
}
