package org.flowengine.common.system.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.system.service.ISysMenuService;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 菜单权限Service实现（存根）
 *
 * <p>此类为 FlowEngine 系统的 Menu 服务桩实现，仅用于编译兼容性。
 * 实际的 Menu 服务由 flowengine-system 模块提供，本类不注册为 Spring Bean。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RequiredArgsConstructor
public class SysMenuServiceImpl implements ISysMenuService {

    @Override
    public Set<String> selectMenuPermsByUserId(Long userId) {
        return Set.of();
    }

    @Override
    public List<Map<String, Object>> selectMenuTreeList(Long userId) {
        return List.of();
    }

    @Override
    public List<Map<String, Object>> selectMenuList(Long userId) {
        return List.of();
    }

    @Override
    public Map<String, Object> selectMenuById(Long menuId) {
        return Map.of();
    }

    @Override
    public int insertMenu(Map<String, Object> menu) {
        return 0;
    }

    @Override
    public int updateMenu(Map<String, Object> menu) {
        return 0;
    }

    @Override
    public int deleteMenuById(Long menuId) {
        return 0;
    }
}
