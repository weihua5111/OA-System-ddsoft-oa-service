package org.flowengine.oaproject.task.infrastructure.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 数据权限部门范围只读查询（M4 正式数据权限模型）。
 *
 * <p>跨域表访问收敛在本 Mapper 单一边界，仅 SELECT sys_dept / sys_role_dept，
 * 不写系统表。部门及以下用 ancestors 路径匹配（RuoYi 约定）。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabDataScopeMapper {

    /** 本部门及全部下级部门 ID */
    @Select("""
            SELECT dept_id FROM sys_dept
            WHERE del_flag = '0'
              AND (dept_id = #{deptId} OR #{deptId} = ANY(string_to_array(ancestors, ',')))
            """)
    List<Long> selectDeptAndChildIds(@Param("deptId") Long deptId);

    /** 角色自定义数据权限部门 ID */
    @Select("""
            SELECT dept_id FROM sys_role_dept WHERE role_id = #{roleId}
            """)
    List<Long> selectRoleCustomDeptIds(@Param("roleId") Long roleId);
}