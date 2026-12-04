package org.flowengine.im.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImChatSession;
import org.flowengine.im.domain.model.value.ChatType;
import org.flowengine.im.domain.repository.ImChatSessionRepository;
import org.flowengine.im.infrastructure.mapper.ImSessionMapper;
import org.flowengine.im.infrastructure.persistence.po.ImSessionPO;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * IM会话仓储实现（DDD Infrastructure 层）
 */
@Slf4j
@Primary
@Repository
@RequiredArgsConstructor
public class ImSessionRepositoryImpl implements ImChatSessionRepository {

    private final ImSessionMapper sessionMapper;

    private ImChatSession convertToDomain(ImSessionPO po) {
        if (po == null) return null;
        ImChatSession session = new ImChatSession();
        session.setId(po.getId());
        session.setOwnerId(po.getOwnerId());
        session.setSessionType(po.getSessionType());
        session.setSessionName(po.getSessionName());
        session.setAvatar(po.getAvatar());
        session.setUnreadCount(po.getUnreadCount());
        // @提及未读（会话列表「有人@我」），列默认 0
        session.setMentionUnread(po.getMentionUnread() != null ? po.getMentionUnread() : 0);
        session.setLastMessageId(po.getLastMessageId());
        session.setLastMessageContent(po.getLastMessageContent());
        session.setLastMessageType(po.getLastMessageType());
        session.setLastMessageTime(po.getLastMessageTime());
        session.setIsTop(po.getIsTop());
        session.setIsMuted(po.getIsMuted());
        session.setStatus(po.getStatus() != null ? Integer.parseInt(po.getStatus()) : 0);
        session.setRemark(po.getRemark());
        session.setDelFlag(po.getDelFlag());
        session.setCreateBy(po.getCreateBy());
        session.setCreateTime(po.getCreateTime());
        // PO的targetUserId和groupId映射到Domain的targetId和chatType
        if (po.getGroupId() != null && !po.getGroupId().isBlank()) {
            session.setChatType(1); // 群聊
            session.setSessionId(po.getGroupId());
            session.setTargetName(po.getSessionName());
            session.setTargetAvatar(po.getAvatar());
        } else if (po.getTargetUserId() != null) {
            session.setChatType(0); // 单聊
            session.setSessionId(po.getTargetUserId());
            session.setTargetName(po.getSessionName());
            session.setTargetAvatar(po.getAvatar());
        }
        return session;
    }

    private ImSessionPO convertToPO(ImChatSession session) {
        ImSessionPO po = new ImSessionPO();
        po.setId(session.getId());
        po.setOwnerId(session.getOwnerId());
        po.setSessionType(session.getSessionType());
        po.setSessionName(session.getSessionName());
        po.setAvatar(session.getAvatar());
        po.setUnreadCount(session.getUnreadCount());
        po.setLastMessageId(session.getLastMessageId());
        po.setLastMessageContent(session.getLastMessageContent());
        po.setLastMessageType(session.getLastMessageType());
        po.setLastMessageTime(session.getLastMessageTime());
        po.setIsTop(session.getIsTop());
        po.setIsMuted(session.getIsMuted());
        if (session.getStatus() != null) {
            po.setStatus(String.valueOf(session.getStatus()));
        }
        po.setRemark(session.getRemark());
        po.setDelFlag(session.getDelFlag());
        po.setCreateBy(session.getCreateBy());
        po.setCreateTime(session.getCreateTime());
        // Domain的targetId和chatType映射到PO的targetUserId和groupId
        if (session.getChatType() != null && session.getChatType() == 1) {
            po.setGroupId(session.getSessionId());
        } else {
            po.setTargetUserId(session.getSessionId());
        }
        // 刻意不回写 mentionUnread——save() 走 updateById，
        // PO 上留 null 让 MyBatis-Plus 跳过该列；若把聚合里的值写回，
        // 一次普通的会话保存就会把「有人@我」计数按旧值覆盖（自增语句被吃掉）。
        return po;
    }

