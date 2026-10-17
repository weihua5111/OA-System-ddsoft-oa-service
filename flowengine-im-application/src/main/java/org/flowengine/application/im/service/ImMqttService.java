package org.flowengine.application.im.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.config.ImMqttProperties;
import org.flowengine.infrastructure.im.common.ImPushTypeConstants;
import org.flowengine.infrastructure.im.config.ImRealtimePushService;
import org.flowengine.infrastructure.im.config.ImSseService;
import org.flowengine.infrastructure.im.config.ImWebSocketSessionRegistry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.integration.annotation.ServiceActivator;
import org.springframework.integration.mqtt.support.MqttHeaders;
import org.springframework.integration.support.MessageBuilder;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.Map;

/**
 * 20250515-陈伟华-MQTT 消息服务
 * <p>
 * 功能说明：
 * 1. 发布消息到 MQTT 主题（用户/群组/广播）
 * 2. 接收 MQTT 消息并分发到业务层
 * 3. 支持 QoS、离线消息、遗嘱消息
 * <p>
 * 主题设计：
 * - im/user/{userId}：用户私聊消息
 * - im/group/{groupId}：群组消息
 * - im/broadcast：广播消息（系统通知）
 * <p>
 * 消息格式（JSON）：
 * <pre>
 * {
 *   "type": "friend|group|msg_state|heartbeat",
 *   "fromId": "发送者ID",
 *   "content": "消息内容",
 *   "contentType": "TEXT|IMAGE|FILE",
 *   "timestamp": 1234567890,
 *   "msgId": "消息ID"
 * }
 * </pre>
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Service
@ConditionalOnProperty(prefix = "flowengine.im", name = "mqtt-enabled", havingValue = "true")
@RequiredArgsConstructor
public class ImMqttService {

    private final MessageChannel mqttOutboundChannel;
    private final ImMqttProperties mqttProperties;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    // 20260908-新增：注入WebSocket和SSE服务用于消息转发
    private final ImWebSocketSessionRegistry wsRegistry;
    private final ImSseService sseService;
    private final ImRealtimePushService realtimePushService;

    // ========== 消息发布 ==========

    /**
     * 发布私聊消息到用户主题
     */
    public void publishToUser(String userId, Map<String, Object> message) {
        String topic = mqttProperties.getTopicPrefix() + "/user/" + userId;
        publishMessage(topic, message, mqttProperties.getQos());
    }

    /**
     * 发布群聊消息到群组主题
     */
    public void publishToGroup(String groupId, Map<String, Object> message) {
        String topic = mqttProperties.getTopicPrefix() + "/group/" + groupId;
        publishMessage(topic, message, mqttProperties.getQos());
    }

    /**
     * 发布广播消息（系统通知）
     */
    public void publishBroadcast(Map<String, Object> message) {
        String topic = mqttProperties.getTopicPrefix() + "/broadcast";
        publishMessage(topic, message, mqttProperties.getQos());
    }

    /**
     * 发布消息到指定主题
     */
    public void publishMessage(String topic, Map<String, Object> message, int qos) {
        try {
            String payload = objectMapper.writeValueAsString(message);

            Message<String> mqttMessage = MessageBuilder
                    .withPayload(payload)
                    .setHeader(MqttHeaders.TOPIC, topic)
                    .setHeader(MqttHeaders.QOS, qos)
                    .setHeader(MqttHeaders.RETAINED, false)
                    .build();

            mqttOutboundChannel.send(mqttMessage);

            log.debug("[MQTT] 发布消息到主题: topic={}, type={}, qos={}",
                    topic, message.get("type"), qos);
        } catch (Exception e) {
            log.error("[MQTT] 发布消息失败: topic={}, error={}", topic, e.getMessage());
        }
    }

    /**
     * 发布用户上下线状态
     */
    public void publishUserStatus(String userId, String status) {
        Map<String, Object> message = Map.of(
                "type", "user_status",
                "userId", userId,
                "status", status,
                "timestamp", System.currentTimeMillis()
        );
        publishBroadcast(message);
    }

    /**
     * 发布已读回执
     */
    public void publishReadReceipt(String fromUserId, String toUserId, String endCid) {
        Map<String, Object> message = Map.ofEntries(
                Map.entry("type", ImPushTypeConstants.MSG_STATE),
                Map.entry("fromId", fromUserId),
                Map.entry("id", fromUserId),
                Map.entry("endMsgId", endCid != null ? endCid : ""),
                Map.entry("toUserId", toUserId),
                Map.entry("timestamp", System.currentTimeMillis())
        );
        publishToUser(toUserId, message);
    }

    // ========== 消息接收 ==========

    /**
     * 接收 MQTT 消息（Spring Integration 自动调用）
     */
    @ServiceActivator(inputChannel = "mqttInputChannel")
    public void handleMqttMessage(Message<?> message) {
        try {
            String topic = message.getHeaders().get(MqttHeaders.RECEIVED_TOPIC, String.class);
            String payload = message.getPayload().toString();

            log.debug("[MQTT] 收到消息: topic={}, payload={}", topic, payload);

            // 解析消息
            @SuppressWarnings("unchecked")
            Map<String, Object> data = objectMapper.readValue(payload, Map.class);

            // 根据主题类型分发
            if (topic != null) {
                if (topic.contains("/user/")) {
                    handleUserMessage(topic, data);
                } else if (topic.contains("/group/")) {
                    handleGroupMessage(topic, data);
                } else if (topic.contains("/broadcast")) {
                    handleBroadcastMessage(data);
                }
            }
        } catch (Exception e) {
            log.error("[MQTT] 处理消息失败: {}", e.getMessage());
        }
    }

    /**
     * 处理用户消息
     */
    private void handleUserMessage(String topic, Map<String, Object> data) {
        String userId = extractUserIdFromTopic(topic);
        log.debug("[MQTT] 处理用户消息: userId={}, type={}", userId, data.get("type"));
        
        try {
            // 转发到 WebSocket 通道
            WebSocketSession wsSession = wsRegistry.get(userId);
            if (wsSession != null && wsSession.isOpen()) {
                String messageJson = objectMapper.writeValueAsString(data);
                wsSession.sendMessage(new TextMessage(messageJson));
                log.debug("[MQTT] 消息已转发到WebSocket: userId={}", userId);
            }
            
            // 转发到 SSE 通道
            sseService.pushMessage(userId, data);
            log.debug("[MQTT] 消息已转发到SSE: userId={}", userId);
            
        } catch (Exception e) {
            log.error("[MQTT] 转发用户消息失败: userId={}, error={}", userId, e.getMessage());
        }
    }

    /**
     * 处理群组消息
     */
    private void handleGroupMessage(String topic, Map<String, Object> data) {
        String groupId = extractGroupIdFromTopic(topic);
        log.debug("[MQTT] 处理群组消息: groupId={}, type={}", groupId, data.get("type"));
        
        try {
            // 简化处理：直接通过实时推送服务广播群组消息
            // 实时推送服务会处理群组成员分发逻辑
            data.put("groupId", groupId);
            data.put("type", ImPushTypeConstants.GROUP);
            // 降级到SSE广播，因为不知道群成员列表
            sseService.broadcastGroupMessage(groupId, data);
            
            log.debug("[MQTT] 群组消息已转发到SSE广播: groupId={}", groupId);
            
        } catch (Exception e) {
            log.error("[MQTT] 转发群组消息失败: groupId={}, error={}", groupId, e.getMessage());
        }
    }

    /**
     * 处理广播消息
     */
    private void handleBroadcastMessage(Map<String, Object> data) {
        log.debug("[MQTT] 处理广播消息: type={}", data.get("type"));
        
        try {
            // 使用SSE服务广播到所有在线用户
            sseService.broadcast("broadcast", data);
            log.debug("[MQTT] 广播消息已转发到所有在线用户: type={}", data.get("type"));
            
        } catch (Exception e) {
            log.error("[MQTT] 转发广播消息失败: type={}, error={}", data.get("type"), e.getMessage());
        }
    }

    // ========== 工具方法 ==========

    /**
     * 从主题中提取用户ID
     * 例如：im/user/123 → 123
     */
    private String extractUserIdFromTopic(String topic) {
        String[] parts = topic.split("/");
        return parts.length > 2 ? parts[parts.length - 1] : "";
    }

    /**
     * 从主题中提取群组ID
     * 例如：im/group/456 → 456
     */
    private String extractGroupIdFromTopic(String topic) {
        String[] parts = topic.split("/");
        return parts.length > 2 ? parts[parts.length - 1] : "";
    }

    // ========== 统计信息 ==========

    /**
     * 获取 MQTT 统计信息
     */
    public Map<String, Object> getStats() {
        return Map.of(
                "enabled", mqttProperties.getEnabled(),
                "brokerUrl", mqttProperties.getBrokerUrl(),
                "qos", mqttProperties.getQos(),
                "cleanSession", mqttProperties.getCleanSession(),
                "topicPrefix", mqttProperties.getTopicPrefix()
        );
    }
}
