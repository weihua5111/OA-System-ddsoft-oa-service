package org.flowengine.infrastructure.im.repository;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImSysMessage;
import org.flowengine.im.domain.repository.ImSysMessageRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * IM 系统消息仓储实现（内存存储）
 */
@Slf4j
@Repository
public class ImSysMessageRepositoryImpl implements ImSysMessageRepository {

    private final ConcurrentHashMap<String, ImSysMessage> storage = new ConcurrentHashMap<>();

    @Override
    public ImSysMessage save(ImSysMessage sysMessage) {
        storage.put(sysMessage.getMsgId(), sysMessage);
        log.debug("[SysMessage] 保存系统消息: msgId={}", sysMessage.getMsgId());
        return sysMessage;
    }

    @Override
    public Optional<ImSysMessage> findById(String msgId) {
        return Optional.ofNullable(storage.get(msgId));
    }

    @Override
    public List<ImSysMessage> findByToUserId(String toUserId) {
        return storage.values().stream()
                .filter(m -> toUserId.equals(m.getToUserId()))
                .collect(Collectors.toList());
    }

    @Override
    public long countUnreadByToUserId(String toUserId) {
        return storage.values().stream()
                .filter(m -> toUserId.equals(m.getToUserId()) && !m.isRead())
                .count();
    }

    @Override
    public void markAsRead(String msgId) {
        ImSysMessage msg = storage.get(msgId);
        if (msg != null) {
            msg.markAsRead();
            storage.put(msgId, msg);
            log.debug("[SysMessage] 标记消息已读: msgId={}", msgId);
        }
    }

    @Override
    public void markAllAsRead(String toUserId) {
        storage.values().stream()
                .filter(m -> toUserId.equals(m.getToUserId()) && !m.isRead())
                .forEach(ImSysMessage::markAsRead);
        log.debug("[SysMessage] 标记所有消息已读: toUserId={}", toUserId);
    }

    @Override
    public void delete(String msgId) {
        storage.remove(msgId);
        log.debug("[SysMessage] 删除消息: msgId={}", msgId);
    }
}
