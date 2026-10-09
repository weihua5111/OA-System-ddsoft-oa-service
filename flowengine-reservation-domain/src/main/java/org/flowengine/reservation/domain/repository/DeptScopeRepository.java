package org.flowengine.reservation.domain.repository;

import java.util.List;

/**
 * 部门数据权限只读端口。
 * 20261009-audit：原先应用层直接依赖 infrastructure 的 {@code OrderDataScopeSupport}
 * 来查部门，破坏了「application 不得依赖 infrastructure」的分层约束（规范 §5.4）。
 * 部门信息是预约域的只读外部主数据，按领域端口建模后，应用层只认这个接口，
 * 具体怎么查（MyBatis、缓存、RPC）由基础设施实现决定。
 *
 * <p>本端口只声明读操作：预约域不写 sys_dept 任何一个字段，
 * 部门是系统级主数据，业务模块改它属于越权，从 API 层面杜绝误写。
 */
public interface DeptScopeRepository {

    /**
     * 解析某部门及其全部下级部门的 ID。
     *
     * @param deptId 部门主键，为空返回空列表
     * @return 本部门 + 全部下级的 ID；deptId 非空时结果至少含 deptId 自身
     */
    List<Long> resolveDeptIds(Long deptId);

    /**
     * 查部门名称。
     *
     * @param deptId 部门主键，为空返回 null
     * @return 部门名，查不到返回 null
     */
    String deptName(Long deptId);
}
