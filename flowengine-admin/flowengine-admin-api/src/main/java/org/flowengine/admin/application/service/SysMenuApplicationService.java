package org.flowengine.admin.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.dto.SysMenuSaveDTO;
import org.flowengine.admin.domain.entity.SysMenuEntity;
import org.flowengine.admin.infrastructure.mapper.SysMenuMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 系统菜单应用服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysMenuApplicationService {

    private final SysMenuMapper menuMapper;

    /**
     * 查询所有菜单（用于构建菜单树）
     */
    public List<SysMenuEntity> findAll() {
        return menuMapper.selectAllMenus();
    }

    /**
     * 查询菜单树
     */
    public List<SysMenuEntity> findTree() {
        List<SysMenuEntity> allMenus = menuMapper.selectAllMenus();
        return buildMenuTree(allMenus, 0L);
    }

    /**
     * 根据角色ID查询菜单
     */
    public List<SysMenuEntity> findByRoleId(Long roleId) {
        return menuMapper.selectMenusByRoleId(roleId);
    }

    /**
     * 根据用户ID查询菜单
     */
    public List<SysMenuEntity> findByUserId(Long userId) {
        return menuMapper.selectMenusByUserId(userId);
    }

    /**
     * 根据用户ID查询按钮权限列表
     */
    public List<String> findPermsByUserId(Long userId) {
        return menuMapper.selectPermsByUserId(userId);
    }

    /**
     * 根据ID查询菜单
     */
    public SysMenuEntity getById(Long menuId) {
        return menuMapper.selectById(menuId);
    }

    /**
     * 根据父ID查询子菜单
     */
    public List<SysMenuEntity> findByParentId(Long parentId) {
        return menuMapper.selectByParentId(parentId);
    }

    /**
     * 检查菜单名称是否唯一
     */
    public boolean checkMenuNameUnique(Long parentId, String menuName, Long excludeMenuId) {
        return menuMapper.checkMenuNameUnique(parentId, menuName, excludeMenuId) > 0;
    }

    /**
     * 检查权限标识是否唯一
     */
    public boolean checkPermsUnique(String perms, Long excludeMenuId) {
        return menuMapper.checkPermsUnique(perms, excludeMenuId) > 0;
    }

    /**
     * 创建菜单
     */
    @Transactional(rollbackFor = Exception.class)
    public SysMenuEntity create(SysMenuSaveDTO dto) {
        // 检查菜单名称唯一性
        if (menuMapper.checkMenuNameUnique(dto.getParentId() != null ? dto.getParentId() : 0L, 
                dto.getMenuName(), 0L) > 0) {
            throw new IllegalArgumentException("菜单名称已存在");
        }
        
        // 检查权限标识唯一性
        if (dto.getPerms() != null && !dto.getPerms().isEmpty()) {
            if (menuMapper.checkPermsUnique(dto.getPerms(), 0L) > 0) {
                throw new IllegalArgumentException("权限标识已存在");
            }
        }
        
        // 构建父级ids
        String parentIds = "0";
        if (dto.getParentId() != null && dto.getParentId() > 0) {
            SysMenuEntity parent = menuMapper.selectById(dto.getParentId());
            if (parent != null) {
                parentIds = parent.getParentIds() + "," + parent.getMenuId();
            }
        }
        
        SysMenuEntity menu = new SysMenuEntity();
        menu.setMenuId(System.currentTimeMillis());
        menu.setMenuName(dto.getMenuName());
        menu.setParentId(dto.getParentId() != null ? dto.getParentId() : 0L);
        menu.setParentIds(parentIds);
        // 20261015：菜单套归属。DTO 传了就落库；没传则从父菜单继承，
        // 保证 F 按钮节点与它挂靠的页面菜单处于同一套（否则前端按套过滤时看不到它）。
        Long typeId = dto.getType();
        if (typeId == null && dto.getParentId() != null && dto.getParentId() > 0) {
            SysMenuEntity parentMenu = menuMapper.selectById(dto.getParentId());
            if (parentMenu != null) {
                typeId = parentMenu.getTypeId();
            }
        }
        menu.setTypeId(typeId);
        menu.setSort(dto.getSort() != null ? dto.getSort() : 0);
        menu.setPath(dto.getPath());
        menu.setComponent(dto.getComponent());
        menu.setRouteName(dto.getRouteName());
        menu.setIsFrame(dto.getIsFrame() != null ? dto.getIsFrame() : "0");
        menu.setIsCache(dto.getIsCache() != null ? dto.getIsCache() : "0");
        menu.setMenuType(dto.getMenuType() != null ? dto.getMenuType() : "C");
        menu.setVisible(dto.getVisible() != null ? dto.getVisible() : "0");
        menu.setStatus(dto.getStatus() != null ? dto.getStatus() : "0");
        menu.setPerms(dto.getPerms());
        menu.setIcon(dto.getIcon() != null ? dto.getIcon() : "#");
        menu.setHref(dto.getHref());
        menu.setTarget(dto.getTarget());
        menu.setTopMenuId(dto.getTopMenuId());
        menu.setAppIcon(dto.getAppIcon());
        menu.setIsFolding(dto.getIsFolding());
        menu.setFoldingType(dto.getFoldingType());
        menu.setMenuAddress(dto.getMenuAddress());
        menu.setMenuCategory(dto.getMenuCategory());
        menu.setIsShow(parseIsShow(dto.getIsShow()));
        menu.setSelectedColor(dto.getSelectedColor());
        menu.setSelectedFontSize(dto.getSelectedFontSize());
        menu.setDelFlag("0");
        menu.setCreateBy("admin");
        menu.setCreateTime(LocalDateTime.now());
        menu.setRemark(dto.getRemark());
        
        menuMapper.insert(menu);
        
        log.info("创建菜单成功: menuId={}, menuName={}", menu.getMenuId(), menu.getMenuName());
        return menu;
    }

    /**
     * 更新菜单
     */
    @Transactional(rollbackFor = Exception.class)
    public SysMenuEntity update(Long menuId, SysMenuSaveDTO dto) {
        SysMenuEntity menu = menuMapper.selectById(menuId);
        if (menu == null) {
            throw new IllegalArgumentException("菜单不存在");
        }
        
        // 检查菜单名称唯一性
        if (menuMapper.checkMenuNameUnique(dto.getParentId() != null ? dto.getParentId() : 0L, 
                dto.getMenuName(), menuId) > 0) {
            throw new IllegalArgumentException("菜单名称已存在");
        }
        
        // 检查权限标识唯一性
        if (dto.getPerms() != null && !dto.getPerms().isEmpty()) {
            if (menuMapper.checkPermsUnique(dto.getPerms(), menuId) > 0) {
                throw new IllegalArgumentException("权限标识已存在");
            }
        }
        
        // 更新父级ids
        String parentIds = "0";
        if (dto.getParentId() != null && dto.getParentId() > 0) {
            SysMenuEntity parent = menuMapper.selectById(dto.getParentId());
            if (parent != null) {
                parentIds = parent.getParentIds() + "," + parent.getMenuId();
            }
        }
        
        menu.setMenuName(dto.getMenuName());
        menu.setParentId(dto.getParentId() != null ? dto.getParentId() : 0L);
        menu.setParentIds(parentIds);
        // 20261015：菜单套归属。显式传了用传入值，否则跟随父菜单；
        // 传 0/负值视为「显式清空」，与「字段未传(null)」区分开。
        if (dto.getType() != null) {
            menu.setTypeId(dto.getType() > 0 ? dto.getType() : null);
        } else if (dto.getParentId() != null && dto.getParentId() > 0) {
            SysMenuEntity parentMenu = menuMapper.selectById(dto.getParentId());
            if (parentMenu != null) {
                menu.setTypeId(parentMenu.getTypeId());
            }
        }
        if (dto.getSort() != null) {
            menu.setSort(dto.getSort());
        }
        menu.setPath(dto.getPath());
        menu.setComponent(dto.getComponent());
        menu.setRouteName(dto.getRouteName());
        if (dto.getIsFrame() != null) {
            menu.setIsFrame(dto.getIsFrame());
        }
        if (dto.getIsCache() != null) {
            menu.setIsCache(dto.getIsCache());
        }
        if (dto.getMenuType() != null) {
            menu.setMenuType(dto.getMenuType());
        }
        if (dto.getVisible() != null) {
            menu.setVisible(dto.getVisible());
        }
        if (dto.getStatus() != null) {
            menu.setStatus(dto.getStatus());
        }
        menu.setPerms(dto.getPerms());
        if (dto.getIcon() != null) {
            menu.setIcon(dto.getIcon());
        }
        menu.setHref(dto.getHref());
        menu.setTarget(dto.getTarget());
        menu.setTopMenuId(dto.getTopMenuId());
        menu.setAppIcon(dto.getAppIcon());
        menu.setIsFolding(dto.getIsFolding());
        menu.setFoldingType(dto.getFoldingType());
        menu.setMenuAddress(dto.getMenuAddress());
        menu.setMenuCategory(dto.getMenuCategory());
        menu.setIsShow(parseIsShow(dto.getIsShow()));
        menu.setSelectedColor(dto.getSelectedColor());
        menu.setSelectedFontSize(dto.getSelectedFontSize());
        menu.setUpdateBy("admin");
        menu.setUpdateTime(LocalDateTime.now());
        menu.setRemark(dto.getRemark());
        
        menuMapper.updateById(menu);
        
        log.info("更新菜单成功: menuId={}, menuName={}", menuId, menu.getMenuName());
        return menu;
    }

    /**
     * 删除菜单
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long menuId) {
        SysMenuEntity menu = menuMapper.selectById(menuId);
        if (menu == null) {
            throw new IllegalArgumentException("菜单不存在");
        }
        
        // 检查是否有子菜单
        if (menuMapper.hasChildByMenuId(menuId) > 0) {
            throw new IllegalArgumentException("存在子菜单，不能删除");
        }
        
        // 检查菜单是否被角色使用
        if (menuMapper.checkMenuExistRole(menuId) > 0) {
            throw new IllegalArgumentException("菜单已被角色使用，不能删除");
        }
        
        // 逻辑删除菜单
        menu.setDelFlag("1");
        menuMapper.updateById(menu);
        
        log.info("删除菜单成功: menuId={}", menuId);
    }

    /**
     * 构建菜单树
     */
    private List<SysMenuEntity> buildMenuTree(List<SysMenuEntity> allMenus, Long parentId) {
        List<SysMenuEntity> tree = new ArrayList<>();
        for (SysMenuEntity menu : allMenus) {
            if (menu.getParentId().equals(parentId)) {
                List<SysMenuEntity> children = buildMenuTree(allMenus, menu.getMenuId());
                menu.setChildren(children);
                menu.setHasChildren(!children.isEmpty());
                tree.add(menu);
            }
        }
        return tree;
    }

    // 20260519-陈伟华-菜单管理100%对齐：兼容isShow字段整数化，支持0/1与旧布尔语义
    private Integer parseIsShow(String isShow) {
        if (isShow == null || isShow.isBlank()) {
            return 1;
        }
        String normalized = isShow.trim();
        if ("1".equals(normalized) || "true".equalsIgnoreCase(normalized)) {
            return 1;
        }
        if ("0".equals(normalized) || "false".equalsIgnoreCase(normalized)) {
            return 0;
        }
        try {
            return Integer.parseInt(normalized);
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }
}
