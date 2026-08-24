package org.flowengine.infrastructure.persistence.repository.oa.menu;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.oa.menu.aggregate.OaMenuType;
import org.flowengine.domain.repository.oa.menu.OaMenuTypeRepository;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * OA菜单类型仓储实现（内存实现）
 */
@Slf4j
@Repository
public class OaMenuTypeRepositoryImpl implements OaMenuTypeRepository {

    private final Map<Long, OaMenuType> typeStore = new ConcurrentHashMap<>();
    private Long defaultId = null;

    @Override
    public Optional<OaMenuType> findById(Long id) {
        return Optional.ofNullable(typeStore.get(id));
    }

    @Override
    public Optional<OaMenuType> findByTypeCode(String typeCode) {
        return typeStore.values().stream()
                .filter(t -> typeCode.equals(t.getTypeCode()))
                .findFirst();
    }

    @Override
    public List<OaMenuType> findAll() {
        return new ArrayList<>(typeStore.values());
    }

    @Override
    public Optional<OaMenuType> findDefault() {
        if (defaultId == null) return Optional.empty();
        return findById(defaultId);
    }

    @Override
    public OaMenuType save(OaMenuType menuType) {
        if (menuType.getId() == null) {
            log.warn("[OaMenuTypeRepository] save with null id");
            return menuType;
        }
        typeStore.put(menuType.getId(), menuType);
        if (Boolean.TRUE.equals(menuType.getIsDefault())) {
            defaultId = menuType.getId();
        }
        return menuType;
    }

    @Override
    public void deleteById(Long id) {
        typeStore.remove(id);
    }

    @Override
    public void clearAllDefault() {
        defaultId = null;
    }

    @Override
    public void setAsDefault(Long id) {
        defaultId = id;
    }
}
