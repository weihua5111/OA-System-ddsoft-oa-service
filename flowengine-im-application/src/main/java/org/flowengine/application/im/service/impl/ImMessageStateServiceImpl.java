package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.converter.MessageStateConverter;
import org.flowengine.application.im.dto.MessageAckDTO;
import org.flowengine.application.im.dto.MessageStateDTO;
import org.flowengine.application.im.service.ImMessageStateService;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.domain.repository.ImGroupMemberRepository;
import org.flowengine.im.domain.repository.ImMessageRepository;
import org.flowengine.infrastructure.im.config.ImAckParticipantGuard;
import org.flowengine.infrastructure.im.config.ImRealtimePushService;
import org.flowengine.im.infrastructure.persistence.po.ImMessageStatePO;
import org.flowengine.im.infrastructure.repository.ImMessageStateRepositoryImpl;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.flowengine.application.im.service.ImMessageStateService.MessageState;

/**
 * P0-1: 消息状态服务实现
 * <p>
 * 负责管理消息的状态转换和持久化
 * 提供同步和异步的状态记录方法
 * 使用DTO转换器解决DDD分层架构依赖问题
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImMessageStateServiceImpl implements ImMessageStateService {

    private final ImMessageStateRepositoryImpl messageStateRepository;
    private final ImMessageRepository messageRepository;
    private final ImGroupMemberRepository groupMemberRepository;
    private final StringRedisTemplate stringRedisTemplate;
    private final ImRealtimePushService realtimePushService;

    /**
     * 获取当前实例ID（用于多实例部署场景）
     */
    private static final String INSTANCE_ID = UUID.randomUUID().toString().replace("-", "").substring(0, 12);

    /**
     * 消息已处理标记的Redis key前缀
     */
    private static final String PROCESSED_MSG_KEY_PREFIX = "im:msg:processed:";

    /**
     * 消息已处理标记的Redis key过期时间（小时）
     */
    private static final long PROCESSED_MSG_EXPIRE_HOURS = 24;

    /**
     * 待补发离线消息的Redis key前缀
     */
    private static final String PENDING_OFFLINE_KEY_PREFIX = "im:pending:offline:";

    @Override
    public MessageStateDTO recordState(String msgId, MessageState state, 
                                          String deviceId, Long userId, String instanceId) {
        if (msgId == null || msgId.isBlank()) {
            log.warn("[MessageState] 消息ID为空，无法记录状态");
            return null;
        }

        if (state == null) {
            log.warn("[MessageState] 状态类型为空，无法记录状态: msgId={}", msgId);
            return null;
        }

        // 检查状态转换是否合法
        if (!canTransition(msgId, state)) {
            log.warn("[MessageState] 状态转换不合法: msgId={}, currentState={}, newState={}", 
                    msgId, getLatestState(msgId).map(s -> s.getState()).orElse("NONE"), state.name());
            return null;
        }

        try {
            ImMessageStatePO po = ImMessageStatePO.builder()
                    .id(UUID.randomUUID().toString())
                    .msgId(msgId)
                    .state(state.name())
                    .stateTime(LocalDateTime.now())
                    .deviceId(deviceId)
                    .userId(userId)
                    .instanceId(instanceId != null ? instanceId : INSTANCE_ID)
                    .createTime(LocalDateTime.now())
                    .build();

            ImMessageStatePO savedPO = messageStateRepository.save(po);
            
            // 推送状态变更通知（传递消息类型用于判断群聊）
            pushStateChangeNotification(msgId, state, userId, messageRepository);

            log.debug("[MessageState] 记录消息状态成功: msgId={}, state={}, deviceId={}, userId={}", 
                    msgId, state.name(), deviceId, userId);
            
            return MessageStateConverter.toDTO(savedPO);
        } catch (Exception e) {
            log.error("[MessageState] 记录消息状态失败: msgId={}, state={}, error={}", 
                    msgId, state.name(), e.getMessage(), e);
            return null;
        }
    }

    @Override
    @Async("imPushExecutor")
    public void recordStateAsync(String msgId, MessageState state, 
                                 String deviceId, Long userId, String instanceId) {
        // 异步记录状态，不阻塞主流程。
        //
        // 20261017-审计澄清：审计报告曾把本方法记为「@Async 自调用失效」的缺陷，这是误判。
        // 方向本来就正确 —— @Async 标注在 public 方法上、由外部调用方经 Spring 代理触发，
        // 方法内部调 recordState 是「异步方法里做同步事」，不是自调用失效。
        //
        // 真实情况：本方法全仓零调用方（仅接口声明 + 本实现）。@Async 在此确实是空转的，
        // 但那是「没人用」而非「用错了」。按决策保留，等有真实调用方时自然生效。
        recordState(msgId, state, deviceId, userId, instanceId);
    }

    @Override
    public Optional<MessageStateDTO> getLatestState(String msgId) {
        if (msgId == null || msgId.isBlank()) {
            return Optional.empty();
        }

        try {
            Optional<ImMessageStatePO> poOpt = messageStateRepository.findLatestByMsgId(msgId);
            return poOpt.map(MessageStateConverter::toDTO);
        } catch (Exception e) {
            log.error("[MessageState] 查询最新状态失败: msgId={}, error={}", msgId, e.getMessage(), e);
            return Optional.empty();
        }
    }

    @Override
    public List<MessageStateDTO> getStateHistory(String msgId) {
        if (msgId == null || msgId.isBlank()) {
            return List.of();
        }

        try {
            List<ImMessageStatePO> pos = messageStateRepository.findByMsgId(msgId);
            return MessageStateConverter.toDTOList(pos);
        } catch (Exception e) {
            log.error("[MessageState] 查询状态历史失败: msgId={}, error={}", msgId, e.getMessage(), e);
            return List.of();
        }
    }

    @Override
    public List<MessageStateDTO> getStateByType(String msgId, MessageState state) {
        if (msgId == null || msgId.isBlank() || state == null) {
            return List.of();
        }

        try {
            List<ImMessageStatePO> pos = messageStateRepository.findByMsgIdAndState(msgId, state.name());
            return MessageStateConverter.toDTOList(pos);
        } catch (Exception e) {
            log.error("[MessageState] 查询指定状态失败: msgId={}, state={}, error={}", 
                    msgId, state.name(), e.getMessage(), e);
            return List.of();
        }
    }

    @Override
    public boolean canTransition(String msgId, MessageState newState) {
        if (msgId == null || msgId.isBlank() || newState == null) {
            return false;
        }

        Optional<MessageStateDTO> latestStateOpt = getLatestState(msgId);
        
        // 如果没有历史状态，允许创建SENDING或SENT状态
        if (latestStateOpt.isEmpty()) {
            return newState == MessageState.SENDING || 
                   newState == MessageState.SENT;
        }

        // 检查状态转换是否合法
        String currentState = latestStateOpt.get().getState();
        return checkStateTransition(currentState, newState.name());
    }

    /**
     * 检查状态转换是否合法
     */
    private boolean checkStateTransition(String currentState, String newState) {
        if (currentState == null) {
            return newState.equals(MessageState.SENDING.name()) || newState.equals(MessageState.SENT.name());
        }

        return switch (currentState) {
            case "SENDING" -> newState.equals(MessageState.SENT.name()) || newState.equals(MessageState.DELIVERED.name());
            case "SENT" -> newState.equals(MessageState.DELIVERED.name()) || newState.equals(MessageState.READ.name());
            case "DELIVERED" -> newState.equals(MessageState.READ.name());
            case "READ" -> false; // 已读状态不能再转换
            default -> false;
        };
    }

    @Override
    public int batchRecordStates(List<MessageStateDTO> messageStates) {
        if (messageStates == null || messageStates.isEmpty()) {
            return 0;
        }

        try {
            List<ImMessageStatePO> pos = MessageStateConverter.toPOList(messageStates);
            int count = messageStateRepository.saveAll(pos);
            log.info("[MessageState] 批量记录消息状态成功: count={}", count);
            return count;
        } catch (Exception e) {
            log.error("[MessageState] 批量记录消息状态失败: count={}, error={}", 
                    messageStates.size(), e.getMessage(), e);
            return 0;
        }
    }

    @Override
    public int deleteMessageStates(String msgId) {
        if (msgId == null || msgId.isBlank()) {
            return 0;
        }

        try {
            int count = messageStateRepository.deleteByMsgId(msgId);
            log.info("[MessageState] 删除消息状态成功: msgId={}, count={}", msgId, count);
            return count;
        } catch (Exception e) {
            log.error("[MessageState] 删除消息状态失败: msgId={}, error={}", msgId, e.getMessage(), e);
            return 0;
        }
    }

    @Override
    public int cleanupOldStates(int daysToKeep) {
        if (daysToKeep <= 0) {
            log.warn("[MessageState] 保留天数必须大于0: daysToKeep={}", daysToKeep);
            return 0;
        }

        try {
            LocalDateTime cutoffTime = LocalDateTime.now().minusDays(daysToKeep);
            int count = messageStateRepository.deleteBeforeTime(cutoffTime);
            log.info("[MessageState] 清理历史状态数据成功: daysToKeep={}, count={}", daysToKeep, count);
            return count;
        } catch (Exception e) {
            log.error("[MessageState] 清理历史状态数据失败: daysToKeep={}, error={}", 
                    daysToKeep, e.getMessage(), e);
            return 0;
        }
    }

    @Override
    public Map<MessageState, Long> getStateStatistics() {
        Map<MessageState, Long> statistics = new HashMap<>();
        
        try {
            for (MessageState state : MessageState.values()) {
                long count = messageStateRepository.countByState(state.name());
                statistics.put(state, count);
            }
            
            log.debug("[MessageState] 状态统计: {}", statistics);
            return statistics;
        } catch (Exception e) {
            log.error("[MessageState] 获取状态统计失败: error={}", e.getMessage(), e);
            return statistics;
        }
    }

    @Override
    public void ack(String msgId, String userId, String status) {
        if (msgId == null || msgId.isBlank() || userId == null || userId.isBlank()) {
            log.warn("[MessageState] ACK参数不完整: msgId={}, userId={}", msgId, userId);
            return;
        }

        try {
            if (!assertAckParticipant(msgId, userId)) {
                return;
            }
            // 根据回执状态记录不同的消息状态
            if ("delivered".equalsIgnoreCase(status)) {
                recordState(msgId, MessageState.DELIVERED, null, Long.parseLong(userId), null);
            } else if ("read".equalsIgnoreCase(status)) {
                recordState(msgId, MessageState.READ, null, Long.parseLong(userId), null);
            } else {
                log.debug("[MessageState] 未知的ACK状态: msgId={}, status={}", msgId, status);
            }
            
            log.debug("[MessageState] ACK处理成功: msgId={}, userId={}, status={}", msgId, userId, status);
        } catch (Exception e) {
            log.error("[MessageState] ACK处理失败: msgId={}, userId={}, status={}, error={}", 
                    msgId, userId, status, e.getMessage(), e);
        }
    }

    @Override
    public boolean processAck(MessageAckDTO ackDTO) {
        if (ackDTO == null || ackDTO.msgId() == null || ackDTO.userId() == null) {
            log.warn("[MessageState] ACK参数不完整: msgId={}, userId={}", 
                    ackDTO != null ? ackDTO.msgId() : null, 
                    ackDTO != null ? ackDTO.userId() : null);
            return false;
        }

        try {
            if (!assertAckParticipant(ackDTO.msgId(), ackDTO.userId())) {
                return false;
            }

            // 解析状态枚举
            MessageState state;
            try {
                state = MessageState.valueOf(ackDTO.status());
            } catch (IllegalArgumentException e) {
                log.warn("[MessageState] 无效的状态类型: status={}", ackDTO.status());
                return false;
            }

            // 记录状态（使用traceId作为deviceId参数）
            MessageStateDTO result = recordState(
                ackDTO.msgId(),
                state,
                ackDTO.traceId(), // 使用traceId作为deviceId
                Long.parseLong(ackDTO.userId()),
                ackDTO.traceId()
            );

            // 标记已处理
            markProcessed(ackDTO.msgId());

            return result != null;

        } catch (Exception e) {
            log.error("[MessageState] 处理ACK失败: msgId={}, userId={}, error={}", 
                    ackDTO.msgId(), ackDTO.userId(), e.getMessage(), e);
            return false;
        }
    }

    @Override
    public void markProcessed(String msgId) {
        if (msgId == null || msgId.isBlank()) {
            return;
        }

        try {
            String key = PROCESSED_MSG_KEY_PREFIX + msgId;
            stringRedisTemplate.opsForValue().set(key, "1", PROCESSED_MSG_EXPIRE_HOURS, TimeUnit.HOURS);
            log.debug("[MessageState] 标记消息已处理: msgId={}", msgId);
        } catch (Exception e) {
            log.error("[MessageState] 标记消息已处理失败: msgId={}, error={}", msgId, e.getMessage(), e);
        }
    }

    @Override
    public boolean isProcessed(String msgId) {
        if (msgId == null || msgId.isBlank()) {
            return false;
        }

        try {
            String key = PROCESSED_MSG_KEY_PREFIX + msgId;
            String value = stringRedisTemplate.opsForValue().get(key);
            return "1".equals(value);
        } catch (Exception e) {
            log.error("[MessageState] 检查消息处理状态失败: msgId={}, error={}", msgId, e.getMessage(), e);
            return false;
        }
    }

    @Override
    public void addPendingOfflineMessage(String userId, String msgId) {
        if (userId == null || userId.isBlank() || msgId == null || msgId.isBlank()) {
            return;
        }

        try {
            String key = PENDING_OFFLINE_KEY_PREFIX + userId;
            stringRedisTemplate.opsForSet().add(key, msgId);
            stringRedisTemplate.expire(key, 7, TimeUnit.DAYS);
            log.debug("[MessageState] 添加待补发离线消息: userId={}, msgId={}", userId, msgId);
        } catch (Exception e) {
            log.error("[MessageState] 添加待补发离线消息失败: userId={}, msgId={}, error={}",
                    userId, msgId, e.getMessage(), e);
        }
    }

    @Override
    public void removePendingOfflineMessage(String userId, String msgId) {
        removePendingOfflineMessages(userId, msgId == null ? null : java.util.List.of(msgId));
    }

    @Override
    public void removePendingOfflineMessages(String userId, Collection<String> msgIds) {
        if (userId == null || userId.isBlank() || msgIds == null || msgIds.isEmpty()) {
            return;
        }
        // 过滤空值：Set 存的是消息ID，空白串入队只会污染待补发集合
        String[] members = msgIds.stream()
                .filter(id -> id != null && !id.isBlank())
                .distinct()
                .toArray(String[]::new);
        if (members.length == 0) {
            return;
        }

        try {
            String key = PENDING_OFFLINE_KEY_PREFIX + userId;
            // SREM 是变参签名，传数组会被当成「单个 Object 元素」而非展开，
            // 这里显式转成 Object[] 才是批量删除
            stringRedisTemplate.opsForSet().remove(key, (Object[]) members);
            log.debug("[MessageState] 移除待补发离线消息: userId={}, count={}", userId, members.length);
        } catch (Exception e) {
            log.error("[MessageState] 移除待补发离线消息失败: userId={}, count={}, error={}",
                    userId, members.length, e.getMessage(), e);
        }
    }

    /**
     * ACK 仅允许消息收件人 / 发件人 / 群成员。
     */
    private boolean assertAckParticipant(String msgId, String userId) {
        Optional<ImMessage> messageOpt = messageRepository.findById(msgId);
        if (messageOpt.isEmpty()) {
            // 无业务消息时放行（可能是系统/可靠旁路消息），由上层 Reliability 再校验
            log.debug("[MessageState] ACK 无业务消息记录，跳过归属: msgId={}", msgId);
            return true;
        }
        ImMessage message = messageOpt.get();
        boolean allowed;
        try {
            allowed = ImAckParticipantGuard.isAllowed(
                    userId,
                    message.getFromUserId(),
                    message.getToUserId(),
                    message.getType(),
                    message.getToGroupId(),
                    gid -> groupMemberRepository.findByGroupIdAndUserId(gid, userId).isPresent()
            );
        } catch (Exception e) {
            log.warn("[MessageState] 群成员校验失败: msgId={}, userId={}, err={}", msgId, userId, e.getMessage());
            allowed = false;
        }
        if (!allowed) {
            log.warn("[MessageState] 拒绝非参与方 ACK: msgId={}, userId={}, from={}, to={}",
                    msgId, userId, message.getFromUserId(), message.getToUserId());
        }
        return allowed;
    }

    /**
     * 推送状态变更通知
     */
    private void pushStateChangeNotification(String msgId, MessageState state, Long userId, ImMessageRepository messageRepository) {
        try {
            Map<String, Object> notification = Map.of(
                "type", "message_state",
                "msgId", msgId,
                "state", state.name(),
                "userId", userId != null ? String.valueOf(userId) : "",
                "timestamp", System.currentTimeMillis()
            );

            // 查询消息信息，判断是否为群聊
            Optional<ImMessage> messageOpt = messageRepository.findById(msgId);
            if (messageOpt.isEmpty()) {
                log.warn("[MessageState] 消息不存在，无法推送状态通知: msgId={}", msgId);
                return;
            }

            ImMessage message = messageOpt.get();
            boolean isGroupMessage = "group".equals(message.getType()) || "groupchat".equals(message.getType());

            if (isGroupMessage) {
                // 群聊状态通知：根据状态类型决定推送范围
                if (state == MessageState.DELIVERED || state == MessageState.READ) {
                    // DELIVERED/READ状态：推送给发送方（让他知道消息已送达/已读）
                    if (message.getFromUserId() != null) {
                        boolean pushed = realtimePushService.pushToUser(message.getFromUserId(), notification);
                        if (pushed) {
                            log.debug("[MessageState] 群聊状态通知推送成功（发送方）: msgId={}, state={}, userId={}", 
                                    msgId, state.name(), message.getFromUserId());
                        }
                    }
                } else {
                    // SENT状态：推送给所有群成员
                    pushToGroupMembers(message.getToGroupId(), notification);
                }
            } else {
                // 单聊状态通知：推送给消息发送方
                if (userId != null) {
                    boolean pushed = realtimePushService.pushToUser(String.valueOf(userId), notification);
                    if (pushed) {
                        log.debug("[MessageState] 状态变更通知推送成功: msgId={}, state={}, userId={}", msgId, state.name(), userId);
                    } else {
                        log.warn("[MessageState] 状态变更通知推送失败，用户离线: msgId={}, state={}, userId={}", msgId, state.name(), userId);
                    }
                }
            }

        } catch (Exception e) {
            log.error("[MessageState] 推送状态变更通知失败: msgId={}, state={}, error={}", msgId, state.name(), e.getMessage(), e);
        }
    }

    /**
     * 推送通知给群成员
     */
    private void pushToGroupMembers(String groupId, Map<String, Object> notification) {
        try {
            List<ImGroupMember> members = groupMemberRepository.findByGroupId(groupId);
            if (members == null || members.isEmpty()) {
                log.warn("[MessageState] 群成员列表为空: groupId={}", groupId);
                return;
            }

            int successCount = 0;
            int failCount = 0;

            for (ImGroupMember member : members) {
                String memberUserId = String.valueOf(member.getUserId());
                boolean pushed = realtimePushService.pushToUser(memberUserId, notification);
                if (pushed) {
                    successCount++;
                } else {
                    failCount++;
                }
            }

            log.info("[MessageState] 群聊状态通知推送完成: groupId={}, total={}, success={}, fail={}", 
                    groupId, members.size(), successCount, failCount);

        } catch (Exception e) {
            log.error("[MessageState] 推送群聊状态通知失败: groupId={}, error={}", groupId, e.getMessage(), e);
        }
    }
}
