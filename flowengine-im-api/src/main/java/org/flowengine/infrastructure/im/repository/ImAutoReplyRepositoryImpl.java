package org.flowengine.infrastructure.im.repository;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImAutoReplySetting;
import org.flowengine.im.domain.repository.ImAutoReplyRepository;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * ImAutoReplyRepository 实现（内存存储）
 */
@Slf4j
@Repository
public class ImAutoReplyRepositoryImpl implements ImAutoReplyRepository {

    private final ConcurrentHashMap<String, ImAutoReplySetting> storage = new ConcurrentHashMap<>();

    @Override
    public List<ImAutoReplySetting> findByCreatorAndIsOpen(String creator) {
        return storage.values().stream()
                .filter(s -> creator.equals(s.getCreateBy()) && s.getIsOpen() != null && s.getIsOpen() == 1)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<ImAutoReplySetting> findById(String id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public ImAutoReplySetting save(ImAutoReplySetting setting) {
        storage.put(setting.getId(), setting);
        log.debug("[AutoReply] 保存自动回复设置: id={}", setting.getId());
        return setting;
    }

    @Override
    public ImAutoReplySetting update(ImAutoReplySetting setting) {
        storage.put(setting.getId(), setting);
        return setting;
    }

    @Override
    public void deleteById(String id) {
        storage.remove(id);
    }
}