    @Override
    public Optional<ImChatSession> findById(String id) {
        ImSessionPO po = sessionMapper.selectById(id);
        return Optional.ofNullable(convertToDomain(po));
    }

    @Override
    public Optional<ImChatSession> findByUserAndTarget(String userId, String toUserId, ChatType type) {
        // 使用原生 SQL 避免 PostgreSQL 类型不匹配问题
        ImSessionPO po;
        if (type != null && type.isGroup()) {
            po = sessionMapper.selectByOwnerAndTargetGroup(userId, toUserId);
        } else {
            po = sessionMapper.selectByOwnerAndTarget(userId, toUserId);
        }
        return Optional.ofNullable(convertToDomain(po));
    }

    @Override
    public List<ImChatSession> findByUserId(String userId) {
        return findByUserIdOrderByTopingTimeDesc(userId);
    }

    @Override
    public List<ImChatSession> findByUserIdOrderByTopingTimeDesc(String userId) {
        // 使用原生 SQL 避免 PostgreSQL 类型不匹配问题
        List<ImSessionPO> poList = sessionMapper.selectByOwnerId(userId);
        return poList.stream()
            .map(this::convertToDomain)
            .toList();
    }

    @Override
    public ImChatSession save(ImChatSession session) {
        ImSessionPO po = convertToPO(session);
        if (session.getId() == null) {
            sessionMapper.insert(po);
            session.setId(po.getId());
        } else {
            sessionMapper.updateById(po);
        }
        log.debug("会话已保存: id={}", session.getId());
        return session;
    }

    @Override
    public void deleteById(String id) {
        sessionMapper.deleteById(id);
        log.debug("会话已删除: id={}", id);
    }

    @Override
    public void deleteByUserAndTarget(String userId, String toUserId, ChatType type) {
        findByUserAndTarget(userId, toUserId, type).ifPresent(session -> deleteById(session.getId()));
    }

    @Override
    public void incrementUnread(String userId, String toUserId, ChatType type) {
        findByUserAndTarget(userId, toUserId, type).ifPresent(session -> {
            sessionMapper.incrementUnreadCount(session.getId());
            log.debug("会话未读数已递增: sessionId={}", session.getId());
        });
    }

    @Override
    public void clearUnread(String userId, String toUserId, ChatType type) {
        findByUserAndTarget(userId, toUserId, type).ifPresent(session -> {
            sessionMapper.resetUnreadCount(session.getId());
            log.debug("会话未读数已清零: sessionId={}", session.getId());
        });
    }

    /**
     * 20261204-chenweihua：把会话未读数覆写为指定值。
     * 可视即已读只把用户真正看到的消息置读，剩余未读由消息表统计得出后写回这里，
     * 避免「整体归零」把没看到的未读也一起抹掉。
     */
    @Override
    public void setUnread(String userId, String toUserId, ChatType type, int unreadCount) {
        findByUserAndTarget(userId, toUserId, type).ifPresent(session -> {
            sessionMapper.setUnreadCount(session.getId(), Math.max(0, unreadCount));
            log.debug("会话未读数已覆写: sessionId={}, unread={}", session.getId(), unreadCount);
        });
    }

    @Override
    public boolean markCleared(String userId, String toUserId, ChatType type) {
        Optional<ImChatSession> session = findByUserAndTarget(userId, toUserId, type);
        if (session.isEmpty()) {
            return false;
        }
        sessionMapper.markCleared(session.get().getId());
        log.info("[Session] 按用户清空聊天记录（盖水印）: ownerId={}, peer={}, type={}", userId, toUserId, type);
        return true;
    }

    @Override
    public List<ImChatSession> findUnreadSessions(String userId) {
        QueryWrapper<ImSessionPO> wrapper = new QueryWrapper<>();
        wrapper.eq("owner_id", userId);
        wrapper.eq("del_flag", "0");
        wrapper.orderByDesc("is_top");
        wrapper.orderByDesc("last_message_time");

        return sessionMapper.selectList(wrapper).stream()
            .map(this::convertToDomain)
            .filter(session -> session.getUnreadCount() != null && session.getUnreadCount() > 0)
            .toList();
    }
}
