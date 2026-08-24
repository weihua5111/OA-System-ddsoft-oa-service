package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.entity.SysRoleEntity;

import java.util.List;

/**
 * 系统角色Mapper接口
 */
@Mapper
public interface SysRoleMapper extends BaseMapper<SysRoleEntity> {

    /**
     * 根据角色名称查询
     */
    @Select("SELECT * FROM sys_role WHERE role_name = #{roleName} AND del_flag = '0' LIMIT 1")
    SysRoleEntity selectByRoleName(@Param("roleName") String roleName);

    /**
     * 根据角色Key查询
     */
    @Select("SELECT * FROM sys_role WHERE role_key = #{roleKey} AND del_flag = '0' LIMIT 1")
    SysRoleEntity selectByRoleKey(@Param("roleKey") String roleKey);

    /**
     * 查询所有可用角色
     */
    @Select("SELECT * FROM sys_role WHERE del_flag = '0' AND status = '0' ORDER BY role_sort")
    List<SysRoleEntity> selectAllNormalRoles();

    /**
     * 分页查询角色列表（避免注解式 @Select 中混入 XML <if> 标签被当作 SQL 发送）
     * 改用 XML 动态 SQL，详见 SysRoleMapper.xml
     */
    IPage<SysRoleEntity> selectRolePage(Page<SysRoleEntity> page, @Param("roleName") String roleName,
                                   @Param("roleKey") String roleKey,
                                   @Param("status") String status);

    /**
     * 查询用户拥有的角色
     */
    @Select("""
        SELECT r.* FROM sys_role r
        INNER JOIN sys_user_role ur ON r.role_id = ur.role_id
        WHERE ur.user_id = #{userId} AND r.del_flag = '0'
        ORDER BY r.role_sort
        """)
    List<SysRoleEntity> selectRolesByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID查询角色ID列表
     */
    @Select("SELECT role_id FROM sys_user_role WHERE user_id = #{userId}")
    List<Long> selectRoleIdsByUserId(@Param("userId") Long userId);

    /**
     * 批量插入用户角色关联（动态 SQL 改用 XML）
     */
    int insertUserRoles(@Param("userId") Long userId, @Param("roleIds") List<Long> roleIds);

    /**
     * 删除用户角色关联
     */
    @Update("DELETE FROM sys_user_role WHERE user_id = #{userId}")
    int deleteUserRoles(@Param("userId") Long userId);

    /**
     * 检查角色名称唯一性
     */
    @Select("SELECT COUNT(1) FROM sys_role WHERE role_name = #{roleName} AND del_flag = '0' AND role_id != #{excludeRoleId}")
    int checkRoleNameUnique(@Param("roleName") String roleName, @Param("excludeRoleId") Long excludeRoleId);

    /**
     * 检查角色Key唯一性
     */
    @Select("SELECT COUNT(1) FROM sys_role WHERE role_key = #{roleKey} AND del_flag = '0' AND role_id != #{excludeRoleId}")
    int checkRoleKeyUnique(@Param("roleKey") String roleKey, @Param("excludeRoleId") Long excludeRoleId);
}
