package org.flowengine.appbusiness.persistence.oa.menu.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.appbusiness.persistence.oa.menu.po.OaMenuPO;
import org.flowengine.domain.model.oa.menu.vo.MenuUseVO;
import org.flowengine.domain.model.oa.menu.vo.MenuAccessLogVO;

import java.util.List;

import org.flowengine.domain.model.oa.menu.query.MenuQueryCriteria;

/**
 * OA菜单Mapper接口
 * 已从 flowengine-application 迁移至 flowengine-business-infrastructure
 *
 * @author ChenWeihua
 */
@Mapper
public interface OaMenuMapper extends BaseMapper<OaMenuPO> {

    /**
     * 根据查询条件动态查询菜单列表
     */
    List<OaMenuPO> selectByQuery(@Param("query") MenuQueryCriteria query);

    /**
     * 根据父ID查询子菜单
     */
    List<OaMenuPO> selectByParentId(@Param("parentId") Long parentId);

    /**
     * 根据菜单类型ID查询
     */
    List<OaMenuPO> selectByMenuTypeId(@Param("menuTypeId") Long menuTypeId);

    /**
     * 根据ID集合查询
     */
    List<OaMenuPO> selectByIds(@Param("ids") List<Long> ids);

    /**
     * 根据父ID统计子菜单数量
     */
    long countByParentId(@Param("parentId") Long parentId);

    /**
     * 根据菜单类型ID统计
     */
    long countByMenuTypeId(@Param("menuTypeId") Long menuTypeId);

    /**
     * 逻辑删除菜单
     */
    int deleteById(@Param("id") Long id);

    /**
     * 根据菜单类型ID删除所有关联菜单
     */
    int deleteByMenuTypeId(@Param("menuTypeId") Long menuTypeId);

    // ==================== 角色菜单管理 ====================

    /**
     * 查询角色已选中的菜单ID列表
     */
    @Select("SELECT menu_id FROM sys_role_menu WHERE role_id = #{roleId}")
    List<Long> selectMenuIdsByRoleId(@Param("roleId") Long roleId);

    /**
     * 删除角色菜单关联
     */
    @Delete("DELETE FROM sys_role_menu WHERE role_id = #{roleId} AND menu_type_id = #{menuTypeId}")
    int deleteRoleMenus(@Param("roleId") Long roleId, @Param("menuTypeId") Long menuTypeId);

    /**
     * 批量插入角色菜单关联
     */
    @Insert("<script>" +
            "INSERT INTO sys_role_menu (role_id, menu_id, menu_type_id) VALUES " +
            "<foreach item='menuId' collection='menuIds' separator=','>" +
            "(#{roleId}, #{menuId}, #{menuTypeId})" +
            "</foreach>" +
            "</script>")
    int insertRoleMenus(@Param("roleId") Long roleId,
                        @Param("menuTypeId") Long menuTypeId,
                        @Param("menuIds") List<Long> menuIds);

    // ==================== 菜单使用对象查询 ====================

    /**
     * 查询菜单使用对象（用户/部门/角色）
     * type: 1-用户 2-部门 3-角色
     */
    @Select("SELECT id, name, type, create_time as createTime " +
            "FROM sys_menu_use_user WHERE menu_id = #{menuId} AND type = #{type}")
    List<MenuUseVO> selectMenuUseUsers(@Param("menuId") Long menuId, @Param("type") Integer type);

    /**
     * 删除菜单使用对象
     */
    @Delete("DELETE FROM sys_menu_use_user WHERE menu_id = #{menuId} AND type = #{type}")
    int deleteMenuUseUsers(@Param("menuId") Long menuId, @Param("type") Integer type);

    /**
     * 批量插入菜单使用对象
     */
    @Insert("<script>" +
            "INSERT INTO sys_menu_use_user (id, menu_id, name, type, create_time) VALUES " +
            "<foreach item='userId' collection='userIds' separator=','>" +
            "(#{menuId}_#{type}_#{userId}, #{menuId}, #{userId}, #{type}, CURRENT_TIMESTAMP)" +
            "</foreach>" +
            "</script>")
    int insertMenuUseUsers(@Param("menuId") Long menuId,
                           @Param("type") Integer type,
                           @Param("userIds") List<String> userIds);

    // ==================== 用户菜单权限验证 ====================

    /**
     * 检查用户是否有菜单访问权限
     */
    @Select("SELECT COUNT(1) FROM sys_menu_use_user " +
            "WHERE menu_id = #{menuId} AND type = 1 AND id = #{userId}")
    long countUserMenuAccess(@Param("menuId") Long menuId, @Param("userId") Long userId);

    /**
     * 检查用户是否有菜单访问权限
     */
    default boolean checkUserMenuAccess(Long menuId, Long userId) {
        return countUserMenuAccess(menuId, userId) > 0;
    }

    // ==================== 菜单访问日志 ====================

    /**
     * 保存菜单访问日志
     */
    @Insert("INSERT INTO sys_menu_access_log " +
            "(menu_id, user_id, user_name, menu_type_id, menu_type_name, menu_name, menu_path, " +
            "access_type, ip, user_agent, access_result, fail_reason, create_time) " +
            "VALUES " +
            "(#{dto.menuId}, #{dto.userId}, #{dto.userName}, #{dto.menuTypeId}, #{dto.menuTypeName}, #{dto.menuName}, #{dto.menuPath}, " +
            "#{dto.accessType}, #{dto.ip}, #{dto.userAgent}, #{dto.accessResult}, #{dto.failReason}, CURRENT_TIMESTAMP)")
    int insertAccessLog(@Param("dto") MenuAccessLogVO dto);

    // ==================== 唯一性校验 ====================

    /**
     * 检查菜单名称是否唯一
     */
    @Select("SELECT COUNT(1) FROM oa_menu " +
            "WHERE parent_id = #{parentId} AND menu_name = #{menuName} " +
            "AND del_flag = '0' AND menu_id != COALESCE(#{excludeMenuId}, 0)")
    long countMenuNameUnique(@Param("parentId") Long parentId,
                            @Param("menuName") String menuName,
                            @Param("excludeMenuId") Long excludeMenuId);

    /**
     * 检查权限标识是否唯一
     */
    @Select("SELECT COUNT(1) FROM oa_menu " +
            "WHERE permission = #{perms} AND del_flag = '0' " +
            "AND menu_id != COALESCE(#{excludeMenuId}, 0)")
    long countPermsUnique(@Param("perms") String perms,
                          @Param("excludeMenuId") Long excludeMenuId);
}
