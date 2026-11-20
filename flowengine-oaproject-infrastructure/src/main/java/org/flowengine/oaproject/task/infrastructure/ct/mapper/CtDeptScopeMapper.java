package org.flowengine.oaproject.task.infrastructure.ct.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 20261116-chenweihua：ct 数据权限部门范围只读查询（T0-05）
 * 与旧 CollabDataScopeMapper 同口径，独立边界供新任务域使用。
 */
@Mapper
public interface CtDeptScopeMapper {

    @Select("""
            SELECT dept_id FROM sys_dept
            WHERE del_flag = '0'
              AND (dept_id = #{deptId} OR #{deptId} = ANY(string_to_array(ancestors, ',')))
            """)
    List<Long> selectDeptAndChildIds(@Param("deptId") Long deptId);

    @Select("""
            SELECT dept_id FROM sys_role_dept WHERE role_id = #{roleId}
            """)
    List<Long> selectRoleCustomDeptIds(@Param("roleId") Long roleId);
}