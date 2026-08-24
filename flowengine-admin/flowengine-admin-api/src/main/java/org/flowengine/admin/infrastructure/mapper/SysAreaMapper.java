package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.entity.SysAreaEntity;

import java.util.List;

/**
 * 系统区域Mapper接口
 */
@Mapper
public interface SysAreaMapper extends BaseMapper<SysAreaEntity> {

    /**
     * 查询所有区域（用于构建区域树）
     */
    @Select("SELECT * FROM sys_area WHERE del_flag = '0' ORDER BY parent_id, order_num")
    List<SysAreaEntity> selectAllAreas();

    /**
     * 根据父ID查询子区域
     */
    @Select("SELECT * FROM sys_area WHERE parent_id = #{parentId} AND del_flag = '0' ORDER BY order_num")
    List<SysAreaEntity> selectByParentId(@Param("parentId") Long parentId);

    /**
     * 根据区域编码查询
     */
    @Select("SELECT * FROM sys_area WHERE area_code = #{areaCode} AND del_flag = '0' LIMIT 1")
    SysAreaEntity selectByAreaCode(@Param("areaCode") String areaCode);

    /**
     * 根据父区域ID查询所有子区域ID（包括自己）
     */
    @Select("""
        WITH RECURSIVE area_tree AS (
            SELECT area_id FROM sys_area WHERE area_id = #{areaId}
            UNION ALL
            SELECT a.area_id FROM sys_area a
            INNER JOIN area_tree at ON a.parent_id = at.area_id
        )
        SELECT area_id FROM area_tree
        """)
    List<Long> selectAreaIdTree(@Param("areaId") Long areaId);

    /**
     * 分页查询区域列表
     */
    @Select("""
        SELECT * FROM sys_area 
        WHERE del_flag = '0'
        <if test='areaName != null and areaName != ""'>
            AND area_name LIKE CONCAT('%', #{areaName}, '%')
        </if>
        <if test='areaType != null and areaType != ""'>
            AND area_type = #{areaType}
        </if>
        <if test='status != null and status != ""'>
            AND status = #{status}
        </if>
        ORDER BY parent_id, order_num
        """)
    IPage<SysAreaEntity> selectAreaPage(Page<SysAreaEntity> page,
                                   @Param("areaName") String areaName,
                                   @Param("areaType") String areaType,
                                   @Param("status") String status);

    /**
     * 检查区域名称唯一性（同级区域下）
     */
    @Select("""
        SELECT COUNT(1) FROM sys_area 
        WHERE parent_id = #{parentId} 
        AND area_name = #{areaName} 
        AND del_flag = '0' 
        AND area_id != #{excludeAreaId}
        """)
    int checkAreaNameUnique(@Param("parentId") Long parentId, @Param("areaName") String areaName, 
                             @Param("excludeAreaId") Long excludeAreaId);

    /**
     * 检查区域是否有子区域
     */
    @Select("SELECT COUNT(1) FROM sys_area WHERE parent_id = #{areaId} AND del_flag = '0'")
    int hasChildByAreaId(@Param("areaId") Long areaId);

    /**
     * 检查区域是否被机构使用
     */
    @Select("SELECT COUNT(1) FROM sys_dept WHERE area_id = #{areaId} AND del_flag = '0'")
    int checkAreaExistDept(@Param("areaId") Long areaId);

    /**
     * 检查区域是否被用户使用
     */
    @Select("SELECT COUNT(1) FROM sys_user WHERE dept_id IN (SELECT dept_id FROM sys_dept WHERE area_id = #{areaId}) AND del_flag = '0'")
    int checkAreaExistUser(@Param("areaId") Long areaId);

    /**
     * 逻辑删除区域
     */
    @Update("UPDATE sys_area SET del_flag = '1' WHERE area_id = #{areaId}")
    int deleteByAreaId(@Param("areaId") Long areaId);

    /**
     * 批量逻辑删除区域
     */
    @Update("<script>" +
            "UPDATE sys_area SET del_flag = '1' WHERE area_id IN " +
            "<foreach item='item' index='index' collection='areaIds' open='(' separator=',' close=')'>" +
            "#{item}" +
            "</foreach>" +
            "</script>")
    int deleteByAreaIds(@Param("areaIds") List<Long> areaIds);
}
