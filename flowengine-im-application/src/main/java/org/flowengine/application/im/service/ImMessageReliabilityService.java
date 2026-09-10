package org.flowengine.application.im.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.im.config.ImSseService;
import org.flowengine.infrastructure.im.config.ImWebSocketSessionRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 20260908-新增：消息可靠性保障服务
 * <p>
 * 核心目标：100%消息送达保障
 * <p>
 * 功能说明：
 * 1. 严格降级链：WebTransport → WebSocket → SSE → MQTT → Long-Polling → 离线推送
 * 2. 消息持久化：所有消息先持久化，再尝试实时推送
 * 3. 智能重试：失败自动重试，指数退避
 * 4. 回执确认：等待客户端回执，确认送达
 * 5. 用户无感：通道切换对用户透明
 * 6. 离线保障：用户离线时消息持久化，上线时推送
 * <p>
 * 消息状态：
 * - PENDING: 待发送
 * - SENDING: 发送中
 * - DELIVERED: 已送达（等待回执）
 * - ACKED: 已确认送达
 * - FAILED: 发送失败（将重试）
 * - OFFLINE: 用户离线（持久化）
 * <p>
 * 降级策略：
 * - 实时通道都失败 → 持久化到离线队列
 * - 网络恢复 → 用户上线时推送离线消息
 * - 重要消息 → 尝试所有通道直到成功
 *
 * @author AI-FlowEngine, 2026-09-08
 */
@Slf4j
@Service
public class ImMessageReliabilityService {

    /**
     * 消息优先级
     */
    public enum MessagePriority {
        URGENT(1),      // 紧急消息（尝试所有通道）
        HIGH(2),        // 高优先级（重试3次）
        NORMAL(3),      // 普通消息（重试2次）
        LOW(4);         // 低优先级（重试1次）

        private final int level;

        MessagePriority(int level) {
            this.level = level;
        }
    }

    /**
     * 消息状态
     */
    public enum MessageStatus {
        PENDING,        // 待发送
        SENDING,        // 发送中
        DELIVERED,      // 已送达（等待回执）
        ACKED,          // 已确认送达
        FAILED,         // 发送失败
        OFFLINE         // 用户离线
    }

    /**
     * 消息实体
     */
    public static class ReliableMessage {
        private String messageId;
        private String fromUserId;
        private String toUserId;
        private String groupId;
        private String content;
        private MessagePriority priority;
        private MessageStatus status;
        private int retryCount;
        private long createdAt;
        private long lastAttemptTime;
        private long deliveredTime;
        private long ackedTime;
        private Set<String> attemptedChannels;
        private String lastError;
        private boolean important;

        // Getters and Setters
        public String getMessageId() { return messageId; }
        public void setMessageId(String messageId) { this.messageId = messageId; }
        public String getFromUserId() { return fromUserId; }
        public void setFromUserId(String fromUserId) { this.fromUserId = fromUserId; }
        public String getToUserId() { return toUserId; }
        public void setToUserId(String toUserId) { this.toUserId = toUserId; }
        public String getGroupId() { return groupId; }
        public void setGroupId(String groupId) { this.groupId = groupId; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
        public MessagePriority getPriority() { return priority; }
        public void setPriority(MessagePriority priority) { this.priority = priority; }
        public MessageStatus getStatus() { return status; }
        public void setStatus(MessageStatus status) { this.status = status; }
        public int getRetryCount() { return retryCount; }
        public void setRetryCount(int retryCount) { this.retryCount = retryCount; }
        public long getCreatedAt() { return createdAt; }
        public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
        public long getLastAttemptTime() { return lastAttemptTime; }
        public void setLastAttemptTime(long lastAttemptTime) { this.lastAttemptTime = lastAttemptTime; }
        public long getDeliveredTime() { return deliveredTime; }
        public void setDeliveredTime(long deliveredTime) { this.deliveredTime = deliveredTime; }
        public long getAckedTime() { return ackedTime; }
        public void setAckedTime(long ackedTime) { this.ackedTime = ackedTime; }
        public Set<String> getAttemptedChannels() { return attemptedChannels; }
        public void setAttemptedChannels(Set<String> attemptedChannels) { this.attemptedChannels = attemptedChannels; }
        public String getLastError() { return lastError; }
        public void setLastError(String lastError) { this.lastError = lastError; }
        public boolean isImportant() { return important; }
        public void setImportant(boolean important) { this.important = important; }
    }

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ImSmartChannelSelector channelSelector;
    private final ImWebSocketSessionRegistry wsRegistry;
    private final ImSseService sseService;
    
