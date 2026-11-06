package org.flowengine.application.im.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.infrastructure.mapper.ImSessionMapper;
import org.flowengine.im.infrastructure.persistence.po.ImSessionPO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;

/**
 * 20261027-chenweihua：IM 会话（im_session）写入器。
 * <p>
 * 从 {@code ImMessageApplicationServiceImpl} 原样搬出「私聊双方会话 upsert / 群成员会话未读落库」逻辑，
 * 目的只有一个：让原生发送链路与「appfa 跨端桥接」共用同一份会话维护代码，
 * 避免桥接消息只有 im_message 而没有 im_session，导致 PC 端会话列表看不到移动端发来的消息。
 * <p>
 * 行为与迁移前完全一致，未做任何规则调整。
 */
@Slf4j
@Service
public class ImChatSessionWriter {

    private final ImSessionMapper sessionMapper;
    private final ImGroupApplicationService groupApplicationService;
    private final Executor imPushExecutor;

    @Autowired
    public ImChatSessionWriter(
            ImSessionMapper sessionMapper,
            @Lazy ImGroupApplicationService groupApplicationService,
            @Qualifier("imPushExecutor") Executor imPushExecutor) {
        this.sessionMapper = sessionMapper;
        this.groupApplicationService = groupApplicationService;
        this.imPushExecutor = imPushExecutor;
    }

    /**
     * 维护一次发送涉及的会话行：发送方会话刷新（不加未读），私聊时同时维护接收方会话并 +1 未读。
     * 群成员未读在事务提交后由 {@link #touchGroupMembersAsync} 异步补，避免大群阻塞发信。
     */
    public void writeSenderAndReceiver(Long userId, String toUserId, String type, ImMessage message) {
        try {
            String ownerIdStr = String.valueOf(userId);
            String chatType = normalizeChatType(type);
            // 发送方：更新 lastMessage，未读不加
            upsertSessionSide(ownerIdStr, userId, toUserId, chatType, message, false);

            // 私聊同时维护接收方会话，并增加未读；自聊(from==to)不再二次加未读
            if (!"group".equals(chatType) && toUserId != null && !toUserId.isBlank()
                    && !toUserId.equals(ownerIdStr)) {
                Long peerOwnerId = parseLongSafe(toUserId);
                upsertSessionSide(toUserId, peerOwnerId, ownerIdStr, chatType, message, true);
            }
        } catch (Exception e) {
            log.error("[Session] 创建/更新会话失败: userId={}, toUserId={}, error={}",
                    userId, toUserId, e.getMessage(), e);
        }
    }

    /** 群成员会话未读落库异步入口：除发信方外，批量 upsert 群会话并 +1 unread。 */
    public void touchGroupMembersAsync(String groupId, String fromUserId, ImMessage message) {
        imPushExecutor.execute(() -> touchGroupMemberSessions(groupId, fromUserId, message));
    }

    /**
     * 群成员会话未读落库：除发信方外，批量 upsert 群会话并 +1 unread。
     * 用 resolveMemberIds（无鉴权+缓存）+ 批量查/更，避免 N+1 与异步线程无登录态。
     */
    private void touchGroupMemberSessions(String groupId, String fromUserId, ImMessage message) {
        try {
            List<String> memberIds = groupApplicationService.resolveMemberIds(groupId);
            if (memberIds == null || memberIds.isEmpty()) {
                log.warn("[Session] 群成员为空，跳过未读落库: groupId={}, msgId={}",
                        groupId, message.getMsgId());
                return;
            }

            List<String> targets = memberIds.stream()
                    .filter(id -> id != null && !id.isBlank() && !id.equals(fromUserId))
                    .distinct()
                    .toList();
            if (targets.isEmpty()) {
                return;
            }

            String lastMsgType = message.getContentType() != null
                    ? String.valueOf(message.getContentType()) : "0";
            String lastContent = message.getContent();
            String lastMsgId = message.getId();

            // 20261106-chenweihua：@提及未读与会话未读同处维护，避免"会话行还没建 → 提及计数丢失"
            java.util.Set<String> mentionTargets = resolveMentionTargets(targets, message);

            // 一次查出已有群会话
            List<ImSessionPO> existing = sessionMapper.selectGroupSessionsByOwners(groupId, targets);
            Map<String, ImSessionPO> byOwner = new LinkedHashMap<>();
            if (existing != null) {
                for (ImSessionPO s : existing) {
                    if (s.getOwnerId() != null) {
                        byOwner.put(String.valueOf(s.getOwnerId()), s);
                    }
                }
            }

            List<String> existingIds = new ArrayList<>();
            List<String> existingMentionIds = new ArrayList<>();
            List<String> missingOwners = new ArrayList<>();
            for (String memberId : targets) {
                ImSessionPO s = byOwner.get(memberId);
                if (s != null && s.getId() != null) {
                    existingIds.add(s.getId());
                    if (mentionTargets.contains(memberId)) {
                        existingMentionIds.add(s.getId());
                    }
                } else {
                    missingOwners.add(memberId);
                }
            }

            if (!existingIds.isEmpty()) {
                sessionMapper.batchUpdateLastMessage(existingIds, lastMsgId, lastContent, lastMsgType);
                sessionMapper.batchIncrementUnreadCount(existingIds);
            }
            if (!existingMentionIds.isEmpty()) {
                sessionMapper.batchIncrementMentionUnread(existingMentionIds);
            }

            for (String memberId : missingOwners) {
                try {
                    upsertSessionSide(memberId, parseLongSafe(memberId), groupId, "group", message, true,
                            mentionTargets.contains(memberId));
                } catch (Exception ex) {
                    log.warn("[Session] 新建群成员会话失败: groupId={}, memberId={}, err={}",
                            groupId, memberId, ex.getMessage());
                }
            }

            log.info("[Session] 群成员未读批量落库完成: groupId={}, msgId={}, members={}, updated={}, created={}",
                    groupId, message.getMsgId(), targets.size(), existingIds.size(), missingOwners.size());
        } catch (Exception e) {
            log.error("[Session] 群成员未读落库异常: groupId={}, msgId={}, err={}",
                    groupId, message.getMsgId(), e.getMessage(), e);
        }
    }

