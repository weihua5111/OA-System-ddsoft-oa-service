package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.CategoryPO;

import java.util.List;

/**
 * 流程分类Mapper接口
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface CategoryMapper extends BaseMapper<CategoryPO> {

    /**
     * 根据父ID查询子分类
     */
    @Select("SELECT id, category_name, category_code, parent_id, category_type, sort, icon, color, " +
            "status, tenant_id, create_by, create_time, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_category WHERE parent_id = #{parentId} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY sort ASC")
    List<CategoryPO> selectByParentId(@Param("parentId") String parentId);

    /**
     * 查询所有分类
     */
    @Select("SELECT id, category_name, category_code, parent_id, category_type, sort, icon, color, " +
            "status, tenant_id, create_by, create_time, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_category WHERE (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY sort ASC")
    List<CategoryPO> selectAll();

    /**
     * 根据分类编码查询
     */
    @Select("SELECT id, category_name, category_code, parent_id, category_type, sort, icon, color, " +
            "status, tenant_id, create_by, create_time, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_category WHERE category_code = #{categoryCode} " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    CategoryPO selectByCategoryCode(@Param("categoryCode") String categoryCode);

    /**
     * 根据业务分类ID（UUID字符串）查询
     */
    @Select("SELECT id, category_name, category_code, parent_id, category_type, sort, icon, color, " +
            "status, tenant_id, create_by, create_time, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_category WHERE category_id = #{categoryId} " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    CategoryPO selectByCategoryId(@Param("categoryId") String categoryId);

    /**
     * 根据字符串形式的主键 id 查询（fe_wf_category.id 为 bigint,字符串不能直接比较）。
     * <p>
     * 20260801-新增：用于兼容前端因 JS Number 精度丢失(2^53)导致传过来的 id 末几位错位,
     *          但因为请求时又是 JSON 序列化后的 Number(被丢精度),后端拿到的数字本身已无法
     *          在 Long 域内匹配原记录。本方法把字符串作为查询条件,通过 CAST 比对避免
     *          PostgreSQL 报 bigint = character varying。
     * <p>
     * 仅在普通 {@link #selectByCategoryId(String)} 与 {@code selectById(Long)} 都未命中时调用。
     */
    @Select("SELECT id, category_name, category_code, parent_id, category_type, sort, icon, color, " +
            "status, tenant_id, create_by, create_time, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_category WHERE CAST(id AS TEXT) = #{idAsText} " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    CategoryPO selectByIdAsString(@Param("idAsText") String idAsText);

    /**
     * 20260804-bug-fix：按业务分类ID批量查询（fe_wf_category.category_id 是 UUID 字符串，
     *          BaseMapper.selectBatchIds 默认按 @TableId 走，与本表无关）。
     * <p>
     * 修复原因：buildDrafts/buildPublished 之前误用 selectBatchIds 传业务 ID，
     *          导致分类名称永远查不到，列表"业务分类"列空白。
     * <p>
     * 行为：返回包含任意匹配业务 ID 的记录，map key = categoryId（业务 ID 字符串）。
     */
    @Select("<script>" +
            "SELECT id, category_name, category_code, parent_id, category_type, sort, icon, color, " +
            "        status, tenant_id, create_by, create_time, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_category " +
            "WHERE (del_flag = 0 OR del_flag IS NULL) " +
            "  AND category_id IN " +
            "  <foreach collection='businessIds' item='cid' open='(' separator=',' close=')'>" +
            "    #{cid}" +
            "  </foreach>" +
            "</script>")
    List<CategoryPO> selectBatchIdsByCategoryId(@Param("businessIds") java.util.Collection<String> businessIds);

    // 注：fe_wf_category.id 反查中文名请直接用 MyBatis-Plus 自带的
    // BaseMapper.selectById(Long id)；ModelApplicationService#getCategoryName
    // 就是这种用法。无需再额外声明一个 CAST 转换的方法。
}
