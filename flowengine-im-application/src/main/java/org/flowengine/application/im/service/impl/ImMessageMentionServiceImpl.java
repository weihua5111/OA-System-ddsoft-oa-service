package org.flowengine.application.im.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImGroupApplicationService;
import org.flowengine.application.im.service.ImMessageMentionService;
import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.infrastructure.mapper.ImMessageMentionMapper;
import org.flowengine.im.infrastructure.mapper.ImSessionMapper;
import org.flowengine.im.infrastructure.persistence.po.ImMessageMentionPO;
import org.flowengine.im.infrastructure.persistence.po.ImSessionPO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 20261106-chenweihua：IM 消息@提及应用服务实现。
 *
 * @author chenweihua
 */
@Slf4j
@Service
public class ImMessageMentionServiceImpl implements ImMessageMentionService {

    private static final String MENTION_TYPE_USER = "USER";
    private static final String MENTION_TYPE_ALL = "ALL";

    private final ImMessageMentionMapper mentionMapper;
    private final ImSessionMapper sessionMapper;
    private final ImGroupApplicationService groupApplicationService;

    @Autowired
    public ImMessageMentionServiceImpl(
            ImMessageMentionMapper mentionMapper,
            ImSessionMapper sessionMapper,
            @Lazy ImGroupApplicationService groupApplicationService) {
        this.mentionMapper = mentionMapper;
        this.sessionMapper = sessionMapper;
        this.groupApplicationService = groupApplicationService;
    }

    @Override
    public void resolveForSend(ImMessage message, String chatType, List<String> rawAtUserIds,
                               boolean rawAtAll, String fromUserId) {
        // 私聊忽略@字段：对端必然收到消息，落提及只会制造无意义的红点
        if (!"group".equals(chatType)) {
            message.setAtUserIds(null);
            message.setAtAll(false);
            return;
        }

        String groupId = message.getToUserId();
        if (!rawAtUserIds.isEmpty()) {
            Set<String> members = new LinkedHashSet<>(safeMemberIds(groupId));
            List<String> filtered = rawAtUserIds.stream()
                    .filter(id -> id != null && !id.isBlank())
                    .map(String::trim)
                    .filter(members::contains)
                    .distinct()
                    .toList();
            if (filtered.size() != rawAtUserIds.size()) {
                log.warn("[Mention] 提交的非群成员被@ID已过滤: groupId={}, msgId={}, raw={}",
                        groupId, message.getMsgId(), rawAtUserIds);
            }
            message.setAtUserIds(filtered);
        } else {
            message.setAtUserIds(List.of());
        }

        if (rawAtAll) {
            if (!groupApplicationService.canMentionAll(groupId, fromUserId)) {
                throw new IllegalStateException("仅群主或管理员可@所有人");
            }
            message.setAtAll(true);
            return;
        }
        message.setAtAll(false);
    }

    @Override
    public void persistMentions(ImMessage message, String chatType, String fromUserName) {
        if (!"group".equals(chatType)) {
            return;
        }
        boolean atAll = message.isAtAll();
        List<String> atUserIds = message.getAtUserIds() == null ? List.of() : message.getAtUserIds();
        if (!atAll && atUserIds.isEmpty()) {
            return;
        }

        String groupId = message.getToUserId();
        Long fromUserId = parseLongOrNull(message.getFromUserId());
        if (fromUserId == null) {
            // 外部字符串 ID 无法进 user_id(bigint) 列，落不了发起者就不落明细，
            // 避免半条提及数据；主链路（消息与会话未读）不受影响。
            log.warn("[Mention] 发送者 ID 非数字，跳过提及落库: groupId={}, fromUserId={}",
                    groupId, message.getFromUserId());
            return;
        }

        Set<String> targets = atAll
                ? new LinkedHashSet<>(safeMemberIds(groupId))
                : new LinkedHashSet<>(atUserIds);
        targets.remove(message.getFromUserId());
        if (targets.isEmpty()) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        String mentionType = atAll ? MENTION_TYPE_ALL : MENTION_TYPE_USER;
        List<ImMessageMentionPO> rows = new ArrayList<>(targets.size());
        for (String target : targets) {
            Long userId = parseLongOrNull(target);
            if (userId == null) {
                continue;
            }
            rows.add(ImMessageMentionPO.builder()
                    .id(UUID.randomUUID().toString().replace("-", ""))
                    .messageId(message.getId())
                    .sessionId(message.getSessionId())
                    .groupId(groupId)
                    .chatType("group")
                    .userId(userId)
                    .fromUserId(fromUserId)
                    .fromUserName(fromUserName)
                    .mentionType(mentionType)
                    .isRead("0")
                    .createTime(now)
                    .build());
        }
        if (rows.isEmpty()) {
            return;
        }
        int inserted = mentionMapper.batchInsert(rows);
        log.info("[Mention] 提及明细落库: groupId={}, msgId={}, targets={}, inserted={}, type={}",
                groupId, message.getMsgId(), rows.size(), inserted, mentionType);
    }

