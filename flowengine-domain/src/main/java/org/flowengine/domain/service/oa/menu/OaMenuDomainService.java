package org.flowengine.domain.service.oa.menu;

import org.flowengine.domain.model.oa.menu.aggregate.OaMenu;
import org.flowengine.domain.model.oa.menu.aggregate.OaMenuType;
import org.flowengine.domain.repository.oa.menu.OaMenuRepository;
import org.flowengine.domain.repository.oa.menu.OaMenuTypeRepository;
import org.flowengine.domain.model.oa.menu.vo.MenuAccessLogVO;
import org.flowengine.domain.model.oa.menu.vo.MenuUseVO;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.logging.Logger;

/**
 * OA菜单领域服务
 *
 * @author ChenWeihua
 */
@Service
public class OaMenuDomainService {

    private static final Logger log = Logger.getLogger(OaMenuDomainService.class.getName());

    private final OaMenuRepository menuRepository;
    private final OaMenuTypeRepository menuTypeRepository;

    public OaMenuDomainService(OaMenuRepository menuRepository, OaMenuTypeRepository menuTypeRepository) {
        this.menuRepository = Objects.requireNonNull(menuRepository, "menuRepository不能为null");
        this.menuTypeRepository = Objects.requireNonNull(menuTypeRepository, "menuTypeRepository不能为null");
    }

    /**
     * 构建菜单树
     */
    public List<OaMenu> buildMenuTree(List<OaMenu> menus) {
        if (menus == null || menus.isEmpty()) {
            return Collections.emptyList();
        }

        // 构建ID到菜单的映射
        Map<Long, OaMenu> menusMap = menus.stream()
                .collect(java.util.stream.Collectors.toMap(OaMenu::getId, m -> m, (a, b) -> a));

        // 构建父ID到子菜单列表的映射
        Map<Long, List<OaMenu>> childrenMap = menus.stream()
                .filter(m -> m.getParentId() != null && m.getParentId() != 0)
                .collect(java.util.stream.Collectors.groupingBy(OaMenu::getParentId));

        // 递归填充子菜单对象列表
        java.util.function.BiConsumer<OaMenu, java.util.List<OaMenu>> populateRecursively = new java.util.function.BiConsumer<>() {
            @Override
            public void accept(OaMenu parent, java.util.List<OaMenu> children) {
                if (children == null || children.isEmpty()) {
                    return;
                }
                for (OaMenu child : children) {
                    java.util.List<OaMenu> grandChildren = childrenMap.get(child.getId());
                    if (grandChildren != null && !grandChildren.isEmpty()) {
                        child.setChildren(grandChildren);
                        child.setChildIds(grandChildren.stream().map(OaMenu::getId).collect(java.util.stream.Collectors.toList()));
                        accept(child, grandChildren);
                    }
                }
            }
        };

        // 构建根菜单树，递归填充子菜单对象
        java.util.List<OaMenu> result = menus.stream()
                .filter(m -> m.getParentId() == null || m.getParentId() == 0)
                .map(menu -> {
                    java.util.List<OaMenu> childMenus = childrenMap.get(menu.getId());
                    if (childMenus != null && !childMenus.isEmpty()) {
                        java.util.List<Long> childIdList = childMenus.stream()
                                .map(OaMenu::getId)
                                .collect(java.util.stream.Collectors.toList());
                        menu.setChildIds(childIdList);
                        menu.setChildren(childMenus);
                        populateRecursively.accept(menu, childMenus);
                    }
                    return menu;
                })
                .sorted(Comparator.comparing(OaMenu::getSort))
                .collect(java.util.stream.Collectors.toList());

        // 对子菜单也排序
        java.util.function.Consumer<OaMenu> sortChildrenRecursively = new java.util.function.Consumer<>() {
            @Override
            public void accept(OaMenu menu) {
                if (menu.getChildren() != null && !menu.getChildren().isEmpty()) {
                    menu.getChildren().sort(Comparator.comparing(OaMenu::getSort));
                    for (OaMenu child : menu.getChildren()) {
                        accept(child);
                    }
                }
            }
        };
        result.forEach(sortChildrenRecursively);

        return result;
    }

    /**
     * 根据菜单类型构建菜单树
     */
    public List<OaMenu> buildMenuTreeByType(Long menuTypeId) {
        List<OaMenu> menus = menuRepository.findByMenuTypeId(menuTypeId);
        return buildMenuTree(menus);
    }