    /** 单侧会话 upsert：存在则刷新最后一条消息（可选累未读），不存在则新建。 */
    private void upsertSessionSide(String ownerIdStr, Long ownerId, String peerOrGroupId,
                                   String chatType, ImMessage message, boolean incrementUnread) {
        upsertSessionSide(ownerIdStr, ownerId, peerOrGroupId, chatType, message, incrementUnread, false);
    }

    /**
     * 20261106-chenweihua：本条消息需要 +提及未读 的成员集合。
     * {@code atAll=true} → 除发信方外全员（调用方已剔除发信方）；否则取与成员集合的交集，
     * 非成员 ID 静默过滤（@候选本身就来自成员表，越界只可能来自脏客户端，不值得打断发送主链路）。
     */
    private java.util.Set<String> resolveMentionTargets(List<String> targets, ImMessage message) {
        if (message == null || targets == null || targets.isEmpty()) {
            return java.util.Set.of();
        }
        if (message.isAtAll()) {
            return new java.util.HashSet<>(targets);
        }
        List<String> atUserIds = message.getAtUserIds();
        if (atUserIds == null || atUserIds.isEmpty()) {
            return java.util.Set.of();
        }
        java.util.Set<String> targetSet = new java.util.HashSet<>(targets);
        return atUserIds.stream()
                .filter(id -> id != null && targetSet.contains(id.trim()))
                .map(String::trim)
                .collect(java.util.stream.Collectors.toSet());
    }

    private void upsertSessionSide(String ownerIdStr, Long ownerId, String peerOrGroupId,
                                   String chatType, ImMessage message, boolean incrementUnread,
                                   boolean incrementMention) {
        ImSessionPO existingSession = "group".equals(chatType)
                ? sessionMapper.selectByOwnerAndTargetGroup(ownerIdStr, peerOrGroupId)
                : sessionMapper.selectByOwnerAndTarget(ownerIdStr, peerOrGroupId);

        if (existingSession != null) {
            existingSession.setLastMessageId(message.getId());
            existingSession.setLastMessageContent(message.getContent());
            existingSession.setLastMessageType(message.getContentType() != null
                    ? String.valueOf(message.getContentType()) : "0");
            existingSession.setLastMessageTime(LocalDateTime.now());
            sessionMapper.updateById(existingSession);
            if (incrementUnread && existingSession.getId() != null) {
                sessionMapper.incrementUnreadCount(existingSession.getId());
            }
            // 20261106-chenweihua：提及未读走独立语句，不进 update 全字段更新，避免被清零
            if (incrementMention && existingSession.getId() != null) {
                sessionMapper.incrementMentionUnread(existingSession.getId());
            }
            log.debug("[Session] 更新会话: sessionId={}, unread+={}", existingSession.getId(), incrementUnread);
            return;
        }

        ImSessionPO newSession = new ImSessionPO();
        newSession.setId(UUID.randomUUID().toString().replace("-", ""));
        if (ownerId != null) {
            newSession.setOwnerId(ownerId);
        } else {
            // owner_id 列若为字符串兼容，仍尽量写数字；解析失败时用 0 占位并打日志
            Long parsed = parseLongSafe(ownerIdStr);
            newSession.setOwnerId(parsed != null ? parsed : 0L);
            if (parsed == null) {
                log.warn("[Session] ownerId 非数字，写入 0 占位: ownerIdStr={}", ownerIdStr);
            }
        }
        if ("group".equals(chatType)) {
            newSession.setGroupId(peerOrGroupId);
            newSession.setSessionName("群聊" + peerOrGroupId);
            newSession.setSessionType("group");
        } else {
            newSession.setTargetUserId(peerOrGroupId);
            newSession.setSessionName("用户" + peerOrGroupId);
            newSession.setSessionType("single");
        }
        newSession.setLastMessageId(message.getId());
        newSession.setLastMessageContent(message.getContent());
        newSession.setLastMessageType(message.getContentType() != null
                ? String.valueOf(message.getContentType()) : "0");
        newSession.setLastMessageTime(LocalDateTime.now());
        newSession.setUnreadCount(incrementUnread ? 1 : 0);
        newSession.setIsTop("0");
        newSession.setIsMuted("0");
        newSession.setStatus("0");
        newSession.setDelFlag("0");
        newSession.setCreateBy(ownerIdStr);
        newSession.setCreateTime(LocalDateTime.now());
        int rows = sessionMapper.insert(newSession);
        log.info("[Session] 创建会话: sessionId={}, owner={}, peer={}, unread={}, rows={}",
                newSession.getId(), ownerIdStr, peerOrGroupId, newSession.getUnreadCount(), rows);
        // 20261106-chenweihua：insert 语句不列 mention_unread（靠列默认 0），
        // 新建会话需要提及计数时用独立自增语句，避免其它 insert 调用方传 null 撞非空约束。
        if (incrementMention && newSession.getId() != null) {
            sessionMapper.incrementMentionUnread(newSession.getId());
        }
    }

    private Long parseLongSafe(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String normalizeChatType(String type) {
        return "group".equals(type) || "groupchat".equals(type) ? "group" : "friend";
    }
}
