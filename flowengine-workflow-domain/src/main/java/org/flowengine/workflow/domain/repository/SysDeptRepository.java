package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.user.SysDept;

import java.util.List;

/**
 * 系统部门仓储接口（DDD 端口 / 防腐层）。
 * <p>
 * workflow 域通过此端口查询 sys_dept 表（部门树），避免 application 层直接依赖
 * infrastructure 的 SysDeptMapper/SysDeptPO。
 * <p>
 * 与 {@link SysUserRepository} 分成两个端口的原因同 FlowLedgerConfigRepository：
 * 前者落 sys_dept（部门节点），本端口与用户表是两张表，混在一个接口里会让调用方
 * 误以为同源。
 * <p>
 * 新增方法时，SQL 的过滤条件必须与 Mapper 上的 {@code @Select} 逐字一致，
 * 不得"顺手"追加条件，以保证行为等价。
 *
 * @author chenweihua
 * @date 2026-10-14
 */
public interface SysDeptRepository {

    /**
     * 查询全部正常状态部门（按 dept_sort 升序）。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code SysDeptMapper.selectNormalDepts} 自定义 SQL，
     * 条件 {@code status = '0' AND (del_flag = '0' OR del_flag IS NULL)} 与
     * {@code ORDER BY dept_sort} 逐字保留。
     *
     * @return 部门列表；未命中返回空列表
     */
    List<SysDept> findNormalDepts();

    /**
     * 查询全部未删除部门（按 dept_sort 升序，不区分 status）。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code SysDeptMapper.selectAllDepts} 自定义 SQL，
     * 只保留 {@code (del_flag = '0' OR del_flag IS NULL)} 与 {@code ORDER BY dept_sort}，
     * 不追加 status 条件。
     *
     * @return 部门列表；未命中返回空列表
     */
    List<SysDept> findAllDepts();

    /**
     * 按父部门ID查询子部门。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code SysDeptMapper.selectChildDeptIds} 自定义 SQL，
     * 过滤条件与无排序限制的原实现一致（原 SQL 无 ORDER BY，顺序由数据库自行决定）。
     *
     * @param parentId 父部门ID
     * @return 子部门列表；未命中返回空列表
     */
    List<SysDept> findChildDeptsByParentId(Long parentId);

    /**
     * 批量按父部门ID查询子部门（一次取回，调用方按 parentId 分组）。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code SysDeptMapper.selectChildDeptIdsByParentIds}
     * 自定义 SQL，过滤条件与 {@link #findChildDeptsByParentId(Long)} 一致。
     *
     * @param parentIds 父部门ID列表，允许为 null 或空（此时返回空列表，不下发 SQL）
     * @return 子部门列表；未命中返回空列表
     */
    List<SysDept> findChildDeptsByParentIds(List<Long> parentIds);

    /**
     * 按部门ID批量查询。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code SysDeptMapper.selectByDeptIds} 自定义 SQL，
     * 条件 {@code dept_id IN (...) AND (del_flag = '0' OR del_flag IS NULL)} 逐字保留。
     *
     * @param deptIds 部门ID列表，允许为 null 或空（此时返回空列表，不下发 SQL）
     * @return 部门列表；未命中返回空列表
     */
    List<SysDept> findByDeptIds(List<Long> deptIds);
}