    /**
     * 查询用户可见的菜单树
     */
    public List<OaMenu> buildVisibleMenuTree(Long menuTypeId) {
        List<OaMenu> allMenus = menuRepository.findByMenuTypeId(menuTypeId);
        List<OaMenu> visibleMenus = allMenus.stream()
                .filter(OaMenu::getIsShow)
                .collect(Collectors.toList());
        return buildMenuTree(visibleMenus);
    }

    /**
     * 更新父级ID路径
     */
    public String buildParentIds(Long parentId, String parentIds) {
        if (parentId == null || parentId == 0) {
            return "0";
        }
        OaMenu parent = menuRepository.findById(parentId).orElse(null);
        if (parent == null) {
            return "0";
        }
        return parent.getParentIds() + parentId + ",";
    }

    /**
     * 检查菜单是否可删除
     */
    public boolean canDelete(Long menuId) {
        long childCount = menuRepository.countByParentId(menuId);
        return childCount == 0;
    }

    /**
     * 检查菜单类型是否可删除
     */
    public boolean canDeleteMenuType(Long typeId) {
        long menuCount = menuRepository.countByMenuTypeId(typeId);
        return menuCount == 0;
    }

    /**
     * 批量保存菜单
     */
    public List<OaMenu> batchSaveMenus(List<OaMenu> menus) {
        if (menus == null || menus.isEmpty()) {
            return Collections.emptyList();
        }
        return menuRepository.saveAll(menus);
    }

    /**
     * 获取菜单面包屑
     */
    public List<OaMenu> getMenuBreadcrumb(Long menuId) {
        List<OaMenu> breadcrumb = new ArrayList<>();
        Optional<OaMenu> current = menuRepository.findById(menuId);

        while (current.isPresent()) {
            OaMenu menu = current.get();
            breadcrumb.add(0, menu);
            if (menu.getParentId() != null && menu.getParentId() != 0) {
                current = menuRepository.findById(menu.getParentId());
            } else {
                break;
            }
        }

        return breadcrumb;
    }

    /**
     * 验证菜单密码（支持BCrypt等安全哈希验证）
     * @param passwordMatcher 密码匹配器，由调用方提供（如应用层注入PasswordEncoder）
     */
    public boolean verifyPassword(Long menuId, String inputPassword, Function<String, Boolean> passwordMatcher) {
        Optional<OaMenu> menuOpt = menuRepository.findById(menuId);
        if (menuOpt.isEmpty()) {
            return false;
        }

        OaMenu menu = menuOpt.get();
        if (!menu.requiresPasswordVerification()) {
            return true;
        }

        return menu.getVerifyPassword() != null && passwordMatcher.apply(menu.getVerifyPassword());
    }

    /**
     * 复制菜单类型
     */
    public OaMenuType copyMenuType(Long sourceTypeId, String newTypeName, String newTypeCode, String operator) {
        OaMenuType sourceType = menuTypeRepository.findById(sourceTypeId)
                .orElseThrow(() -> new IllegalArgumentException("菜单类型不存在"));

        log.fine(() -> String.format("开始复制菜单类型: sourceTypeId=%d, sourceTypeName=%s", sourceTypeId, sourceType.getTypeName()));

        List<OaMenu> sourceMenus = menuRepository.findByMenuTypeId(sourceTypeId);

        OaMenuType newType = new OaMenuType();
        newType.create(newTypeName, newTypeCode, operator);

        Map<Long, Long> idMapping = new HashMap<>();

        OaMenuType savedType = menuTypeRepository.save(newType);
        idMapping.put(sourceTypeId, savedType.getTypeId());

        List<OaMenu> newMenus = sourceMenus.stream()
                .map(menu -> {
                    OaMenu newMenu = new OaMenu();
                    newMenu.create(operator);
                    newMenu.setMenuTypeId(savedType.getTypeId());
                    newMenu.setMenuName(menu.getMenuName());
                    newMenu.setPath(menu.getPath());
                    newMenu.setComponent(menu.getComponent());
                    newMenu.setHref(menu.getHref());
                    newMenu.setIcon(menu.getIcon());
                    newMenu.setIsShow(menu.getIsShow());
                    newMenu.setPermission(menu.getPermission());
                    newMenu.setSort(menu.getSort());
                    newMenu.setMenuType(menu.getMenuType());
                    newMenu.setTarget(menu.getTarget());
                    newMenu.setRouteName(menu.getRouteName());
                    newMenu.setCacheRoute(menu.getCacheRoute());
                    newMenu.setMultiTab(menu.getMultiTab());
                    newMenu.setI18nKey(menu.getI18nKey());
                    newMenu.setVerifyType(menu.getVerifyType());
                    newMenu.setVerifyPassword(menu.getVerifyPassword());
                    newMenu.setBackgroundColor(menu.getBackgroundColor());
                    newMenu.setFontSize(menu.getFontSize());
                    newMenu.setExtData(menu.getExtData());
                    newMenu.setRemark(menu.getRemark());
                    return newMenu;
                })
                .collect(Collectors.toList());

        List<OaMenu> savedMenus = menuRepository.saveAll(newMenus);
        for (int i = 0; i < newMenus.size(); i++) {
            idMapping.put(sourceMenus.get(i).getId(), savedMenus.get(i).getId());
        }

        savedMenus.forEach(menu -> {
            String oldParentIds = menu.getParentIds();
            if (oldParentIds != null && !oldParentIds.isEmpty()) {
                String newParentIds = rebuildParentIds(oldParentIds, idMapping);
                menu.setParentIds(newParentIds);
                menuRepository.save(menu);
            }
        });

        log.info(() -> String.format("复制菜单类型完成: sourceTypeId=%d, newTypeId=%d, menuCount=%d",
                sourceTypeId, savedType.getTypeId(), savedMenus.size()));

        return savedType;
    }

