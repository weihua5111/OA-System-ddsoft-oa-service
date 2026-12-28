package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageWithdrawDTO;
import org.flowengine.application.im.port.ImAppfaPushPort;
import org.flowengine.application.im.service.ImMessageWithdrawService;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.domain.model.value.GroupPosition;
import org.flowengine.im.domain.repository.ImGroupMemberRepository;
import org.flowengine.im.domain.repository.ImMessageRepository;
import org.flowengine.im.domain.repository.ImRealtimePushPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * P0-1: 消息撤回服务实现
 * <p>
 * 负责处理消息撤回功能，包括权限检查、时间窗口检查、撤回状态更新等
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImMessageWithdrawServiceImpl implements ImMessageWithdrawService {

    private final ImMessageRepository messageRepository;
    private final ImGroupMemberRepository groupMemberRepository;
    private final StringRedisTemplate stringRedisTemplate;
    private final ImRealtimePushPort realtimePushService;
    /**
     * 移动端（appfa）实时推送出口。
     * 用 ObjectProvider 延迟获取：appfa 兼容层未部署时无实现，撤回主链路照常工作（与发消息一致）。
     */
    private final ObjectProvider<ImAppfaPushPort> appfaPushPortProvider;

    /**
     * 默认撤回时间窗口：2分钟（120秒）
     * 与前端保持一致
     */
    private static final int DEFAULT_WITHDRAW_WINDOW_SECONDS = 120;

    /**
     * 撤回操作分布式锁的Redis key前缀
     */
    private static final String WITHDRAW_LOCK_KEY_PREFIX = "im:withdraw:lock:";

    /**
     * 撤回操作分布式锁过期时间（秒）
     */
    private static final long WITHDRAW_LOCK_EXPIRE_SECONDS = 10;

    /**
     * 按服务端消息 ID 查消息；查不到时按 clientMsgId 兜底解析。
     * <p>
     * 20261228 修复：客户端在发送接口回包前持有的是本地占位 ID（local_&lt;时间戳&gt;），
     * 发送时该占位 ID 已作为 client_msg_id 落库；此时用户点撤回传的是占位 ID，
     * 只按主键 id 查会误报「消息不存在」。这里兜底按 clientMsgId 找到真实消息，
     * 后续权限/时间窗/撤回均以真实 msgId 继续执行。
     */
    private Optional<ImMessage> findMessage(String msgId) {
        Optional<ImMessage> byId = messageRepository.findById(msgId);
        if (byId.isPresent() || msgId == null || msgId.isBlank()) {
            return byId;
        }
        Optional<ImMessage> byClient = messageRepository.findByClientMsgId(msgId);
        return byClient == null ? Optional.empty() : byClient;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean withdrawMessage(MessageWithdrawDTO withdrawDTO) {
        if (withdrawDTO == null || withdrawDTO.msgId() == null || withdrawDTO.userId() == null) {
            log.warn("[MessageWithdraw] 撤回参数不完整: msgId={}, userId={}", 
                    withdrawDTO != null ? withdrawDTO.msgId() : null, 
                    withdrawDTO != null ? withdrawDTO.userId() : null);
            return false;
        }

        String msgId = withdrawDTO.msgId();
        Long userId = withdrawDTO.userId();
        String lockKey = WITHDRAW_LOCK_KEY_PREFIX + msgId;

        try {
            // 获取分布式锁，防止并发撤回
            Boolean locked = stringRedisTemplate.opsForValue().setIfAbsent(
                lockKey, 
                String.valueOf(userId), 
                WITHDRAW_LOCK_EXPIRE_SECONDS, 
                TimeUnit.SECONDS
            );

            if (locked == null || !locked) {
                log.warn("[MessageWithdraw] 获取撤回锁失败，可能存在并发操作: msgId={}, userId={}", msgId, userId);
                return false;
            }

            // 检查是否可以撤回
            if (!canWithdraw(msgId, userId)) {
                log.warn("[MessageWithdraw] 消息无法撤回: msgId={}, userId={}", msgId, userId);
                return false;
            }

            // 查询消息
            Optional<ImMessage> messageOpt = findMessage(msgId);
            if (messageOpt.isEmpty()) {
                log.warn("[MessageWithdraw] 消息不存在: msgId={}", msgId);
                return false;
            }

            ImMessage message = messageOpt.get();
            // 入参可能是本地占位 clientMsgId，后续撤回/推送/日志统一使用服务端真实 msgId
            String canonicalMsgId = message.getMsgId();

            // 二次检查是否已被撤回（防止在获取锁期间被其他线程撤回）
            if (isWithdrawn(canonicalMsgId)) {
                log.warn("[MessageWithdraw] 消息已被撤回: msgId={}", canonicalMsgId);
                return false;
            }

            // 更新撤回状态
            message.setWithdrawTime(LocalDateTime.now());
            message.setWithdrawUserId(userId);
            message.setWithdrawReason(withdrawDTO.reason());
            message.withdraw();

            // 保存更新
            messageRepository.update(message);

            // 推送撤回通知（sessionId 用于群聊 to_user_id 缺失时兜底取群ID）
            pushWithdrawNotification(canonicalMsgId, userId, message.getToUserId(), message.getType(),
                withdrawDTO.reason(), message.getSessionId());

            log.info("[MessageWithdraw] 消息撤回成功: msgId={}, requestMsgId={}, userId={}, reason={}",
                    canonicalMsgId, msgId, userId, withdrawDTO.reason());
            return true;

        } catch (Exception e) {
            log.error("[MessageWithdraw] 消息撤回失败: msgId={}, userId={}, error={}", 
                    msgId, userId, e.getMessage(), e);
            return false;
        } finally {
            // 释放分布式锁
            try {
                stringRedisTemplate.delete(lockKey);
            } catch (Exception e) {
                log.error("[MessageWithdraw] 释放撤回锁失败: msgId={}, error={}", msgId, e.getMessage());
            }
        }
    }

    @Override
    public boolean canWithdraw(String msgId, Long userId) {
        if (msgId == null || msgId.isBlank() || userId == null) {
            return false;
        }

        // 检查权限
        if (!hasWithdrawPermission(msgId, userId)) {
            return false;
        }

        // 检查时间窗口
        if (!isWithinWithdrawWindow(msgId)) {
            return false;
        }

        // 检查是否已被撤回
        if (isWithdrawn(msgId)) {
            return false;
        }

        return true;
    }

    @Override
    public boolean isWithinWithdrawWindow(String msgId) {
        if (msgId == null || msgId.isBlank()) {
            return false;
        }

        try {
            Optional<ImMessage> messageOpt = findMessage(msgId);
            if (messageOpt.isEmpty()) {
                return false;
            }

            ImMessage message = messageOpt.get();
            LocalDateTime createTime = message.getCreateTime();
            if (createTime == null) {
                return false;
            }

            // 获取撤回时间窗口（秒）
            int withdrawWindow = getWithdrawWindow(msgId);
            if (withdrawWindow <= 0) {
                return false;
            }

            // 检查是否在时间窗口内
            LocalDateTime expireTime = createTime.plusSeconds(withdrawWindow);
            return LocalDateTime.now().isBefore(expireTime);

        } catch (Exception e) {
            log.error("[MessageWithdraw] 检查撤回时间窗口失败: msgId={}, error={}", msgId, e.getMessage(), e);
            return false;
        }
    }

    @Override
    public boolean hasWithdrawPermission(String msgId, Long userId) {
        if (msgId == null || msgId.isBlank() || userId == null) {
            return false;
        }

        try {
            Optional<ImMessage> messageOpt = findMessage(msgId);
            if (messageOpt.isEmpty()) {
                return false;
            }

            ImMessage message = messageOpt.get();
            String fromUserId = message.getFromUserId();

            // 检查是否为发送者
            if (fromUserId != null && fromUserId.equals(String.valueOf(userId))) {
                return true;
            }

            // 群消息允许群主/管理员撤回他人消息（对标企微口径）；
            // 私聊仍只有发送者可撤回。时间窗口不在此判，由调用方 canWithdrawInWindow 把关。
            if (message.getChatType() != null && message.getChatType() == 1) {
                String groupId = message.getToUserId() != null ? message.getToUserId() : message.getSessionId();
                return isGroupOwnerOrAdmin(groupId, String.valueOf(userId));
            }

            return false;

        } catch (Exception e) {
            log.error("[MessageWithdraw] 检查撤回权限失败: msgId={}, userId={}, error={}", 
                    msgId, userId, e.getMessage(), e);
            return false;
        }
    }

    /** 群主或管理员才有代撤回权限；非成员查不到成员记录，返回 false */
    private boolean isGroupOwnerOrAdmin(String groupId, String userId) {
        if (groupId == null || groupId.isBlank() || userId == null) {
            return false;
        }
        return groupMemberRepository.findByGroupIdAndUserId(groupId, userId)
                .map(member -> {
                    GroupPosition position = member.getPosition();
                    return position != null && (position.isOwner() || position.isAdmin());
                })
                .orElse(false);
    }

    @Override
    public int getWithdrawWindow(String msgId) {
        if (msgId == null || msgId.isBlank()) {
            return 0;
        }

        try {
            Optional<ImMessage> messageOpt = findMessage(msgId);
            if (messageOpt.isEmpty()) {
                return 0;
            }

            ImMessage message = messageOpt.get();
            // 使用消息中配置的撤回时限，默认2分钟（120秒），与前端保持一致
            return message.getRecallDays() != null ? message.getRecallDays() : DEFAULT_WITHDRAW_WINDOW_SECONDS;

        } catch (Exception e) {
            log.error("[MessageWithdraw] 获取撤回时间窗口失败: msgId={}, error={}", msgId, e.getMessage(), e);
            return 0;
        }
    }

    @Override
    public boolean isWithdrawn(String msgId) {
        if (msgId == null || msgId.isBlank()) {
            return false;
        }

        try {
            Optional<ImMessage> messageOpt = findMessage(msgId);
            if (messageOpt.isEmpty()) {
                return false;
            }

            ImMessage message = messageOpt.get();
            return message.getWithdrawTime() != null;

        } catch (Exception e) {
            log.error("[MessageWithdraw] 检查消息撤回状态失败: msgId={}, error={}", msgId, e.getMessage(), e);
            return false;
        }
    }

    /**
     * 推送撤回通知
     * <p>
     * 除了 PC 原生实时通道，额外桥接一份到移动端（appfa）通道，
     * 否则「PC 撤回、手机仍显示原文」只能靠人工刷新。
     *
     * @param sessionId 会话ID：群聊时等于群ID，用于 to_user_id 缺失时兜底取对端
     */
    private void pushWithdrawNotification(String msgId, Long userId, String toUserId, String messageType,
                                          String reason, String sessionId) {
        try {
            Map<String, Object> notification = Map.of(
                "type", "message_withdraw",
                "msgId", msgId,
                "userId", String.valueOf(userId),
                "reason", reason != null ? reason : "",
                "timestamp", System.currentTimeMillis()
            );

            // 判断是否为群聊消息
            boolean isGroupMessage = "group".equals(messageType) || "groupchat".equals(messageType);
            // 会话对端：群聊=群ID（原生与兼容层都写进 to_user_id，个别历史数据缺失时回退 session_id），
            // 私聊=接收者；撤回只允许发送者操作，故操作者永远是「发送方」，对端取 to_user_id 即可
            String peerId = isGroupMessage
                ? (toUserId != null && !toUserId.isBlank() ? toUserId : sessionId)
                : toUserId;

            // 移动端先推：与 PC 通道的推送相互独立，PC 侧异常不影响手机端就地撤回
            pushToAppfa(msgId, userId, peerId, isGroupMessage);

            if (isGroupMessage) {
                // 群聊：推送给所有群成员（包括发送方）
                pushToGroupMembers(peerId, notification);
            } else {
                // 单聊：推送给接收方 + 发信方其它端
                if (toUserId != null && !toUserId.isBlank()) {
                    boolean pushed = realtimePushService.pushToUser(toUserId, notification);
                    if (pushed) {
                        log.debug("[MessageWithdraw] 撤回通知推送成功: msgId={}, toUserId={}", msgId, toUserId);
                    } else {
                        log.warn("[MessageWithdraw] 撤回通知推送失败，用户离线: msgId={}, toUserId={}", msgId, toUserId);
                    }
                }
                String fromId = String.valueOf(userId);
                if (!fromId.equals(toUserId)) {
                    realtimePushService.pushToUser(fromId, notification);
                }
            }

        } catch (Exception e) {
            log.error("[MessageWithdraw] 推送撤回通知失败: msgId={}, error={}", msgId, e.getMessage(), e);
        }
    }

    /**
     * 撤回事件桥接到移动端（appfa）实时通道。
     * 移动端按 msgId 就地替换原消息，无需重新拉历史；离线用户由轮询/历史接口按 withdraw_time 兜底。
     */
    private void pushToAppfa(String msgId, Long userId, String peerId, boolean isGroupMessage) {
        try {
            ImAppfaPushPort appfaPushPort = appfaPushPortProvider.getIfAvailable();
            if (appfaPushPort == null) {
                return;
            }
            appfaPushPort.pushWithdraw(msgId, String.valueOf(userId), peerId,
                isGroupMessage ? "group" : "friend");
        } catch (Exception e) {
            log.warn("[MessageWithdraw] 撤回事件推送移动端失败（轮询兜底）: msgId={}, error={}", msgId, e.getMessage());
        }
    }

    /**
     * 推送通知给群成员
     */
    private void pushToGroupMembers(String groupId, Map<String, Object> notification) {
        try {
            List<ImGroupMember> members = groupMemberRepository.findByGroupId(groupId);
            if (members == null || members.isEmpty()) {
                log.warn("[MessageWithdraw] 群成员列表为空: groupId={}", groupId);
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

            log.info("[MessageWithdraw] 群聊撤回通知推送完成: groupId={}, total={}, success={}, fail={}", 
                    groupId, members.size(), successCount, failCount);

        } catch (Exception e) {
            log.error("[MessageWithdraw] 推送群聊撤回通知失败: groupId={}, error={}", groupId, e.getMessage(), e);
        }
    }
}
