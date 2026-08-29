package org.flowengine.common.system.service;

import java.util.List;
import java.util.Map;
import java.util.Set;

public interface ISysMenuService {

    /**
     * 根据用户ID查询菜单权限标识列表
     */
    Set<String> selectMenuPermsByUserId(Long userId);

    List<Map<String, Object>> selectMenuTreeList(Long userId);

    List<Map<String, Object>> selectMenuList(Long userId);

    Map<String, Object> selectMenuById(Long menuId);

    int insertMenu(Map<String, Object> menu);

    int updateMenu(Map<String, Object> menu);

    int deleteMenuById(Long menuId);
}
