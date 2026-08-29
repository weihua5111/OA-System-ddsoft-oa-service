package org.flowengine.oaproject.task.config.ws;

import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.ws.CollabTaskWsConstants;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

/**
 * 实时协同 WebSocket 握手鉴权拦截器（C6）
 *
 * <p>在 TCP 握手阶段校验 Sa-Token 登录态：
 * - 未登录直接拒绝建立连接，杜绝未授权访问 /oa/task/ws；
 * - 通过后把当前登录用户 ID 写入会话属性，handler 以该身份参与协作，
 *   不再信任客户端消息里自行声明的 userId/name，避免伪造身份混入。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Component
public class CollabTaskWsAuthInterceptor implements HandshakeInterceptor {

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        // 与项目内 PlusWebSocketInterceptor 一致：通过 LoginHelper 解析当前 Sa-Token 登录态
        LoginUser loginUser = LoginHelper.getLoginUser();
        if (loginUser == null || loginUser.getUserId() == null) {
            return false; // 未登录/登录失效：拒绝握手
        }
        attributes.put(CollabTaskWsConstants.ATTR_UID, String.valueOf(loginUser.getUserId()));
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // 握手后无需额外处理
    }
}