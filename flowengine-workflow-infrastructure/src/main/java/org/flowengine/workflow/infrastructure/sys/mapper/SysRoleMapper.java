package org.flowengine.workflow.infrastructure.sys.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.sys.persistence.SysRolePO;

import java.util.List;

/**
 * 系统角色查询
 *
 * 开发时间：2026-09-11
 * 作者：chenweihua
 */
@Mapper
public interface SysRoleMapper extends BaseMapper<SysRolePO> {

    @Select("SELECT u.user_id FROM sys_user u "
            + "INNER JOIN sys_user_role ur ON u.user_id = ur.user_id "
            + "WHERE ur.role_id = #{roleId} AND (u.del_flag = '0' OR u.del_flag IS NULL)")
    List<SysRolePO> selectUserIdsByRoleId(@Param("roleId") Long roleId);

    /** 查询用户角色ID列表，供流程发起权限匹配 */
    @Select("SELECT role_id FROM sys_user_role WHERE user_id = #{userId}")
    List<Long> selectRoleIdsByUserId(@Param("userId") Long userId);

    /**
     * 20261121-chenweihua：查询用户角色名称列表（工作名称表达式 {R} 占位符求值用）。
     * 过滤已删除角色，口径与 selectUserIdsByRoleId 的 del_flag 判断一致。
     */
    @Select("SELECT r.role_name FROM sys_role r "
            + "INNER JOIN sys_user_role ur ON r.role_id = ur.role_id "
            + "WHERE ur.user_id = #{userId} AND (r.del_flag = '0' OR r.del_flag IS NULL)")
    List<String> selectRoleNamesByUserId(@Param("userId") Long userId);
}