    @Override
    public void clearMentions(String userId, String mentionSessionId, String targetId, String chatType) {
        Long uid = parseLongOrNull(userId);
        if (uid == null || mentionSessionId == null || mentionSessionId.isBlank()) {
            return;
        }
        int marked = mentionMapper.markReadBySession(uid, mentionSessionId);
        ImSessionPO session = findOwnerSession(uid, targetId, chatType);
        if (session != null && session.getId() != null) {
            sessionMapper.resetMentionUnread(session.getId());
        }
        if (marked > 0) {
            log.info("[Mention] 提及未读清零: userId={}, sessionId={}, marked={}",
                    uid, mentionSessionId, marked);
        }
    }

    @Override
    public List<ImMessageMentionPO> queryMentions(String userId, boolean onlyUnread, int offset, int limit) {
        Long uid = parseLongOrNull(userId);
        if (uid == null) {
            return List.of();
        }
        return mentionMapper.selectByUser(uid, onlyUnread, Math.max(offset, 0), limit);
    }

    @Override
    public long countMentions(String userId, boolean onlyUnread) {
        Long uid = parseLongOrNull(userId);
        if (uid == null) {
            return 0L;
        }
        return mentionMapper.countByUser(uid, onlyUnread);
    }

    @Override
    public int removeMessageMentions(String messageId) {
        if (messageId == null || messageId.isBlank()) {
            return 0;
        }
        // 先记下「哪些人的哪个会话因此少了一条未读提及」，删完再重算，红点才不会只加不减
        List<ImMessageMentionPO> unreadTargets = mentionMapper.selectUnreadTargetsOfMessage(messageId);
        int removed = mentionMapper.softDeleteByMessage(messageId);
        for (ImMessageMentionPO target : unreadTargets) {
            refreshMentionUnread(target);
        }
        if (removed > 0) {
            log.info("[Mention] 消息删除后收口提及: messageId={}, removedRows={}, recalcedSessions={}",
                    messageId, removed, unreadTargets.size());
        }
        return removed;
    }

    /** 提及只存在于群聊（私聊在 resolveForSend 就被忽略），所以会话行固定按 owner + groupId 定位 */
    private void refreshMentionUnread(ImMessageMentionPO target) {
        if (target.getUserId() == null || target.getSessionId() == null || target.getGroupId() == null) {
            return;
        }
        int left = mentionMapper.countUnreadBySession(target.getUserId(), target.getSessionId());
        ImSessionPO session = findOwnerSession(target.getUserId(), target.getGroupId(), "group");
        if (session != null && session.getId() != null) {
            sessionMapper.setMentionUnread(session.getId(), left);
        }
    }

    private ImSessionPO findOwnerSession(Long ownerId, String targetId, String chatType) {
        String ownerIdStr = String.valueOf(ownerId);
        return "group".equals(chatType)
                ? sessionMapper.selectByOwnerAndTargetGroup(ownerIdStr, targetId)
                : sessionMapper.selectByOwnerAndTarget(ownerIdStr, targetId);
    }

    private List<String> safeMemberIds(String groupId) {
        try {
            List<String> memberIds = groupApplicationService.resolveMemberIds(groupId);
            return memberIds == null ? List.of() : memberIds;
        } catch (Exception e) {
            log.warn("[Mention] 群成员解析失败，按空成员集处理: groupId={}, err={}", groupId, e.getMessage());
            return List.of();
        }
    }

    private Long parseLongOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
