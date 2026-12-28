package org.flowengine.system.service;

import org.flowengine.system.menu.domain.SysMenuEntity;
import org.flowengine.system.menu.domain.SysMenuType;

import java.util.List;
import java.util.Map;

/**
 * 菜单管理 Action 端口（MENU-ADMIN / MENU-ADMIN-01）。
 *
 * <p>菜单类型（sys_menu_type / sys_menu_type_config）与菜单节点（sys_menu / sys_menu_extend）
 * 的读写统一经本端口：传统 Controller（/fe/sys/menu/**、/fe/sys/menu/type/**、
 * /fe/admin/sys/menu/**）与 AI Action Mesh（menu.* 9 个动作）共用同一实现，
 * 写操作在同一事务内追加 ai_outbox_event。</p>
 *
 * <p>实现位于装配层（flowengine-server），system 模块只依赖本端口，
 * 避免向事件/基础设施实现反向依赖。</p>
 */
public interface MenuAdminActionPort {

    // ==================== QUERY ====================

    /**
     * menu.type.list：菜单类型列表。
     * typeId 非空时按主键返回（0/1 条）；否则 enabledOnly=true 仅返回启用类型（status='1'），
     * enabledOnly=false 返回全部（含停用）。
     */
    List<SysMenuType> listMenuTypes(Long typeId, boolean enabledOnly);

    /** 默认菜单类型（is_default='1' 且 status='1'，按 order_num 取第一条）。 */
    SysMenuType getDefaultMenuType();

    /**
     * menu.node.list：按菜单套查询节点，返回兼容结构
     * {@code {menuType, menuList, bizContainerMenus}}（menuList 含蛇形原始列 + 驼峰别名 + ext_data 合并）。
     */
    Map<String, Object> queryMenuNodes(String type, String parentId, String isShow);

    /** 全部未删除菜单节点（del_flag='0'，按 sort 升序）。 */
    List<SysMenuEntity> listMenuNodes();

    /** 按父节点查询未删除菜单节点（按 sort 升序）。 */
    List<SysMenuEntity> listMenuNodesByParent(Long parentId);

    /** 按主键查询未删除菜单节点。 */
    SysMenuEntity getMenuNode(Long menuId);

    /** 菜单节点详情（兼容 /fe/sys/menu/getMenu 的字段别名 + sys_menu_extend/ext_data 回显）；不存在返回 null。 */
    Map<String, Object> getMenuNodeCompat(Long menuId);

    /** 全部菜单节点（兼容 /fe/sys/menu/getAllMenus 的字段别名映射）。 */
    List<Map<String, Object>> listAllMenuNodesCompat();

    // ==================== COMMAND ====================

    /**
     * menu.type.save：新增（无 id）或更新（有 id/typeId）菜单类型，同步 sys_menu_type_config。
     * 返回 {@code {success, id, typeId, name, created}}。
     */
    Map<String, Object> saveMenuType(Map<String, Object> params);

    /**
     * menu.type.delete：删除菜单类型（逻辑删除 del_flag='1'）。
     * 返回 {@code {success, deleted, typeId}}。
     */
    Map<String, Object> deleteMenuType(Long typeId);

    /**
     * menu.type.set-default：切换默认菜单类型（先清空全部 is_default，再置目标为 '1'）。
     * 返回 {@code {success, typeId, isDefault}}。
     */
    Map<String, Object> setDefaultMenuType(Long typeId);

    /**
     * menu.type.copy：复制菜单类型（含类型字段、该套下全部菜单节点及 sys_menu_extend）。
     * 返回 {@code {success, id, typeId, name, copiedMenus}}。
     */
    Map<String, Object> copyMenuType(Long sourceTypeId, String newName);

    /**
     * menu.node.save：新增或更新菜单节点（含 sys_menu_extend / ext_data 扩展字段）。
     * 返回 {@code {success, id, menuId, created, typeId, oldTypeId}}。
     */
    Map<String, Object> saveMenuNode(Map<String, Object> params);

    /**
     * menu.node.delete：逻辑删除菜单节点（del_flag='1'）。checkReferences=true 时校验
     * 子节点与角色引用并拒绝删除。返回 {@code {success, deleted, menuId, typeId}}。
     */
    Map<String, Object> deleteMenuNode(Long menuId, boolean checkReferences);

    /**
     * menu.node.sort：更新菜单节点排序。返回 {@code {success, menuId, sort, typeId}}。
     */
    Map<String, Object> sortMenuNode(Long menuId, Integer sortOrder);
}
