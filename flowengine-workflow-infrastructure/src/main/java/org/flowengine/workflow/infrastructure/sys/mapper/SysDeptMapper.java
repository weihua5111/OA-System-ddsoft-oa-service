package org.flowengine.workflow.infrastructure.sys.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.sys.persistence.SysDeptPO;

import java.util.List;

/**
 * 系统部门查询（与 ruoyi sys_dept 表对应）
 */
@Mapper
public interface SysDeptMapper extends BaseMapper<SysDeptPO> {

    @Select("SELECT dept_id, parent_id, dept_name, leader, status, del_flag "
            + "FROM sys_dept WHERE dept_id = #{deptId} AND (del_flag = '0' OR del_flag IS NULL) LIMIT 1")
    SysDeptPO selectByDeptId(@Param("deptId") Long deptId);

    @Select("<script>SELECT dept_id, parent_id, dept_name, leader, status, del_flag "
            + "FROM sys_dept WHERE dept_id IN "
            + "<foreach collection='deptIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> "
            + "AND (del_flag = '0' OR del_flag IS NULL)</script>")
    List<SysDeptPO> selectByDeptIds(@Param("deptIds") List<Long> deptIds);

    @Select("SELECT dept_id, parent_id, dept_name, leader, status, del_flag "
            + "FROM sys_dept WHERE parent_id = #{parentId} AND (del_flag = '0' OR del_flag IS NULL)")
    List<SysDeptPO> selectChildDeptIds(@Param("parentId") Long parentId);

    /**
     * 批量查询多个部门的子部门。
     *
     * 意图：构建部门树时需要在循环内逐个调用 {@link #selectChildDeptIds}，
     * 部门数为 N 就是 N 次往返；这里一次取回，由调用方按 parent_id 分组。
     * 过滤条件与 {@link #selectChildDeptIds} 完全一致，保证结果等价。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    @Select("<script>SELECT dept_id, parent_id, dept_name, leader, status, del_flag "
            + "FROM sys_dept WHERE parent_id IN "
            + "<foreach collection='parentIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> "
            + "AND (del_flag = '0' OR del_flag IS NULL)</script>")
    List<SysDeptPO> selectChildDeptIdsByParentIds(@Param("parentIds") List<Long> parentIds);

    @Select("SELECT dept_id, parent_id, dept_name, leader, status, del_flag "
            + "FROM sys_dept WHERE (del_flag = '0' OR del_flag IS NULL) ORDER BY dept_sort")
    List<SysDeptPO> selectAllDepts();

    @Select("SELECT dept_id, parent_id, dept_name, leader, status, del_flag "
            + "FROM sys_dept WHERE status = '0' AND (del_flag = '0' OR del_flag IS NULL) ORDER BY dept_sort")
    List<SysDeptPO> selectNormalDepts();
}
