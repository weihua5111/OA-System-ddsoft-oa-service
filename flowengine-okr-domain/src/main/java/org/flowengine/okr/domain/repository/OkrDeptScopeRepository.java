package org.flowengine.okr.domain.repository;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 部门数据权限只读端口（方案 §4 M10「自建 sys_dept 数据权限」）。
 *
 * <p>20261010-chenweihua：与 reservation 域的 DeptScopeRepository 同构，
 * 同样<b>只声明读操作</b>——OKR 不写 sys_dept 任何一个字段。
 * 部门是系统级主数据，业务模块改它属于越权，从接口层面杜绝误写。
 *
 * <p>为什么单开端口而不复用 reservation 的：规范 §5.4 要求模块边界清晰，
 * OKR 依赖 reservation 的领域端口会让两个业务模块产生编译期耦合，
 * 而它们之间没有任何业务关系。代价只是多一个 20 行的接口。
 */
public interface OkrDeptScopeRepository {

    /**
     * 解析某部门及其全部下级部门的 ID。
     *
     * @param deptId 部门主键，为空返回空列表
     * @return 本部门 + 全部下级的 ID；deptId 非空时结果至少含 deptId 自身
     */
    List<Long> resolveDeptIds(Long deptId);

    /**
     * 按部门 id 批量取部门名称（20261106-chenweihua）。
     *
     * <p>存在的部门才进结果；已撤销（{@code del_flag != '0'}）或 id 不存在的部门<b>不会</b>出现，
     * 由调用方决定如何处理缺失项——本端口刻意不返回「部门 123」这类自造名称，
     * 因为界面显示的文字必须等于 sys_dept 的配置口径。
     *
     * @param deptIds 部门 id 集合，为空或 null 返回空 Map
     * @return deptId -&gt; sys_dept.dept_name
     */
    Map<Long, String> mapNames(Collection<Long> deptIds);
}
