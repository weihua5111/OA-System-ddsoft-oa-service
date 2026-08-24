package org.flowengine.system.service;

import org.flowengine.system.domain.vo.SysMenuVo;
import java.util.List;

/**
 * 菜单权限服务接口
 *
 * @author 陈伟华
 * @note 20260410-新增：菜单服务接口
 */
public interface ISysMenuService {

    List<SysMenuVo> selectMenuTreeByUserId(Long userId);

    List<SysMenuVo> buildMenuTree(List<SysMenuVo> menus);

    List<Long> selectMenuListByRoleId(Long roleId);

    SysMenuVo selectMenuById(Long menuId);

    int insertMenu(SysMenuVo menu);

    int updateMenu(SysMenuVo menu);

    int deleteMenuById(Long menuId);

    /**
     * 根据用户ID查询权限
     *
     * @param userId 用户ID
     * @return 权限列表
     */
    java.util.Set<String> selectMenuPermsByUserId(Long userId);

    boolean hasChildByMenuId(Long menuId);

    boolean checkMenuExistRole(Long menuId);

    List<SysMenuVo> selectMenuTreeAll();
}
