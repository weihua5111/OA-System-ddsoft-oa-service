package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.admin.domain.entity.SysMenuEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 系统菜单Mapper接口
 *
 * @author ChenWeihua
 */
@Mapper
public interface SysMenuMapper extends BaseMapper<SysMenuEntity> {

    /**
     * 查询所有菜单
     */
    default List<SysMenuEntity> selectAllMenus() {
        return selectList(new LambdaQueryWrapper<SysMenuEntity>()
            .eq(SysMenuEntity::getDelFlag, "0")
            .orderByAsc(SysMenuEntity::getParentId)
            .orderByAsc(SysMenuEntity::getSort));
    }

    /**
     * 根据角色ID查询菜单ID列表
     */
    @Select("SELECT menu_id FROM sys_role_menu WHERE role_id = #{roleId}")
    List<Long> selectMenuIdsByRoleId(@Param("roleId") Long roleId);

    /**
     * 根据角色ID查询菜单
     */
    default List<SysMenuEntity> selectMenusByRoleId(Long roleId) {
        List<Long> menuIds = selectMenuIdsByRoleId(roleId);
        if (menuIds == null || menuIds.isEmpty()) {
            return List.of();
        }
        return selectList(new LambdaQueryWrapper<SysMenuEntity>()
            .in(SysMenuEntity::getMenuId, menuIds)
            .eq(SysMenuEntity::getDelFlag, "0")
            .orderByAsc(SysMenuEntity::getSort));
    }

    /**
     * 根据用户ID查询菜单ID列表
     */
    @Select("""
        SELECT DISTINCT rm.menu_id FROM sys_user_role ur
        INNER JOIN sys_role_menu rm ON ur.role_id = rm.role_id
        INNER JOIN sys_role r ON ur.role_id = r.role_id
        WHERE ur.user_id = #{userId} AND r.status = '0'
        """)
    List<Long> selectMenuIdsByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID查询菜单
     */
    default List<SysMenuEntity> selectMenusByUserId(Long userId) {
        List<Long> menuIds = selectMenuIdsByUserId(userId);
        if (menuIds == null || menuIds.isEmpty()) {
            return List.of();
        }
        return selectList(new LambdaQueryWrapper<SysMenuEntity>()
            .in(SysMenuEntity::getMenuId, menuIds)
            .eq(SysMenuEntity::getDelFlag, "0")
            .orderByAsc(SysMenuEntity::getSort));
    }

    /**
     * 根据用户ID查询权限标识
     */
    @Select("""
        SELECT DISTINCT m.perms FROM sys_user_role ur
        INNER JOIN sys_role_menu rm ON ur.role_id = rm.role_id
        INNER JOIN sys_menu m ON rm.menu_id = m.menu_id
        INNER JOIN sys_role r ON ur.role_id = r.role_id
        WHERE ur.user_id = #{userId} AND r.status = '0'
          AND m.perms IS NOT NULL AND m.perms != '' AND m.del_flag = '0'
        """)
    List<String> selectPermsByUserId(@Param("userId") Long userId);

    /**
     * 根据父菜单ID查询子菜单
     */
    default List<SysMenuEntity> selectByParentId(Long parentId) {
        return selectList(new LambdaQueryWrapper<SysMenuEntity>()
            .eq(SysMenuEntity::getParentId, parentId)
            .eq(SysMenuEntity::getDelFlag, "0")
            .orderByAsc(SysMenuEntity::getSort));
    }

    /**
     * 检查菜单名称唯一性（排除自身）
     */
    @Select("SELECT COUNT(1) FROM sys_menu WHERE parent_id = #{parentId} AND menu_name = #{menuName} AND del_flag = '0' AND menu_id != #{excludeMenuId}")
    int checkMenuNameUnique(@Param("parentId") Long parentId, @Param("menuName") String menuName, @Param("excludeMenuId") Long excludeMenuId);

    /**
     * 检查权限标识唯一性（排除自身）
     */
    @Select("SELECT COUNT(1) FROM sys_menu WHERE perms = #{perms} AND del_flag = '0' AND menu_id != #{excludeMenuId}")
    int checkPermsUnique(@Param("perms") String perms, @Param("excludeMenuId") Long excludeMenuId);

    /**
     * 检查是否有子菜单
     */
    @Select("SELECT COUNT(1) FROM sys_menu WHERE parent_id = #{menuId} AND del_flag = '0'")
    int hasChildByMenuId(@Param("menuId") Long menuId);

    /**
     * 检查菜单是否被角色使用
     */
    @Select("SELECT COUNT(1) FROM sys_role_menu WHERE menu_id = #{menuId}")
    int checkMenuExistRole(@Param("menuId") Long menuId);

    /**
     * 根据菜单类型ID查询菜单列表
     */
    default List<SysMenuEntity> selectByTypeId(Long typeId) {
        return selectList(new LambdaQueryWrapper<SysMenuEntity>()
            .eq(SysMenuEntity::getTypeId, typeId)
            .eq(SysMenuEntity::getDelFlag, "0")
            .orderByAsc(SysMenuEntity::getParentId)
            .orderByAsc(SysMenuEntity::getSort));
    }

    /**
     * 根据类型ID查询菜单列表
     */
    default List<SysMenuEntity> selectMenusByTypeId(Long typeId) {
        return selectByTypeId(typeId);
    }

    /**
     * 删除角色菜单关联
     */
    @Select("DELETE FROM sys_role_menu WHERE role_id = #{roleId}")
    int deleteRoleMenus(@Param("roleId") Long roleId);

    /**
     * 批量插入角色菜单关联
     */
    default int insertRoleMenus(Long roleId, List<Long> menuIds) {
        if (menuIds == null || menuIds.isEmpty()) {
            return 0;
        }
        deleteRoleMenus(roleId);
        for (Long menuId : menuIds) {
            org.apache.ibatis.jdbc.SQL sql = new org.apache.ibatis.jdbc.SQL();
            sql.INSERT_INTO("sys_role_menu");
            sql.VALUES("role_id", "#{roleId}");
            sql.VALUES("menu_id", "#{menuId}");
        }
        return 0;
    }
}
