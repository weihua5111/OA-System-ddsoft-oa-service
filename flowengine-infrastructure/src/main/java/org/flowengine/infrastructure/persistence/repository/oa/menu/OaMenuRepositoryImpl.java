package org.flowengine.infrastructure.persistence.repository.oa.menu;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.oa.menu.aggregate.OaMenu;
import org.flowengine.domain.model.oa.menu.vo.MenuAccessLogVO;
import org.flowengine.domain.model.oa.menu.vo.MenuUseVO;
import org.flowengine.domain.repository.oa.menu.OaMenuRepository;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * OA菜单仓储实现（内存实现）
 */
@Slf4j
@Repository
public class OaMenuRepositoryImpl implements OaMenuRepository {

    private final Map<Long, OaMenu> menuStore = new ConcurrentHashMap<>();

    @Override
    public Optional<OaMenu> findById(Long menuId) {
        return Optional.ofNullable(menuStore.get(menuId));
    }

    @Override
    public OaMenu save(OaMenu menu) {
        if (menu.getId() == null) {
            log.warn("[OaMenuRepository] save with null id, menu will not be persisted");
            return menu;
        }
        menuStore.put(menu.getId(), menu);
        return menu;
    }

    @Override
    public void deleteById(Long menuId) {
        menuStore.remove(menuId);
    }

    @Override
    public List<OaMenu> findByParentId(Long parentId) {
        return menuStore.values().stream()
                .filter(m -> Objects.equals(parentId, m.getParentId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<OaMenu> findByTenantId(String tenantId) {
        return menuStore.values().stream()
                .collect(Collectors.toList());
    }

    @Override
    public List<OaMenu> findByIds(List<Long> ids) {
        return ids.stream()
                .map(menuStore::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    @Override
    public List<OaMenu> findAll() {
        return new ArrayList<>(menuStore.values());
    }

    @Override
    public List<OaMenu> findByQuery(Object query) {
        return findAll();
    }

    @Override
    public List<OaMenu> findByMenuTypeId(Long menuTypeId) {
        return menuStore.values().stream()
                .filter(m -> Objects.equals(menuTypeId, m.getMenuTypeId()))
                .collect(Collectors.toList());
    }

    @Override
    public long countByMenuTypeId(Long menuTypeId) {
        return findByMenuTypeId(menuTypeId).size();
    }

    @Override
    public long countByParentId(Long parentId) {
        return findByParentId(parentId).size();
    }

    @Override
    public List<OaMenu> saveAll(List<OaMenu> menus) {
        menus.forEach(this::save);
        return menus;
    }

    @Override
    public List<Long> findMenuIdsByRoleId(Long roleId) {
        return Collections.emptyList();
    }

    @Override
    public void saveRoleMenus(Long roleId, Long menuTypeId, List<Long> menuIds) {
        log.info("[OaMenuRepository] saveRoleMenus: roleId={}, menuIds={}", roleId, menuIds);
    }

    @Override
    public List<MenuUseVO> findMenuUseUsers(Long menuId) {
        return Collections.emptyList();
    }

    @Override
    public List<MenuUseVO> findMenuUseDepts(Long menuId) {
        return Collections.emptyList();
    }

    @Override
    public List<MenuUseVO> findMenuUseRoles(Long menuId) {
        return Collections.emptyList();
    }

    @Override
    public void updateMenuUseUsers(Long menuId, Integer type, List<String> ids) {
        log.info("[OaMenuRepository] updateMenuUseUsers: menuId={}, type={}", menuId, type);
    }

    @Override
    public boolean checkUserMenuAccess(Long menuId, Long userId) {
        return true;
    }

    @Override
    public void saveAccessLog(MenuAccessLogVO dto) {
        log.debug("[OaMenuRepository] saveAccessLog: menuId={}", dto.menuId());
    }
}
