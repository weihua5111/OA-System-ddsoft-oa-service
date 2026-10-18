package org.flowengine.system.mapper;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.core.utils.StreamUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;
import org.flowengine.system.domain.SysMenu;
import org.flowengine.system.domain.vo.SysMenuVo;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 菜单表 数据层
 *
 * @author 陈伟华
 */
public interface SysMenuMapper extends BaseMapperPlus<SysMenu, SysMenuVo> {

    /**
     * 根据用户ID查询权限
     *
     * @param userId 用户ID
     * @return 权限列表
     */
    default Set<String> selectMenuPermsByUserId(Long userId) {
        List<String> list = this.selectObjs(
            new LambdaQueryWrapper<SysMenu>()
                .select(SysMenu::getPerms)
                .apply("menu_id in (select menu_id from sys_role_menu where role_id in (select sur.role_id from sys_user_role sur left join sys_role sr on sr.role_id = sur.role_id where sur.user_id = {0} and sr.status = '0'))", userId)
                .isNotNull(SysMenu::getPerms)
        );
        return new HashSet<>(StreamUtils.filter(list, StringUtils::isNotBlank));
    }

    /**
     * 根据角色ID查询权限
     *
     * @param roleId 角色ID
     * @return 权限列表
     */
    default Set<String> selectMenuPermsByRoleId(Long roleId) {
        List<String> list = this.selectObjs(
            new LambdaQueryWrapper<SysMenu>()
                .select(SysMenu::getPerms)
                .apply("menu_id in (select srm.menu_id from sys_role_menu srm left join sys_role sr on sr.role_id = srm.role_id where srm.role_id = {0} and sr.status = '0')", roleId)
                .isNotNull(SysMenu::getPerms)
        );
        return new HashSet<>(StreamUtils.filter(list, StringUtils::isNotBlank));
    }

    /**
     * 根据用户ID查询菜单（仅查询字段，去掉 inSql 嵌套子查询）
     *
     * @return 菜单列表
     */
    default List<SysMenu> selectMenuTreeAll() {
        LambdaQueryWrapper<SysMenu> lqw = new LambdaQueryWrapper<SysMenu>()
            .in(SysMenu::getMenuType, SystemConstants.TYPE_DIR, SystemConstants.TYPE_MENU)
            .eq(SysMenu::getStatus, SystemConstants.NORMAL)
            .orderByAsc(SysMenu::getParentId)
            .orderByAsc(SysMenu::getOrderNum);
        return this.selectList(lqw);
    }

    /**
     * 根据用户ID查询菜单（不走 inSql 嵌套，改为 exists 子查询，避免全量 menu_id 列表）
     */
    default List<SysMenu> selectMenuTreeByUserId(Long userId) {
        return this.selectList(new LambdaQueryWrapper<SysMenu>()
            .in(SysMenu::getMenuType, SystemConstants.TYPE_DIR, SystemConstants.TYPE_MENU)
            .eq(SysMenu::getStatus, SystemConstants.NORMAL)
            .and(ObjectUtil.isNotNull(userId), w -> w.exists(
                "select 1 from sys_role_menu srm " +
                "inner join sys_user_role sur on sur.role_id = srm.role_id " +
                "inner join sys_role sr on sr.role_id = srm.role_id " +
                "where sur.user_id = {0} and sr.status = '0' and srm.menu_id = sys_menu.menu_id",
                userId))
            .orderByAsc(SysMenu::getParentId)
            .orderByAsc(SysMenu::getOrderNum));
    }

    /**
     * 根据角色ID查询菜单树信息
     *
     * @param roleId            角色ID
     * @param menuCheckStrictly 菜单树选择项是否关联显示
     * @return 选中菜单列表
     */
    default List<Long> selectMenuListByRoleId(Long roleId, boolean menuCheckStrictly) {
        LambdaQueryWrapper<SysMenu> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(SysMenu::getMenuId)
            .apply("menu_id in (select srm.menu_id from sys_role_menu srm left join sys_role sr on sr.role_id = srm.role_id where srm.role_id = {0} and sr.status = '0')", roleId)
            .orderByAsc(SysMenu::getParentId)
            .orderByAsc(SysMenu::getOrderNum);
        if (menuCheckStrictly) {
            wrapper.apply("menu_id not in (select parent_id from sys_menu where menu_id in (select srm.menu_id from sys_role_menu srm left join sys_role sr on sr.role_id = srm.role_id where srm.role_id = {0} and sr.status = '0'))", roleId);
        }
        return this.selectObjs(wrapper);
    }

}
