package org.flowengine.oaproject.task.domain.ct.repository;

import java.util.List;

/**
 * 20261116-chenweihua：宿主部门范围只读网关（ct 重构 T0-05）
 * 跨域表（sys_dept/sys_role_dept）访问收敛在基础设施层单一边界，仅 SELECT 不写。
 */
public interface DeptScopeGateway {

    /** 本部门及全部下级部门 ID（ancestors 路径匹配，RuoYi 约定） */
    List<Long> deptAndChildIds(Long deptId);

    /** 角色自定义数据权限部门 ID */
    List<Long> roleCustomDeptIds(Long roleId);
}