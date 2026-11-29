package org.flowengine.appbusiness.persistence.oa.menu.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.oa.menu.aggregate.OaMenu;
import org.flowengine.domain.repository.oa.menu.OaMenuRepository;
import org.flowengine.appbusiness.persistence.oa.menu.converter.OaMenuConverter;
import org.flowengine.appbusiness.persistence.oa.menu.mapper.OaMenuMapper;
import org.flowengine.appbusiness.persistence.oa.menu.po.OaMenuPO;
import org.flowengine.domain.model.oa.menu.vo.MenuAccessLogVO;
import org.flowengine.domain.model.oa.menu.vo.MenuUseVO;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * OA菜单仓库实现
 * 已从 flowengine-application 迁移至 flowengine-business-infrastructure
 *
 * @author ChenWeihua
 */
@Slf4j
@Repository("businessOaMenuRepositoryImpl")
@RequiredArgsConstructor
public class OaMenuRepositoryImpl implements OaMenuRepository {

    private final OaMenuMapper menuMapper;
    private final OaMenuConverter menuConverter;

    @Override
    public Optional<OaMenu> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        OaMenuPO po = menuMapper.selectById(id);
        return Optional.ofNullable(po).map(menuConverter::toDomain);
    }

    @Override
    public List<OaMenu> findByParentId(Long parentId) {
        if (parentId == null) {
            return Collections.emptyList();
        }
        List<OaMenuPO> pos = menuMapper.selectByParentId(parentId);
        return menuConverter.toDomainList(pos);
    }

    @Override
    public List<OaMenu> findByMenuTypeId(Long menuTypeId) {
        if (menuTypeId == null) {
            return Collections.emptyList();
        }
        List<OaMenuPO> pos = menuMapper.selectByMenuTypeId(menuTypeId);
        return menuConverter.toDomainList(pos);
    }

    @Override
    public List<OaMenu> findByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        List<OaMenuPO> pos = menuMapper.selectByIds(ids);
        return menuConverter.toDomainList(pos);
    }

    @Override
    public List<OaMenu> findAll() {
        List<OaMenuPO> pos = menuMapper.selectList(null);
        return menuConverter.toDomainList(pos);
    }

    @Override
    public List<OaMenu> findByQuery(Object query) {
        return findAll();
    }

    @Override
    public List<OaMenu> findByTenantId(String tenantId) {
        return findAll();
    }

    @Override
    public long countByParentId(Long parentId) {
        if (parentId == null) {
            return 0;
        }
        return menuMapper.countByParentId(parentId);
    }

    @Override
    public long countByMenuTypeId(Long menuTypeId) {
        if (menuTypeId == null) {
            return 0;
        }
        return menuMapper.countByMenuTypeId(menuTypeId);
    }

    @Override
    public OaMenu save(OaMenu menu) {
        if (menu == null) {
            throw new IllegalArgumentException("菜单不能为空");
        }

        OaMenuPO po = menuConverter.toPo(menu);

        if (menu.getMenuId() == null) {
            menuMapper.insert(po);
            menu.setMenuId(po.getMenuId());
            log.debug("新增菜单: menuId={}, menuName={}", po.getMenuId(), po.getMenuName());
        } else {
            menuMapper.updateById(po);
            log.debug("更新菜单: menuId={}, menuName={}", po.getMenuId(), po.getMenuName());
        }

        return menu;
    }

    @Override
    public List<OaMenu> saveAll(List<OaMenu> menus) {
        if (menus == null || menus.isEmpty()) {
            return Collections.emptyList();
        }

        return menus.stream()
                .map(this::save)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteById(Long id) {
        if (id == null) {
            return;
        }
        menuMapper.deleteById(id);
        log.debug("删除菜单: menuId={}", id);
    }

    // ==================== 角色菜单管理 ====================

    @Override
    public List<Long> findMenuIdsByRoleId(Long roleId) {
        if (roleId == null) {
            return Collections.emptyList();
        }
        return menuMapper.selectMenuIdsByRoleId(roleId);
    }

    @Override
    public void saveRoleMenus(Long roleId, Long menuTypeId, List<Long> menuIds) {
        menuMapper.deleteRoleMenus(roleId, menuTypeId);
        if (menuIds != null && !menuIds.isEmpty()) {
            menuMapper.insertRoleMenus(roleId, menuTypeId, menuIds);
        }
        log.debug("保存角色菜单关联: roleId={}, menuTypeId={}, count={}", roleId, menuTypeId, menuIds != null ? menuIds.size() : 0);
    }

    // ==================== 菜单使用对象查询 ====================

    @Override
    public List<MenuUseVO> findMenuUseUsers(Long menuId) {
        return menuMapper.selectMenuUseUsers(menuId, 1);
    }

    @Override
    public List<MenuUseVO> findMenuUseDepts(Long menuId) {
        return menuMapper.selectMenuUseUsers(menuId, 2);
    }

    @Override
    public List<MenuUseVO> findMenuUseRoles(Long menuId) {
        return menuMapper.selectMenuUseUsers(menuId, 3);
    }

    @Override
    public void updateMenuUseUsers(Long menuId, Integer type, List<String> userIds) {
        menuMapper.deleteMenuUseUsers(menuId, type);
        if (userIds != null && !userIds.isEmpty()) {
            menuMapper.insertMenuUseUsers(menuId, type, userIds);
        }
        log.debug("更新菜单使用对象: menuId={}, type={}, count={}", menuId, type, userIds != null ? userIds.size() : 0);
    }

    // ==================== 用户菜单权限验证 ====================

    @Override
    public boolean checkUserMenuAccess(Long menuId, Long userId) {
        return menuMapper.countUserMenuAccess(menuId, userId) > 0;
    }

    // ==================== 菜单访问日志 ====================

    @Override
    public void saveAccessLog(MenuAccessLogVO dto) {
        menuMapper.insertAccessLog(dto);
        log.debug("保存菜单访问日志: menuId={}, userId={}", dto.menuId(), dto.userId());
    }
}

