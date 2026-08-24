package org.flowengine.infrastructure.report.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.infrastructure.report.persistence.po.ReportCategoryPO;

import java.util.List;

/**
 * 报表分类 Mapper 接口
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Mapper
public interface ReportCategoryMapper extends BaseMapper<ReportCategoryPO> {

    /**
     * 根据分类编码查询
     */
    @Select("SELECT * FROM fe_report_category WHERE category_code = #{categoryCode} AND del_flag = false")
    ReportCategoryPO selectByCode(@Param("categoryCode") String categoryCode);

    /**
     * 查询所有顶级分类
     */
    @Select("SELECT * FROM fe_report_category WHERE (parent_id = 0 OR parent_id IS NULL) AND del_flag = false ORDER BY sort_order ASC")
    List<ReportCategoryPO> selectRootCategories();

    /**
     * 根据父ID查询子分类
     */
    @Select("SELECT * FROM fe_report_category WHERE parent_id = #{parentId} AND del_flag = false ORDER BY sort_order ASC")
    List<ReportCategoryPO> selectByParentId(@Param("parentId") Long parentId);

    /**
     * 检查分类名称是否存在
     */
    @Select("SELECT COUNT(1) FROM fe_report_category WHERE category_name = #{categoryName} AND parent_id = #{parentId} AND del_flag = false AND category_id != #{excludeId}")
    int existsByName(@Param("categoryName") String categoryName, @Param("parentId") Long parentId, @Param("excludeId") Long excludeId);

    /**
     * 查询分类树
     */
    @Select("SELECT * FROM fe_report_category WHERE del_flag = false ORDER BY tree_path ASC, sort_order ASC")
    List<ReportCategoryPO> selectTree();

    /**
     * 获取分类路径
     */
    @Select("SELECT tree_path FROM fe_report_category WHERE category_id = #{categoryId}")
    String selectTreePathById(@Param("categoryId") Long categoryId);

    /**
     * 获取分类层级
     */
    @Select("SELECT level FROM fe_report_category WHERE category_id = #{categoryId}")
    Integer selectLevelById(@Param("categoryId") Long categoryId);
}