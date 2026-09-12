package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImConversationReadCursorService;
import org.flowengine.im.domain.model.aggregate.ImConversationReadCursor;
import org.flowengine.im.domain.repository.ImConversationReadCursorRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * 会话读游标应用服务实现
 * 
 * @author ChenWeihua
 * @date 2026-09-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImConversationReadCursorServiceImpl implements ImConversationReadCursorService {

    private final ImConversationReadCursorRepository cursorRepository;

    @Override
    public void updateReadCursor(Long userId, String sessionId, Long conversationSeq, String msgId) {
        log.debug("[ReadCursor] 更新读游标: userId={}, sessionId={}, conversationSeq={}, msgId={}", 
                 userId, sessionId, conversationSeq, msgId);
        cursorRepository.updateCursor(userId, sessionId, conversationSeq, msgId);
    }

    @Override
    public Optional<ImConversationReadCursor> getReadCursor(Long userId, String sessionId) {
        return cursorRepository.findByUserAndSession(userId, sessionId);
    }

    @Override
    public long getUnreadCount(Long userId, String sessionId) {
        return cursorRepository.countUnreadMessages(userId, sessionId);
    }

    @Override
    public void markMessageAsRead(Long userId, String sessionId, Long conversationSeq, String msgId) {
        log.debug("[ReadCursor] 标记消息已读: userId={}, sessionId={}, conversationSeq={}, msgId={}", 
                 userId, sessionId, conversationSeq, msgId);
        updateReadCursor(userId, sessionId, conversationSeq, msgId);
    }
}
