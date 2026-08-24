package org.flowengine.domain.repository.oa.menu;

import org.flowengine.domain.model.oa.menu.aggregate.OaMenu;
import org.flowengine.domain.model.oa.menu.vo.MenuAccessLogVO;
import org.flowengine.domain.model.oa.menu.vo.MenuUseVO;

import java.util.List;
import java.util.Optional;

/**
 * OA菜单仓储接口
 * <p>
 * 定义在领域层，实现在基础设施层
 *
 * @author 陈伟华
 */
public interface OaMenuRepository {

    Optional<OaMenu> findById(Long menuId);

    OaMenu save(OaMenu menu);

    void deleteById(Long menuId);

    List<OaMenu> findByParentId(Long parentId);

    List<OaMenu> findByTenantId(String tenantId);

    List<OaMenu> findByIds(List<Long> ids);

    List<OaMenu> findAll();

    List<OaMenu> findByQuery(Object query);

    // ---- 按菜单类型查询 ----

    /**
     * 根据菜单类型ID查询菜单列表
     */
    List<OaMenu> findByMenuTypeId(Long menuTypeId);

    /**
     * 根据菜单类型ID统计菜单数量
     */
    long countByMenuTypeId(Long menuTypeId);

    // ---- 按父级查询 ----

    /**
     * 根据父级ID统计子菜单数量
     */
    long countByParentId(Long parentId);

    // ---- 批量操作 ----

    /**
     * 批量保存菜单
     */
    List<OaMenu> saveAll(List<OaMenu> menus);

    // ---- 角色菜单关联 ----

    /**
     * 根据角色ID查询已选中的菜单ID列表
     */
    List<Long> findMenuIdsByRoleId(Long roleId);

    /**
     * 保存角色菜单关联
     */
    void saveRoleMenus(Long roleId, Long menuTypeId, List<Long> menuIds);

    // ---- 菜单使用对象管理 ----

    /**
     * 查询菜单可使用的用户列表
     */
    List<MenuUseVO> findMenuUseUsers(Long menuId);

    /**
     * 查询菜单可使用的部门列表
     */
    List<MenuUseVO> findMenuUseDepts(Long menuId);

    /**
     * 查询菜单可使用的角色列表
     */
    List<MenuUseVO> findMenuUseRoles(Long menuId);

    /**
     * 更新菜单使用对象（用户/部门/角色）
     * @param menuId 菜单ID
     * @param type 1-用户 2-部门 3-角色
     * @param ids ID列表
     */
    void updateMenuUseUsers(Long menuId, Integer type, List<String> ids);

    // ---- 权限验证 ----

    /**
     * 检查用户是否有菜单访问权限
     */
    boolean checkUserMenuAccess(Long menuId, Long userId);

    // ---- 访问日志 ----

    /**
     * 保存菜单访问日志
     */
    void saveAccessLog(MenuAccessLogVO dto);
}
