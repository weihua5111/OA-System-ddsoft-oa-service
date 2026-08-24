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

    @Select("SELECT dept_id, parent_id, dept_name, leader, status, del_flag "
            + "FROM sys_dept WHERE (del_flag = '0' OR del_flag IS NULL) ORDER BY dept_sort")
    List<SysDeptPO> selectAllDepts();

    @Select("SELECT dept_id, parent_id, dept_name, leader, status, del_flag "
            + "FROM sys_dept WHERE status = '0' AND (del_flag = '0' OR del_flag IS NULL) ORDER BY dept_sort")
    List<SysDeptPO> selectNormalDepts();
}