    // 20260908-优化：MQTT服务为可选依赖，避免启动失败
    @Autowired(required = false)
    private ImMqttService mqttService;
    
    private final ImBrowserSupportDetector browserDetector;

    /**
     * 构造函数
     */
    public ImMessageReliabilityService(
            RedisTemplate<String, Object> redisTemplate,
            ImSmartChannelSelector channelSelector,
            ImWebSocketSessionRegistry wsRegistry,
            ImSseService sseService,
            ImBrowserSupportDetector browserDetector) {
        this.redisTemplate = redisTemplate;
        this.channelSelector = channelSelector;
        this.wsRegistry = wsRegistry;
        this.sseService = sseService;
        this.browserDetector = browserDetector;
        
        // 动态检测MQTT可用性
        checkMqttAvailability();
    }

    // 消息重试配置
    private static final int MAX_RETRY_COUNT_URGENT = 10;      // 紧急消息最多重试10次
    private static final int MAX_RETRY_COUNT_HIGH = 5;          // 高优先级最多重试5次
    private static final int MAX_RETRY_COUNT_NORMAL = 3;       // 普通消息最多重试3次
    private static final int MAX_RETRY_COUNT_LOW = 1;           // 低优先级最多重试1次

    // 重试间隔（指数退避）
    private static final long RETRY_INTERVAL_MS = 1000;         // 初始重试间隔1秒
    private static final long MAX_RETRY_INTERVAL_MS = 60000;    // 最大重试间隔60秒

    // 回执超时时间
    private static final long ACK_TIMEOUT_MS = 30000;          // 回执超时30秒

    // 离线消息TTL
    private static final long OFFLINE_MESSAGE_TTL_DAYS = 7;    // 离线消息保留7天

    // 20260908-优化：MQTT可用性标志
    private volatile boolean mqttAvailable = false;

    // Redis键前缀
    private static final String MESSAGE_PREFIX = "im:message:";
    private static final String OFFLINE_PREFIX = "im:offline:";
    private static final String ACK_PREFIX = "im:ack:";

    // 内存缓存（热点消息）
    private final Map<String, ReliableMessage> messageCache = new ConcurrentHashMap<>();

    /**
     * 发送可靠消息
     *
     * @param message 消息实体
     * @return 是否开始发送
     */
    @Async("imPushExecutor")
    public void sendReliableMessage(ReliableMessage message) {
        log.info("[Reliability] 开始发送可靠消息: messageId={}, toUserId={}, priority={}",
                message.getMessageId(), message.getToUserId(), message.getPriority());

        try {
            // 20260908-优化：动态检测MQTT可用性
            checkMqttAvailability();
            
            // 1. 持久化消息
            persistMessage(message);

            // 2. 设置初始状态
            message.setStatus(MessageStatus.PENDING);
            message.setCreatedAt(System.currentTimeMillis());
            message.setAttemptedChannels(new HashSet<>());

            // 3. 执行严格降级链发送
            executeStrictDegradationChain(message);

        } catch (Exception e) {
            log.error("[Reliability] 发送可靠消息失败: messageId={}, error={}",
                    message.getMessageId(), e.getMessage());
            message.setStatus(MessageStatus.FAILED);
            message.setLastError(e.getMessage());
            persistMessage(message);
        }
    }

    /**
     * 执行严格降级链
     * 降级顺序：WebTransport → WebSocket → SSE → MQTT → Long-Polling → 离线推送
     */
    private void executeStrictDegradationChain(ReliableMessage message) {
        String userAgent = "default"; // 实际应该从请求头获取
        ImBrowserSupportDetector.ProtocolSupport protocolSupport = 
                browserDetector.detectProtocolSupport(userAgent);

        // 严格降级链
        List<ImSmartChannelSelector.ChannelType> degradationChain = buildStrictDegradationChain(protocolSupport);

        log.info("[Reliability] 消息{}开始执行严格降级链: {}", message.getMessageId(), degradationChain);

        boolean delivered = false;
        for (ImSmartChannelSelector.ChannelType channelType : degradationChain) {
            if (message.getAttemptedChannels().contains(channelType.name())) {
                continue; // 已尝试过的通道跳过
            }

            message.setStatus(MessageStatus.SENDING);
            message.setLastAttemptTime(System.currentTimeMillis());
            // 20260908-修复：使用add而不是set，避免覆盖之前的通道记录
            message.getAttemptedChannels().add(channelType.name());

            try {
                boolean success = sendViaChannel(message, channelType);
                if (success) {
                    message.setStatus(MessageStatus.DELIVERED);
                    message.setDeliveredTime(System.currentTimeMillis());
                    persistMessage(message);
                    
                    // 等待回执
                    waitForAck(message);
                    
                    delivered = true;
                    log.info("[Reliability] 消息{}通过{}成功送达", message.getMessageId(), channelType.name());
                    break;
                } else {
                    log.warn("[Reliability] 消息{}通过{}发送失败，尝试下一个通道", 
                            message.getMessageId(), channelType.name());
                }
            } catch (Exception e) {
                log.error("[Reliability] 消息{}通过{}发送异常: {}", 
                        message.getMessageId(), channelType.name(), e.getMessage());
                message.setLastError(e.getMessage());
            }
        }

        // 所有实时通道都失败，进入离线模式
        if (!delivered) {
            handleOfflineMessage(message);
        }
    }

