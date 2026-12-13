package org.flowengine.im.domain.repository;

/**
 * WebTransport 应用层桥接（鉴权 + 上行业务）。
 * <p>
 * 契约归 domain：实现住在 application（{@code ImWebTransportAppBridgeImpl}），
 * 消费方住在 infrastructure（{@code ImWebTransportServerBootstrap} 回调）。
 * 第二十波 im9 自 {@code org.flowengine.infrastructure.im.config} 归位至此——
 * 接口住 infrastructure 而实现在 application，属反向依赖（M1）的错置源头。
 */
public interface ImWebTransportAppBridge {

    /**
     * 用 Sa-Token 校验 token，返回绑定的业务 userId（纯数字字符串）。
     *
     * @param token         访问令牌（必填）
     * @param claimedUserId 客户端声称的 userId（可选；若提供必须与 token 一致）
     * @return 校验通过的 userId；失败返回 null
     */
    String authenticate(String token, String claimedUserId);

    /**
     * 会话鉴权成功后的上线钩子（离线补发等）。
     */
    void onSessionAuthenticated(String userId);

    /**
     * 处理上行 JSON 文本（与 WS 同款 type：friend/group/msg_state/heartbeat）。
     *
     * @return 需要回写给客户端的 JSON（如 ack）；无则 null
     */
    String handleInbound(String userId, String payloadJson);
}
