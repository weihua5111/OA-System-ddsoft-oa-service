package org.flowengine.application.im.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImOfflineQueueService;
import org.flowengine.infrastructure.im.config.ImSseService;
import org.flowengine.infrastructure.im.config.ImTransportService;
import org.flowengine.infrastructure.im.config.ImWebSocketSessionRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 20260908-新增：消息可靠性保障服务
 * <p>
 * 20260911-修正：主发信路径不经过本服务；本服务提供降级链/ACK/离线补发能力，
 * <b>不保证</b>「100% 送达」。对外宣称以实际接入面为准。
 * <p>
 * 功能说明：
 * 1. 严格降级链：WebTransport → WebSocket → SSE → MQTT → Long-Polling → 离线推送
 * 2. 消息持久化：接入本服务的消息先持久化，再尝试实时推送
 * 3. 回执确认：客户端 `/fe/im/ack` 上报后置 ACKED
 * 4. 离线保障：实时通道失败时进入离线队列，上线补发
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
    private final ImTransportService transportService;
    private final ImOfflineQueueService offlineQueueService;
    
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
            ImTransportService transportService,
            ImBrowserSupportDetector browserDetector,
            ImOfflineQueueService offlineQueueService) {
        this.redisTemplate = redisTemplate;
        this.channelSelector = channelSelector;
        this.wsRegistry = wsRegistry;
        this.sseService = sseService;
        this.transportService = transportService;
        this.browserDetector = browserDetector;
        this.offlineQueueService = offlineQueueService;
        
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

    // Redis键前缀（状态/ACK；离线统一走 ImOfflineQueueService）
    private static final String MESSAGE_PREFIX = "im:message:";
    private static final String ACK_PREFIX = "im:ack:";
    /** 旧 Reliability 专用离线键，仅迁移期排空 */
    private static final String LEGACY_OFFLINE_PREFIX = "im:offline:";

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
                    boolean pollOnly = channelType == ImSmartChannelSelector.ChannelType.LONG_POLLING
                            || channelType == ImSmartChannelSelector.ChannelType.POLLING;
                    // Polling 入队 ≠ 已送达；等客户端拉取后 /fe/im/ack
                    message.setStatus(pollOnly ? MessageStatus.PENDING : MessageStatus.DELIVERED);
                    if (!pollOnly) {
                        message.setDeliveredTime(System.currentTimeMillis());
                        delivered = true;
                    }
                    persistMessage(message);
                    log.info("[Reliability] 消息{}通过{}{}（等待客户端 ACK）",
                            message.getMessageId(), channelType.name(),
                            pollOnly ? "已入队" : "成功投递");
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
     * 通过指定通道发送消息，并回写通道统计（供启发式选路学习）。
     */
    private boolean sendViaChannel(ReliableMessage message, ImSmartChannelSelector.ChannelType channelType) {
        long start = System.currentTimeMillis();
        boolean success = false;
        try {
            switch (channelType) {
                case WEBSOCKET:
                    success = sendViaWebSocket(message);
                    break;
                case SSE:
                    success = sendViaSSE(message);
                    break;
                case MQTT:
                    success = sendViaMQTT(message);
                    break;
                case LONG_POLLING:
                    success = sendViaLongPolling(message);
                    break;
                case POLLING:
                    success = sendViaPolling(message);
                    break;
                default:
                    log.warn("[Reliability] 不支持的通道类型: {}", channelType);
                    success = false;
            }
            return success;
        } catch (Exception e) {
            log.error("[Reliability] 通道{}发送异常: {}", channelType.name(), e.getMessage());
            success = false;
            return false;
        } finally {
            try {
                channelSelector.recordChannelResult(channelType, success, System.currentTimeMillis() - start);
            } catch (Exception ignored) {
                // 统计失败不影响投递
            }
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
                        "type", "friend",
                        "msgId", message.getMessageId(),
                        "fromId", message.getFromUserId() != null ? message.getFromUserId() : "",
                        "content", message.getContent() != null ? message.getContent() : "",
                        "contentType", "TEXT",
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
            // 20260911-修复：离线不得假成功，否则降级链误判已送达
            if (!sseService.isUserOnline(message.getToUserId())) {
                return false;
            }
            Map<String, Object> payload = Map.of(
                    "type", "friend",
                    "msgId", message.getMessageId(),
                    "fromId", message.getFromUserId() != null ? message.getFromUserId() : "",
                    "content", message.getContent() != null ? message.getContent() : "",
                    "contentType", "TEXT",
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
                    "type", "friend",
                    "msgId", message.getMessageId(),
                    "fromId", message.getFromUserId() != null ? message.getFromUserId() : "",
                    "content", message.getContent() != null ? message.getContent() : "",
                    "contentType", "TEXT",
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
     * 通过Long-Polling / Polling 队列投递（写入 ImTransportService 待拉队列）
     */
    private boolean sendViaLongPolling(ReliableMessage message) {
        return enqueuePolling(message);
    }

    private boolean sendViaPolling(ReliableMessage message) {
        return enqueuePolling(message);
    }

    private boolean enqueuePolling(ReliableMessage message) {
        try {
            Map<String, Object> payload = Map.of(
                    "type", "friend",
                    "msgId", message.getMessageId(),
                    "fromId", message.getFromUserId() != null ? message.getFromUserId() : "",
                    "content", message.getContent() != null ? message.getContent() : "",
                    "contentType", "TEXT",
                    "timestamp", System.currentTimeMillis()
            );
            transportService.pushMessage(message.getToUserId(), payload);
            return true;
        } catch (Exception e) {
            log.error("[Reliability] Polling 队列写入失败: {}", e.getMessage());
            return false;
        }
    }



    /**
     * 处理离线消息：写入统一 Redis List 信封队列
     */
    private void handleOfflineMessage(ReliableMessage message) {
        message.setStatus(MessageStatus.OFFLINE);
        persistMessage(message);

        if (message.getToUserId() == null || message.getToUserId().isBlank()) {
            log.warn("[Reliability] 离线入队跳过：toUserId 为空 messageId={}", message.getMessageId());
            return;
        }
        Map<String, String> envelope = ImOfflineQueueService.buildEnvelope(
                message.getMessageId(),
                message.getFromUserId(),
                "",
                "",
                message.getContent(),
                "TEXT",
                message.getGroupId() != null && !message.getGroupId().isBlank() ? "group" : "friend",
                message.getToUserId(),
                System.currentTimeMillis()
        );
        offlineQueueService.enqueue(message.getToUserId(), envelope, OFFLINE_MESSAGE_TTL_DAYS * 24L * 3600L);

        log.info("[Reliability] 消息{}已写入统一离线队列: toUserId={}",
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
     * 处理回执确认（仅收件人 / ReliableMessage.toUserId）
     */
    public void handleAck(String messageId, String userId) {
        try {
            String messageKey = MESSAGE_PREFIX + messageId;
            ReliableMessage message = (ReliableMessage) redisTemplate.opsForValue().get(messageKey);
            if (message != null) {
                String to = message.getToUserId();
                if (to != null && !to.isBlank() && userId != null && !to.equals(userId)) {
                    log.warn("[Reliability] 拒绝非收件人 ACK: messageId={}, toUserId={}, actor={}",
                            messageId, to, userId);
                    throw new IllegalArgumentException("无权确认该消息回执");
                }
                String ackKey = ACK_PREFIX + messageId;
                redisTemplate.opsForValue().set(ackKey, true, Duration.ofSeconds(60));
                message.setStatus(MessageStatus.ACKED);
                message.setAckedTime(System.currentTimeMillis());
                persistMessage(message);
                log.info("[Reliability] 收到回执确认: messageId={}, userId={}", messageId, userId);
            } else {
                // 无可靠消息记录时仍记 ACK 键，避免客户端重试风暴；归属由业务消息表侧校验更严
                String ackKey = ACK_PREFIX + messageId;
                redisTemplate.opsForValue().set(ackKey, true, Duration.ofSeconds(60));
                log.debug("[Reliability] ACK 无可靠消息缓存: messageId={}, userId={}", messageId, userId);
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("[Reliability] 处理回执失败: {}", e.getMessage());
            throw new IllegalStateException("ack failed", e);
        }
    }

    /**
     * 获取消息状态（需调用方校验归属；本方法返回含 from/to 供控制器校验）
     */
    public Map<String, Object> getMessageStatus(String messageId) {
        return getMessageStatus(messageId, null);
    }

    /**
     * @param viewerUserId 非空时校验必须是 from 或 to
     */
    public Map<String, Object> getMessageStatus(String messageId, String viewerUserId) {
        try {
            String key = MESSAGE_PREFIX + messageId;
            ReliableMessage message = (ReliableMessage) redisTemplate.opsForValue().get(key);

            if (message != null) {
                if (viewerUserId != null && !viewerUserId.isBlank()) {
                    boolean ok = viewerUserId.equals(message.getFromUserId())
                            || viewerUserId.equals(message.getToUserId());
                    if (!ok) {
                        return Map.of("error", "无权查看该消息状态", "messageId", messageId);
                    }
                }
                return Map.of(
                        "messageId", message.getMessageId(),
                        "status", message.getStatus().name(),
                        "priority", message.getPriority().name(),
                        "retryCount", message.getRetryCount(),
                        "attemptedChannels", message.getAttemptedChannels(),
                        "createdAt", message.getCreatedAt(),
                        "deliveredTime", message.getDeliveredTime(),
                        "ackedTime", message.getAckedTime(),
                        "lastError", message.getLastError() != null ? message.getLastError() : ""
                );
            }

            return Map.of("error", "Message not found", "messageId", messageId);
        } catch (Exception e) {
            log.error("[Reliability] 获取消息状态失败: {}", e.getMessage());
            return Map.of("error", e.getMessage() != null ? e.getMessage() : "query failed");
        }
    }

    /**
     * 用户上线时：排空旧 Reliability 离线键（迁移），主补发由 Endpoint.replayOffline 走 Redis List。
     */
    @Async("imPushExecutor")
    public void pushOfflineMessages(String userId) {
        if (userId == null || userId.isBlank()) return;
        try {
            String legacyKey = LEGACY_OFFLINE_PREFIX + userId;
            int migrated = 0;
            while (migrated < 500) {
                Object item = redisTemplate.opsForList().leftPop(legacyKey);
                if (item == null) break;
                if (item instanceof ReliableMessage message) {
                    handleOfflineMessage(message);
                    migrated++;
                }
            }
            if (migrated > 0) {
                log.info("[Reliability] 已迁移旧离线队列到统一 List: userId={}, count={}", userId, migrated);
            }
        } catch (Exception e) {
            log.error("[Reliability] 迁移旧离线队列失败: userId={}, error={}", userId, e.getMessage());
        }
    }

    /**
     * 动态检测 MQTT 服务可用性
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