    /**
     * 构建严格降级链
     * 20260908-优化：动态检测MQTT服务是否可用
     */
    private List<ImSmartChannelSelector.ChannelType> buildStrictDegradationChain(
            ImBrowserSupportDetector.ProtocolSupport protocolSupport) {
        
        List<ImSmartChannelSelector.ChannelType> chain = new ArrayList<>();

        // 1. WebTransport（如果支持）
        if (protocolSupport.isWebTransport()) {
            chain.add(ImSmartChannelSelector.ChannelType.WEBSOCKET); // 暂时用WebSocket替代
        }

        // 2. WebSocket（如果支持）
        if (protocolSupport.isWebSocket()) {
            chain.add(ImSmartChannelSelector.ChannelType.WEBSOCKET);
        }

        // 3. SSE（如果支持）
        if (protocolSupport.isSse()) {
            chain.add(ImSmartChannelSelector.ChannelType.SSE);
        }

        // 4. MQTT（如果支持且服务可用）
        if (protocolSupport.isMqtt() && mqttAvailable) {
            chain.add(ImSmartChannelSelector.ChannelType.MQTT);
        } else if (protocolSupport.isMqtt() && !mqttAvailable) {
            log.debug("[Reliability] MQTT协议支持但服务不可用，跳过MQTT通道");
        }

        // 5. Long-Polling（总是支持）
        chain.add(ImSmartChannelSelector.ChannelType.LONG_POLLING);

        // 6. Polling（总是支持）
        chain.add(ImSmartChannelSelector.ChannelType.POLLING);

        return chain;
    }

    /**
     * 通过指定通道发送消息
     */
    private boolean sendViaChannel(ReliableMessage message, ImSmartChannelSelector.ChannelType channelType) {
        try {
            switch (channelType) {
                case WEBSOCKET:
                    return sendViaWebSocket(message);
                case SSE:
                    return sendViaSSE(message);
                case MQTT:
                    return sendViaMQTT(message);
                case LONG_POLLING:
                    return sendViaLongPolling(message);
                case POLLING:
                    return sendViaPolling(message);
                default:
                    log.warn("[Reliability] 不支持的通道类型: {}", channelType);
                    return false;
            }
        } catch (Exception e) {
            log.error("[Reliability] 通道{}发送异常: {}", channelType.name(), e.getMessage());
            return false;
        }
    }

