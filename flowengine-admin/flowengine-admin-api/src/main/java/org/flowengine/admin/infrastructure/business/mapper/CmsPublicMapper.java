package org.flowengine.admin.infrastructure.business.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * CMS 公共查询 Mapper（目录/栏目，供 /admin/questions/* 使用）
 * info_column：栏目（列）表；fe_cms_category：栏目分类表
 *
 * @author ChenWeihua
 */
@Mapper
public interface CmsPublicMapper {

    /** 查询全部栏目（app-classify 栏目下拉 / 栏目列表） */
    @Select("SELECT id, module_id AS moduleId, name, sort FROM info_column WHERE del_flag = '0' ORDER BY sort ASC, id ASC")
    List<Map<String, Object>> selectColumnList();

    /** 按栏目ID查询分类列表（分类下拉） */
    @Select("SELECT id, category_name AS name, category_code AS code, sort_order AS sortOrder FROM fe_cms_category WHERE del_flag = '0' AND status = '0' AND parent_id = #{columnId} ORDER BY sort_order ASC, id ASC")
    List<Map<String, Object>> selectClassList(@Param("columnId") Long columnId);
}