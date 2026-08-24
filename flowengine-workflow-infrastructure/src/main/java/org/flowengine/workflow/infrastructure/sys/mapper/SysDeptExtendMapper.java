package org.flowengine.workflow.infrastructure.sys.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.sys.persistence.SysDeptExtendPO;

/**
 * sys_dept 扩展字段 Mapper —— 20260806 新增。
 *
 * <p>背景：Dromara 的 {@code SysDeptVo} 和 {@code SysDept}（持久化 DO）都不包含
 * {@code deputy_leader} 和 {@code clerk} 两列（DDL 已 ALTER，但 PO/VO 未更新）。
 * 反射读取永远 NoSuchField，导致 {@code deptDeputy} 和 {@code deptClerk} 运行时解析为空。
 *
 * <p>解决方案：用原生 SQL 显式读取需要的字段，绕开 PO/VO 字段缺失问题。
 * 这样不污染 Dromara 系统表结构，未来它们字段加上后这里可删除。
 *
 * <p>性能：
 * <ul>
 *   <li>主键查询（dept_id），命中主键索引</li>
 *   <li>返回单行（最多两列），极快</li>
 * </ul>
 *
 * @since 2026-08-06
 */
@Mapper
public interface SysDeptExtendMapper {

    /**
     * 按 deptId 取 (leader, deputyLeader, clerk)。
     * 返回 DO（SysDeptExtendPO），字段全部允许 null。
     */
    @Select("SELECT dept_id, leader, deputy_leader, clerk " +
            "FROM sys_dept " +
            "WHERE dept_id = #{deptId} AND del_flag = 0")
    SysDeptExtendPO selectDeptExtensionById(@Param("deptId") Long deptId);
}
