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
}
