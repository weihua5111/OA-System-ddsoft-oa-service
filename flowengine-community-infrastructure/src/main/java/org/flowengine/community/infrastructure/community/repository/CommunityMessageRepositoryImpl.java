package org.flowengine.community.infrastructure.community.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.community.MessageRepository;
import org.flowengine.community.infrastructure.community.persistence.MessagePO;
import org.flowengine.community.infrastructure.community.mapper.MessageMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 消息仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository("communityMessageRepository")
@RequiredArgsConstructor
public class CommunityMessageRepositoryImpl implements MessageRepository {

    private final MessageMapper messageMapper;

    @Override
    public Optional<Map<String, Object>> findById(Long id) {
        MessagePO po = messageMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toMap);
    }

    @Override
    public Map<String, Object> save(Map<String, Object> message) {
        MessagePO po = toPO(message);
        if (po.getId() == null) {
            messageMapper.insert(po);
        } else {
            messageMapper.updateById(po);
        }
        return toMap(po);
    }

    @Override
    public List<Map<String, Object>> findReceivedMessages(String userId, int offset, int limit) {
        return messageMapper.selectReceivedMessages(userId, offset, limit);
    }

    @Override
    public List<Map<String, Object>> findSentMessages(String userId, int offset, int limit) {
        return messageMapper.selectSentMessages(userId, offset, limit);
    }

    @Override
    public List<Map<String, Object>> findConversationMessages(String fromUserId, String toUserId, int offset, int limit) {
        return messageMapper.selectConversationMessages(fromUserId, toUserId, offset, limit);
    }

    @Override
    public int countUnreadByUserId(String userId) {
        return messageMapper.selectUnreadCountByUserId(userId);
    }

    @Override
    public int markAsRead(Long id) {
        return messageMapper.markAsRead(id, LocalDateTime.now());
    }

    @Override
    public int markConversationAsRead(String fromUserId, String toUserId) {
        return messageMapper.markConversationAsRead(fromUserId, toUserId, LocalDateTime.now());
    }

    @Override
    public int deleteById(Long id) {
        return messageMapper.deleteById(id);
    }

    @Override
    public int recallMessage(Long id) {
        return messageMapper.recallMessage(id, LocalDateTime.now());
    }

    private Map<String, Object> toMap(MessagePO po) {
        return Map.ofEntries(
            Map.entry("id", po.getId() != null ? po.getId() : 0L),
            Map.entry("fromUserId", po.getFromUserId() != null ? po.getFromUserId() : ""),
            Map.entry("toUserId", po.getToUserId() != null ? po.getToUserId() : ""),
            Map.entry("content", po.getContent() != null ? po.getContent() : ""),
            Map.entry("isRead", po.getIsRead() != null ? po.getIsRead() : "0"),
            Map.entry("messageType", po.getMessageType() != null ? po.getMessageType() : ""),
            Map.entry("createTime", po.getCreateTime() != null ? po.getCreateTime() : LocalDateTime.now())
        );
    }

    private MessagePO toPO(Map<String, Object> message) {
        MessagePO po = new MessagePO();
        if (message.get("id") != null) {
            po.setId(Long.valueOf(String.valueOf(message.get("id"))));
        }
        po.setFromUserId(String.valueOf(message.get("fromUserId")));
        po.setToUserId(String.valueOf(message.get("toUserId")));
        po.setContent(String.valueOf(message.get("content")));
        po.setIsRead(String.valueOf(message.getOrDefault("isRead", "0")));
        po.setMessageType(String.valueOf(message.getOrDefault("messageType", "text")));
        return po;
    }
}
