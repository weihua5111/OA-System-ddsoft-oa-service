package org.flowengine.infrastructure.im.repository;

import org.flowengine.im.domain.model.aggregate.ImAssistantSetting;
import org.flowengine.im.domain.repository.ImAssistantRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ImAssistantRepository in-memory implementation
 */
@org.springframework.stereotype.Repository
public class ImAssistantRepositoryImpl implements ImAssistantRepository {

    private final Map<String, ImAssistantSetting> store = new ConcurrentHashMap<>();

    @Override
    public List<ImAssistantSetting> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public List<ImAssistantSetting> findByIsOpen() {
        return store.values().stream()
                .filter(s -> "1".equals(s.getIsOpenColumn()))
                .toList();
    }

    @Override
    public ImAssistantSetting findById(String id) {
        return store.get(id);
    }

    @Override
    public ImAssistantSetting save(ImAssistantSetting setting) {
        if (setting.getImAssistantSettingId() == null) {
            setting.setImAssistantSettingId(String.valueOf(System.currentTimeMillis()));
        }
        store.put(setting.getImAssistantSettingId(), setting);
        return setting;
    }

    @Override
    public ImAssistantSetting update(ImAssistantSetting setting) {
        store.put(setting.getImAssistantSettingId(), setting);
        return setting;
    }

    @Override
    public void deleteById(String id) {
        store.remove(id);
    }
}
