package org.flowengine.infrastructure.im.repository;

import org.flowengine.im.domain.model.entity.ImMailCompose;
import org.flowengine.im.domain.repository.ImMailComposeRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ImMailComposeRepository in-memory implementation
 */
@org.springframework.stereotype.Repository
public class ImMailComposeRepositoryImpl implements ImMailComposeRepository {

    private final Map<Long, ImMailCompose> store = new ConcurrentHashMap<>();

    @Override
    public Optional<ImMailCompose> findById(String id) {
        try {
            Long key = Long.parseLong(id);
            return Optional.ofNullable(store.get(key));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<ImMailCompose> findByUserId(Long userId) {
        return store.values().stream()
                .filter(m -> userId.equals(m.getUserId()))
                .toList();
    }

    @Override
    public List<ImMailCompose> findDraftByUserId(Long userId) {
        return store.values().stream()
                .filter(m -> userId.equals(m.getUserId()) && Boolean.TRUE.equals(m.getIsDraft()))
                .toList();
    }

    @Override
    public List<ImMailCompose> findSentByUserId(Long userId) {
        return store.values().stream()
                .filter(m -> userId.equals(m.getUserId()) && Boolean.FALSE.equals(m.getIsDraft()))
                .toList();
    }

    @Override
    public ImMailCompose save(ImMailCompose compose) {
        if (compose.getId() == null) {
            compose.setId(System.currentTimeMillis());
        }
        store.put(compose.getId(), compose);
        return compose;
    }

    @Override
    public void deleteById(String id) {
        try {
            store.remove(Long.parseLong(id));
        } catch (NumberFormatException ignored) {
        }
    }
}