    /**
     * 重建父级ID路径
     */
    private String rebuildParentIds(String oldParentIds, Map<Long, Long> idMapping) {
        if (oldParentIds == null || oldParentIds.isEmpty() || "0".equals(oldParentIds)) {
            return "0";
        }

        String[] ids = oldParentIds.split(",");
        StringBuilder newParentIds = new StringBuilder();

        for (String idStr : ids) {
            if (idStr.isEmpty() || "0".equals(idStr)) {
                continue;
            }
            try {
                Long oldId = Long.parseLong(idStr.trim());
                Long newId = idMapping.get(oldId);
                if (newId != null) {
                    newParentIds.append(newId).append(",");
                }
            } catch (NumberFormatException e) {
                // 忽略无效的ID
            }
        }

        return newParentIds.length() > 0 ? newParentIds.toString() : "0";
    }

    // ==================== 角色菜单管理 ====================

    /**
     * 获取角色已选中的菜单ID列表
     */
    public List<Long> getRoleMenuIds(Long roleId) {
        return menuRepository.findMenuIdsByRoleId(roleId);
    }

    /**
     * 保存角色菜单
     */
    public void saveRoleMenus(Long roleId, Long menuTypeId, List<Long> menuIds, String operator) {
        menuRepository.saveRoleMenus(roleId, menuTypeId, menuIds);
        log.info(() -> String.format("保存角色菜单成功: roleId=%d, menuTypeId=%d, count=%d",
                roleId, menuTypeId, menuIds != null ? menuIds.size() : 0));
    }

    // ==================== 菜单使用对象管理 ====================

    /**
     * 查询菜单可使用的对象（用户/部门/角色）
     * type: 1-用户 2-部门 3-角色
     */
    public List<MenuUseVO> listMenuUseUsers(Long menuId, Integer type) {
        List<MenuUseVO> result = new ArrayList<>();
        switch (type) {
            case 1 -> result.addAll(menuRepository.findMenuUseUsers(menuId));
            case 2 -> result.addAll(menuRepository.findMenuUseDepts(menuId));
            case 3 -> result.addAll(menuRepository.findMenuUseRoles(menuId));
            default -> throw new IllegalArgumentException("无效的类型: " + type);
        }
        return result;
    }

    /**
     * 更新菜单使用对象
     */
    public void updateMenuUseUsers(Long menuId, Integer type, List<String> userIds, String operator) {
        menuRepository.updateMenuUseUsers(menuId, type, userIds);
        log.info(() -> String.format("更新菜单使用对象成功: menuId=%d, type=%d, count=%d",
                menuId, type, userIds != null ? userIds.size() : 0));
    }

    // ==================== 用户菜单权限验证 ====================

    /**
     * 检查用户是否有菜单访问权限
     */
    public boolean checkUserMenuAccess(Long menuId, Long userId) {
        return menuRepository.checkUserMenuAccess(menuId, userId);
    }

    // ==================== 菜单访问日志 ====================

    /**
     * 保存菜单访问日志
     */
    public void saveAccessLog(MenuAccessLogVO dto) {
        menuRepository.saveAccessLog(dto);
        log.info(() -> String.format("保存菜单访问日志: menuId=%d, userId=%d, result=%s",
                dto.menuId(), dto.userId(), dto.accessResult()));
    }
}
