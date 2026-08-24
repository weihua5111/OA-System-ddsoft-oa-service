package org.flowengine.infrastructure.im.repository;

import org.flowengine.im.domain.model.entity.ImMail;
import org.flowengine.im.domain.repository.ImMailRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ImMailRepository in-memory implementation
 */
@org.springframework.stereotype.Repository
public class ImMailRepositoryImpl implements ImMailRepository {

    private final Map<Long, ImMail> store = new ConcurrentHashMap<>();

    @Override
    public Optional<ImMail> findById(String id) {
        try {
            Long key = Long.parseLong(id);
            return Optional.ofNullable(store.get(key));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<ImMail> findByUserId(Long userId) {
        return store.values().stream()
                .filter(m -> userId.equals(m.getMailboxId()))
                .toList();
    }

    @Override
    public List<ImMail> findByStatus(Long userId, Integer status) {
        Boolean isRead = status == 1;
        return store.values().stream()
                .filter(m -> userId.equals(m.getMailboxId()) && isRead.equals(m.getIsRead()))
                .toList();
    }

    @Override
    public long countUnread(Long userId) {
        return store.values().stream()
                .filter(m -> userId.equals(m.getMailboxId()) && Boolean.FALSE.equals(m.getIsRead()))
                .count();
    }

    @Override
    public ImMail save(ImMail mail) {
        if (mail.getId() == null) {
            mail.setId(System.currentTimeMillis());
        }
        store.put(mail.getId(), mail);
        return mail;
    }

    @Override
    public void deleteById(String id) {
        try {
            store.remove(Long.parseLong(id));
        } catch (NumberFormatException ignored) {
        }
    }
}
