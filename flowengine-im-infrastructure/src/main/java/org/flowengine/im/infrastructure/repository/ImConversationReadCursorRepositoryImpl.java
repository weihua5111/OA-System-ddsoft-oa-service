package org.flowengine.im.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImConversationReadCursor;
import org.flowengine.im.domain.repository.ImConversationReadCursorRepository;
import org.flowengine.im.infrastructure.mapper.ImConversationReadCursorMapper;
import org.flowengine.im.infrastructure.persistence.po.ImConversationReadCursorPO;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * 会话读游标仓储实现
 * 
 * @author ChenWeihua
 * @date 2026-09-12
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ImConversationReadCursorRepositoryImpl implements ImConversationReadCursorRepository {

    private final ImConversationReadCursorMapper mapper;

    @Override
    public Optional<ImConversationReadCursor> findByUserAndSession(Long userId, String sessionId) {
        ImConversationReadCursorPO po = mapper.selectByUserAndSession(userId, sessionId);
        return Optional.ofNullable(convertToDomain(po));
    }

    @Override
    public void updateCursor(Long userId, String sessionId, Long conversationSeq, String msgId) {
        int affected = mapper.updateCursor(userId, sessionId, conversationSeq, msgId);
        if (affected == 0) {
            // 游标不存在，创建新的
            ImConversationReadCursor cursor = new ImConversationReadCursor();
            cursor.setId(UUID.randomUUID().toString());
            cursor.setUserId(userId);
            cursor.setSessionId(sessionId);
            cursor.setConversationSeq(conversationSeq);
            cursor.setMsgId(msgId);
            create(cursor);
        }
    }

    @Override
    public ImConversationReadCursor create(ImConversationReadCursor cursor) {
        ImConversationReadCursorPO po = convertToPO(cursor);
        mapper.insert(po);
        return cursor;
    }

    @Override
    public long countUnreadMessages(Long userId, String sessionId) {
        return mapper.countUnreadMessages(userId, sessionId);
    }

    private ImConversationReadCursor convertToDomain(ImConversationReadCursorPO po) {
        if (po == null) return null;
        ImConversationReadCursor cursor = new ImConversationReadCursor();
        cursor.setId(po.getId());
        cursor.setUserId(po.getUserId());
        cursor.setSessionId(po.getSessionId());
        cursor.setConversationSeq(po.getConversationSeq());
        cursor.setMsgId(po.getMsgId());
        cursor.setLastReadTime(po.getLastReadTime());
        cursor.setCreateTime(po.getCreateTime());
        cursor.setUpdateTime(po.getUpdateTime());
        return cursor;
    }

    private ImConversationReadCursorPO convertToPO(ImConversationReadCursor cursor) {
        ImConversationReadCursorPO po = new ImConversationReadCursorPO();
        po.setId(cursor.getId());
        po.setUserId(cursor.getUserId());
        po.setSessionId(cursor.getSessionId());
        po.setConversationSeq(cursor.getConversationSeq());
        po.setMsgId(cursor.getMsgId());
        po.setLastReadTime(cursor.getLastReadTime());
        po.setCreateTime(cursor.getCreateTime());
        po.setUpdateTime(cursor.getUpdateTime());
        return po;
    }
}
