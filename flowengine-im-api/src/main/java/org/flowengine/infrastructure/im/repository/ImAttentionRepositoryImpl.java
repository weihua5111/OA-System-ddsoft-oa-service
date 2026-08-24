package org.flowengine.infrastructure.im.repository;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImAttention;
import org.flowengine.im.domain.model.value.AttentionStatus;
import org.flowengine.im.domain.repository.ImAttentionRepository;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * IM 关注仓储实现（内存存储）
 */
@Slf4j
@Repository
public class ImAttentionRepositoryImpl implements ImAttentionRepository {

    private final ConcurrentHashMap<String, ImAttention> storage = new ConcurrentHashMap<>();

    @Override
    public ImAttention save(ImAttention attention) {
        storage.put(attention.getId(), attention);
        log.debug("[Attention] 保存关注关系: id={}", attention.getId());
        return attention;
    }

    @Override
    public Optional<ImAttention> findById(String id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public List<ImAttention> findByFromId(String fromId) {
        return storage.values().stream()
                .filter(a -> fromId.equals(a.getFromId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<ImAttention> findByToUserId(String toUserId) {
        return storage.values().stream()
                .filter(a -> toUserId.equals(a.getToUserId()))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<ImAttention> findByFromIdAndToUserId(String fromId, String toUserId) {
        return storage.values().stream()
                .filter(a -> fromId.equals(a.getFromId()) && toUserId.equals(a.getToUserId()))
                .findFirst();
    }

    @Override
    public void delete(String id) {
        storage.remove(id);
        log.debug("[Attention] 删除关注关系: id={}", id);
    }

    @Override
    public List<String> findMutualAttentionUserIds(String userId) {
        List<String> mutualIds = new ArrayList<>();
        for (ImAttention a : storage.values()) {
            if (userId.equals(a.getFromId())) {
                String targetId = a.getToUserId();
                boolean isMutual = storage.values().stream()
                        .anyMatch(b -> targetId.equals(b.getFromId()) && userId.equals(b.getToUserId()));
                if (isMutual) {
                    mutualIds.add(targetId);
                }
            }
        }
        return mutualIds;
    }

    @Override
    public boolean isAttention(String fromId, String toUserId) {
        return storage.values().stream()
                .anyMatch(a -> fromId.equals(a.getFromId()) && toUserId.equals(a.getToUserId())
                        && a.getStatus() == AttentionStatus.ATTENTION);
    }
}