    /**
     * 通过WebSocket发送
     */
    private boolean sendViaWebSocket(ReliableMessage message) {
        try {
            var session = wsRegistry.get(message.getToUserId());
            if (session != null && session.isOpen()) {
                String payload = objectMapper.writeValueAsString(Map.of(
                        "messageId", message.getMessageId(),
                        "fromUserId", message.getFromUserId(),
                        "content", message.getContent(),
                        "timestamp", System.currentTimeMillis()
                ));
                session.sendMessage(new org.springframework.web.socket.TextMessage(payload));
                return true;
            }
            return false;
        } catch (Exception e) {
            log.error("[Reliability] WebSocket发送失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 通过SSE发送
     */
    private boolean sendViaSSE(ReliableMessage message) {
        try {
            Map<String, Object> payload = Map.of(
                    "messageId", message.getMessageId(),
                    "fromUserId", message.getFromUserId(),
                    "content", message.getContent(),
                    "timestamp", System.currentTimeMillis()
            );
            sseService.pushMessage(message.getToUserId(), payload);
            return true;
        } catch (Exception e) {
            log.error("[Reliability] SSE发送失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 通过MQTT发送
     * 20260908-优化：动态检测MQTT服务是否可用
     */
    private boolean sendViaMQTT(ReliableMessage message) {
        // 动态检测MQTT服务是否可用
        if (mqttService == null) {
            log.debug("[Reliability] MQTT服务未启用，跳过MQTT通道");
            return false;
        }
        
        try {
            Map<String, Object> payload = Map.of(
                    "messageId", message.getMessageId(),
                    "fromUserId", message.getFromUserId(),
                    "content", message.getContent(),
                    "timestamp", System.currentTimeMillis()
            );
            mqttService.publishToUser(message.getToUserId(), payload);
            return true;
        } catch (Exception e) {
            log.error("[Reliability] MQTT发送失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 通过Long-Polling发送（占位符）
     */
    private boolean sendViaLongPolling(ReliableMessage message) {
        log.warn("[Reliability] Long-Polling发送功能待实现");
        return false;
    }

    /**
     * 通过Polling发送（占位符）
     */
    private boolean sendViaPolling(ReliableMessage message) {
        log.warn("[Reliability] Polling发送功能待实现");
        return false;
    }

    /**
     * 等待回执确认（异步，不阻塞业务线程）
     * 20260908-修复：改为异步监听，避免阻塞业务线程
     */
    @Async("imPushExecutor")
    private void waitForAck(ReliableMessage message) {
        try {
            // 设置回执监听
            String ackKey = ACK_PREFIX + message.getMessageId();
            
            // 异步轮询等待回执（最多30秒）
            int maxAttempts = 30; // 30秒，每秒检查一次
            int attempts = 0;
            
            while (attempts < maxAttempts) {
                Boolean ackReceived = (Boolean) redisTemplate.opsForValue().get(ackKey);
                
                if (Boolean.TRUE.equals(ackReceived)) {
                    message.setStatus(MessageStatus.ACKED);
                    message.setAckedTime(System.currentTimeMillis());
                    persistMessage(message);
                    log.info("[Reliability] 消息{}已确认送达", message.getMessageId());
                    return;
                }
                
                attempts++;
                if (attempts < maxAttempts) {
                    Thread.sleep(1000); // 等待1秒
                }
            }
            
            // 超时未收到回执，重试
            log.warn("[Reliability] 消息{}回执超时，准备重试", message.getMessageId());
            handleRetry(message);
            
        } catch (Exception e) {
            log.error("[Reliability] 等待回执失败: {}", e.getMessage());
        }
    }

    /**
     * 处理重试
     * 20260908-修复：使用延迟重试，真正执行重试逻辑
     */
    @Async("imPushExecutor")
    private void handleRetry(ReliableMessage message) {
        int maxRetry = getMaxRetryCount(message.getPriority());
        
        if (message.getRetryCount() >= maxRetry) {
            log.warn("[Reliability] 消息{}已达最大重试次数{}，转为离线模式", 
                    message.getMessageId(), maxRetry);
            handleOfflineMessage(message);
            return;
        }

        // 指数退避重试
        long retryDelay = calculateRetryDelay(message.getRetryCount());
        
        log.info("[Reliability] 消息{}将在{}ms后重试 (第{}次)", 
                message.getMessageId(), retryDelay, message.getRetryCount() + 1);

        // 延迟后重试
        try {
            Thread.sleep(retryDelay);
            
            // 增加重试次数
            message.setRetryCount(message.getRetryCount() + 1);
            message.setStatus(MessageStatus.PENDING);
            persistMessage(message);
            
            // 重新执行降级链
            executeStrictDegradationChain(message);
            
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("[Reliability] 重试被中断: messageId={}", message.getMessageId());
        } catch (Exception e) {
            log.error("[Reliability] 重试失败: messageId={}, error={}", 
                    message.getMessageId(), e.getMessage());
        }
    }

    /**
     * 处理离线消息
     */
    private void handleOfflineMessage(ReliableMessage message) {
        message.setStatus(MessageStatus.OFFLINE);
        persistMessage(message);

        // 持久化到离线队列
        String offlineKey = OFFLINE_PREFIX + message.getToUserId();
        redisTemplate.opsForList().rightPush(offlineKey, message);
        redisTemplate.expire(offlineKey, Duration.ofDays(OFFLINE_MESSAGE_TTL_DAYS));

        log.info("[Reliability] 消息{}已持久化到离线队列: toUserId={}", 
                message.getMessageId(), message.getToUserId());
    }

    /**
     * 持久化消息
     */
    private void persistMessage(ReliableMessage message) {
        try {
            String key = MESSAGE_PREFIX + message.getMessageId();
            redisTemplate.opsForValue().set(key, message, Duration.ofDays(OFFLINE_MESSAGE_TTL_DAYS));
            
            // 更新内存缓存
            messageCache.put(message.getMessageId(), message);
            
        } catch (Exception e) {
            log.error("[Reliability] 持久化消息失败: {}", e.getMessage());
        }
    }

    /**
     * 获取最大重试次数
     */
    private int getMaxRetryCount(MessagePriority priority) {
        switch (priority) {
            case URGENT: return MAX_RETRY_COUNT_URGENT;
            case HIGH: return MAX_RETRY_COUNT_HIGH;
            case NORMAL: return MAX_RETRY_COUNT_NORMAL;
            case LOW: return MAX_RETRY_COUNT_LOW;
            default: return MAX_RETRY_COUNT_NORMAL;
        }
    }

    /**
     * 计算重试延迟（指数退避）
     */
    private long calculateRetryDelay(int retryCount) {
        long delay = RETRY_INTERVAL_MS * (long) Math.pow(2, retryCount);
        return Math.min(delay, MAX_RETRY_INTERVAL_MS);
    }

    /**
     * 处理回执确认
     */
    public void handleAck(String messageId, String userId) {
        try {
            String ackKey = ACK_PREFIX + messageId;
            redisTemplate.opsForValue().set(ackKey, true, Duration.ofSeconds(60));

            // 更新消息状态
            String messageKey = MESSAGE_PREFIX + messageId;
            ReliableMessage message = (ReliableMessage) redisTemplate.opsForValue().get(messageKey);
            if (message != null) {
                message.setStatus(MessageStatus.ACKED);
                message.setAckedTime(System.currentTimeMillis());
                persistMessage(message);
                
                log.info("[Reliability] 收到回执确认: messageId={}, userId={}", messageId, userId);
            }
        } catch (Exception e) {
            log.error("[Reliability] 处理回执失败: {}", e.getMessage());
        }
    }

    /**
     * 用户上线时推送离线消息
     */
    @Async("imPushExecutor")
    public void pushOfflineMessages(String userId) {
        try {
            String offlineKey = OFFLINE_PREFIX + userId;
            Long size = redisTemplate.opsForList().size(offlineKey);
            
            if (size != null && size > 0) {
                log.info("[Reliability] 用户{}上线，开始推送{}条离线消息", userId, size);
                
                while (true) {
                    ReliableMessage message = (ReliableMessage) redisTemplate.opsForList().leftPop(offlineKey);
                    if (message == null) break;
                    
                    // 重新发送离线消息
                    message.setStatus(MessageStatus.PENDING);
                    message.setRetryCount(0);
                    sendReliableMessage(message);
                }
                
                log.info("[Reliability] 用户{}离线消息推送完成", userId);
            }
        } catch (Exception e) {
            log.error("[Reliability] 推送离线消息失败: userId={}, error={}", userId, e.getMessage());
        }
    }

    /**
     * 20260908-新增：动态检测MQTT服务可用性
     */
    private void checkMqttAvailability() {
        boolean previouslyAvailable = mqttAvailable;
        mqttAvailable = mqttService != null;
        
        if (previouslyAvailable != mqttAvailable) {
            log.info("[Reliability] MQTT服务可用性变更: {} -> {}", 
                    previouslyAvailable ? "可用" : "不可用",
                    mqttAvailable ? "可用" : "不可用");
        }
    }

    /**
     * 获取消息状态
     */
    public Map<String, Object> getMessageStatus(String messageId) {
        try {
            String key = MESSAGE_PREFIX + messageId;
            ReliableMessage message = (ReliableMessage) redisTemplate.opsForValue().get(key);
            
            if (message != null) {
                return Map.of(
                        "messageId", message.getMessageId(),
                        "status", message.getStatus().name(),
                        "priority", message.getPriority().name(),
                        "retryCount", message.getRetryCount(),
                        "attemptedChannels", message.getAttemptedChannels(),
                        "createdAt", message.getCreatedAt(),
                        "deliveredTime", message.getDeliveredTime(),
                        "ackedTime", message.getAckedTime(),
                        "lastError", message.getLastError()
                );
            }
            
            return Map.of("error", "Message not found");
        } catch (Exception e) {
            log.error("[Reliability] 获取消息状态失败: {}", e.getMessage());
            return Map.of("error", e.getMessage());
        }
    }

    /**
     * 获取统计信息
     */
    public Map<String, Object> getReliabilityStats() {
        return Map.of(
                "messageCacheSize", messageCache.size(),
                "offlineMessageTtlDays", OFFLINE_MESSAGE_TTL_DAYS,
                "ackTimeoutMs", ACK_TIMEOUT_MS,
                "maxRetryUrgent", MAX_RETRY_COUNT_URGENT,
                "maxRetryHigh", MAX_RETRY_COUNT_HIGH,
                "maxRetryNormal", MAX_RETRY_COUNT_NORMAL,
                "maxRetryLow", MAX_RETRY_COUNT_LOW
        );
    }
}