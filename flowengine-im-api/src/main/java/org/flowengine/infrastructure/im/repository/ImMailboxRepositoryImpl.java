package org.flowengine.infrastructure.im.repository;

import org.flowengine.im.domain.model.entity.ImMailbox;
import org.flowengine.im.domain.repository.ImMailboxRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ImMailboxRepository in-memory implementation
 */
@org.springframework.stereotype.Repository
public class ImMailboxRepositoryImpl implements ImMailboxRepository {

    private final Map<Long, ImMailbox> store = new ConcurrentHashMap<>();

    @Override
    public Optional<ImMailbox> findById(String id) {
        try {
            Long key = Long.parseLong(id);
            return Optional.ofNullable(store.get(key));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<ImMailbox> findByMailId(String mailId) {
        return new ArrayList<>();
    }

    @Override
    public List<ImMailbox> findByUserId(Long userId) {
        return store.values().stream()
                .filter(m -> userId.equals(m.getUserId()))
                .toList();
    }

    @Override
    public List<ImMailbox> findByUserIdAndStatus(Long userId, Integer status) {
        return store.values().stream()
                .filter(m -> userId.equals(m.getUserId()) && m.getUnreadCount().equals(status))
                .toList();
    }

    @Override
    public ImMailbox save(ImMailbox mailbox) {
        if (mailbox.getId() == null) {
            mailbox.setId(System.currentTimeMillis());
        }
        store.put(mailbox.getId(), mailbox);
        return mailbox;
    }

    @Override
    public void deleteById(String id) {
        try {
            store.remove(Long.parseLong(id));
        } catch (NumberFormatException ignored) {
        }
    }

    @Override
    public void deleteByMailId(String mailId) {
    }
}
