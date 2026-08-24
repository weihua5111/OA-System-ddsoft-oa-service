package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.entity.SysDeptEntity;

import java.util.List;

/**
 * 系统部门Mapper接口
 */
@Mapper
public interface SysDeptMapper extends BaseMapper<SysDeptEntity> {

    /**
     * 查询所有部门（用于构建部门树）
     */
    @Select("SELECT * FROM sys_dept WHERE del_flag = '0' ORDER BY parent_id, order_num")
    List<SysDeptEntity> selectAllDepts();

    /**
     * 根据父ID查询子部门
     */
    @Select("SELECT * FROM sys_dept WHERE parent_id = #{parentId} AND del_flag = '0' ORDER BY order_num")
    List<SysDeptEntity> selectByParentId(@Param("parentId") Long parentId);

    /**
     * 根据部门ID查询所有子部门ID（包括自己）
     */
    @Select("""
        WITH RECURSIVE dept_tree AS (
            SELECT dept_id FROM sys_dept WHERE dept_id = #{deptId}
            UNION ALL
            SELECT d.dept_id FROM sys_dept d
            INNER JOIN dept_tree dt ON d.parent_id = dt.dept_id
        )
        SELECT dept_id FROM dept_tree
        """)
    List<Long> selectDeptIdTree(@Param("deptId") Long deptId);

    /**
     * 分页查询部门列表
     */
    @Select("""
        SELECT * FROM sys_dept 
        WHERE del_flag = '0'
        <if test='deptName != null and deptName != ""'>
            AND dept_name LIKE CONCAT('%', #{deptName}, '%')
        </if>
        <if test='status != null and status != ""'>
            AND status = #{status}
        </if>
        ORDER BY parent_id, order_num
        """)
    IPage<SysDeptEntity> selectDeptPage(Page<SysDeptEntity> page, @Param("deptName") String deptName,
                                   @Param("status") String status);

    /**
     * 检查部门名称唯一性（同级部门下）
     */
    @Select("""
        SELECT COUNT(1) FROM sys_dept 
        WHERE parent_id = #{parentId} 
        AND dept_name = #{deptName} 
        AND del_flag = '0' 
        AND dept_id != #{excludeDeptId}
        """)
    int checkDeptNameUnique(@Param("parentId") Long parentId, @Param("deptName") String deptName, 
                            @Param("excludeDeptId") Long excludeDeptId);

    /**
     * 检查部门是否有子部门
     */
    @Select("SELECT COUNT(1) FROM sys_dept WHERE parent_id = #{deptId} AND del_flag = '0'")
    int hasChildByDeptId(@Param("deptId") Long deptId);

    /**
     * 检查部门是否被用户使用
     */
    @Select("SELECT COUNT(1) FROM sys_user WHERE dept_id = #{deptId} AND del_flag = '0'")
    int checkDeptExistUser(@Param("deptId") Long deptId);

    /**
     * 检查部门是否被角色使用
     */
    @Select("SELECT COUNT(1) FROM sys_role_dept WHERE dept_id = #{deptId}")
    int checkDeptExistRole(@Param("deptId") Long deptId);

    /**
     * 逻辑删除部门
     */
    @Update("UPDATE sys_dept SET del_flag = '1' WHERE dept_id = #{deptId}")
    int deleteByDeptId(@Param("deptId") Long deptId);

    /**
     * 批量逻辑删除部门
     */
    @Update("<script>" +
            "UPDATE sys_dept SET del_flag = '1' WHERE dept_id IN " +
            "<foreach item='item' index='index' collection='deptIds' open='(' separator=',' close=')'>" +
            "#{item}" +
            "</foreach>" +
            "</script>")
    int deleteByDeptIds(@Param("deptIds") List<Long> deptIds);

    /**
     * 批量插入角色部门关联
     */
    @Update("<script>" +
            "INSERT INTO sys_role_dept (role_id, dept_id) VALUES " +
            "<foreach item='deptId' index='index' collection='deptIds' separator=','>" +
            "(#{roleId}, #{deptId})" +
            "</foreach>" +
            "</script>")
    int insertRoleDepts(@Param("roleId") Long roleId, @Param("deptIds") List<Long> deptIds);

    /**
     * 删除角色部门关联
     */
    @Update("DELETE FROM sys_role_dept WHERE role_id = #{roleId}")
    int deleteRoleDepts(@Param("roleId") Long roleId);

    /**
     * 根据角色ID查询部门ID列表
     */
    @Select("SELECT dept_id FROM sys_role_dept WHERE role_id = #{roleId}")
    List<Long> selectDeptIdsByRoleId(@Param("roleId") Long roleId);
}
