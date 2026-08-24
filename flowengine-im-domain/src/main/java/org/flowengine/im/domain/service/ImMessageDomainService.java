package org.flowengine.im.domain.service;

import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.domain.model.aggregate.ImChatSession;
import org.flowengine.im.domain.model.aggregate.ImGroup;

import java.util.List;
import java.util.Optional;

/**
 * IM消息领域服务接口
 * 定义消息相关的核心业务逻辑
 *
 * @author 陈伟华
 */
public interface ImMessageDomainService {

    ImMessage sendMessage(String fromId, String toUserId, String content,
                         String contentType, String type, int msgSourceType,
                         String operatorUserId, String replyCid, String replyContent);

    List<ImMessage> getChatHistory(String userId, String toUserId, String type,
                                  String beforeMsgId, int limit);

    void markAsRead(String userId, String fromUserId, String type);

    void withdrawMessage(String msgId, String operatorUserId);

    long getUnreadCount(String userId);

    List<ImMessage> getUnreadMessages(String userId);

    List<ImChatSession> getUserChatSessions(String userId);

    void pinSession(String userId, String toUserId, String type, boolean pin);

    Optional<ImChatSession> findOrCreateSession(String userId, String toUserId, String type);

    ImMessage getMessageById(String msgId);
}
