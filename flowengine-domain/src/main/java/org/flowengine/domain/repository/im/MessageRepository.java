package org.flowengine.domain.repository.im;

import org.flowengine.domain.model.im.aggregate.Message;
import org.flowengine.domain.model.im.aggregate.ChatSession;
import org.flowengine.domain.model.im.aggregate.Group;
import org.flowengine.domain.model.im.aggregate.GroupMember;
import org.flowengine.domain.model.im.value.ChatType;

import java.util.List;
import java.util.Optional;

/**
 * IM 消息仓储接口
 *
 * @author ChenWeihua
 */
public interface MessageRepository {

    Optional<Message> findById(String msgId);

    List<Message> findHistory(String fromUserId, String toUserId, ChatType type, String beforeMsgId, int limit);

    List<Message> findUnreadByUserId(String userId);

    Message save(Message message);

    void updateReadState(String toUserId, String fromId);

    void withdraw(String msgId);

    long countUnread(String userId);

    List<Message> findUnreadMessages(String userId);

    List<Message> findBySourceId(String sourceId, ChatType type);
}
