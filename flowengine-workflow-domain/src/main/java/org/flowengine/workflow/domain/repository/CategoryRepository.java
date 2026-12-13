package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.Category;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 流程分类仓储接口
 *
 * 开发时间：2026-09-04
 * 职责：流程分类的持久化操作，不包含业务逻辑
 */
public interface CategoryRepository {

    /**
     * 查询所有未删除的分类，按排序字段升序
     * @return 分类列表
     */
    List<Category> findAllActive();

    /**
     * 查询所有未删除的分类（del_flag = 0 或 del_flag IS NULL），按 sort 升序。
     * <p>
     * 2 第 6 批：等价转发 {@code CategoryMapper.selectAll} 的 {@code @Select}。
     * 与 {@link #findAllActive()} 的口径差异仅在 del_flag 上允许 NULL——迁移前调用点用的是
     * {@code selectAll}，此处保持原样，不"顺手"收紧为 {@code del_flag = 0}。
     *
     * @return 分类列表
     */
    List<Category> findAllIncludingNullDelFlag();

    /**
     * 根据主键ID查询
     * @param id 主键ID
     * @return 分类，不存在时返回空
     */
    Optional<Category> findById(Long id);

    /**
     * 根据业务ID（UUID字符串）查询
     * @param categoryId 业务ID
     * @return 分类，不存在时返回空
     */
    Optional<Category> findByCategoryId(String categoryId);

    /**
     * 根据父ID查询子分类列表
     * @param parentId 父分类ID
     * @return 子分类列表
     */
    List<Category> findByParentId(String parentId);

    /**
     * 根据字符串形式的主键ID查询（兼容前端精度丢失场景）
     * @param idAsText 字符串形式的ID
     * @return 分类，不存在时返回空
     */
    Optional<Category> findByIdAsString(String idAsText);

    /**
     * 按业务分类ID批量查询
     * @param businessIds 业务ID集合
     * @return 分类列表
     */
    List<Category> findByCategoryIds(Collection<String> businessIds);

    /**
     * 按名称模糊查询和父ID过滤，分页查询
     * @param name 分类名称（模糊匹配，可为空）
     * @param parentId 父分类ID（可为空）
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @return 分页分类列表
     */
    List<Category> findPage(String name, String parentId, int pageNo, int pageSize);

    /**
     * 按名称模糊查询和父ID过滤，统计总数
     * @param name 分类名称（模糊匹配，可为空）
     * @param parentId 父分类ID（可为空）
     * @return 总数
     */
    long count(String name, String parentId);

    /**
     * 保存分类（新增）
     * @param category 分类领域对象
     * @return 保存后的分类（含生成的ID）
     */
    Category save(Category category);

    /**
     * 更新分类（按主键更新非空字段）
     * @param category 分类领域对象
     * @return 更新后的分类
     */
    Category update(Category category);

    /**
     * 更新指定列（支持将字段显式置为null，如 parentId 改为顶级）
     * @param category 待更新的分类（需包含主键ID）
     * @param parentIdExplicitlyProvided 是否显式提供了 parentId
     * @return 影响行数
     */
    int updateColumns(Category category, boolean parentIdExplicitlyProvided);

    /**
     * 逻辑删除（将 del_flag 置为 1）
     * @param id 主键ID
     */
    void deleteById(Long id);

    // ==================== AD-002 第五批新增（ProcessDefinitionApplicationService 注入端口化） ====================

    /**
     * 按主键 ID 批量查询分类（fe_wf_category.id 主键口径）。
     *
     * <p>等价转发 {@code CategoryMapper.selectBatchIds}（BaseMapper 按主键批量查）。
     * 与 {@link #findByCategoryIds(Collection)}（按业务 UUID 列 category_id 查）
     * <b>键不同源，刻意分立</b>：fe_wf_model.category_id 迁 bigint 后存的是主键，
     * 必须走本方法，不得互换。
     *
     * @param ids 主键ID集合
     * @return 分类列表；Mapper 返回 null 时返回空列表（与既有批量查询口径一致）
     */
    List<Category> findByIds(Collection<Long> ids);

    // ==================== AD-002 第十二批新增（CategoryStatistics 注入端口化，薄委托） ====================

    /**
     * 统计未删除分类总数（MP lambdaQuery eq(delFlag,0) 的 selectCount 原样转发）。
     * <p>第十二批：等价替换 CategoryStatisticsApplicationService.getFormDesignStats 直连。
     */
    long countNotDeleted();

    /**
     * 统计已发布且未删除的分类数（eq(delFlag,0).eq(status,1) 条件顺序原样转发）。
     * <p>第十二批：等价替换 CategoryStatisticsApplicationService.getFormDesignStats 直连，
     * 与 {@link #countNotDeleted()} 的差值即「草稿数」，口径由调用方保持。
     */
    long countNotDeletedAndPublished();
}
