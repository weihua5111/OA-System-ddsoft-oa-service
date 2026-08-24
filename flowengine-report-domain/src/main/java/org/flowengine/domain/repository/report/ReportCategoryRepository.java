package org.flowengine.domain.repository.report;

import org.flowengine.domain.model.report.entity.ReportCategory;
import java.util.List;
import java.util.Optional;

/**
 * 报表分类仓储接口
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
public interface ReportCategoryRepository {

    /**
     * 根据ID查询分类
     *
     * @param categoryId 分类ID
     * @return 分类实体
     */
    Optional<ReportCategory> findById(Long categoryId);

    /**
     * 根据分类编码查询分类
     *
     * @param categoryCode 分类编码
     * @return 分类实体
     */
    Optional<ReportCategory> findByCode(String categoryCode);

    /**
     * 查询所有顶级分类
     *
     * @return 顶级分类列表
     */
    List<ReportCategory> findRootCategories();

    /**
     * 根据父ID查询子分类
     *
     * @param parentId 父分类ID
     * @return 子分类列表
     */
    List<ReportCategory> findByParentId(Long parentId);

    /**
     * 查询所有分类列表
     *
     * @return 分类列表
     */
    List<ReportCategory> findAll();

    /**
     * 查询分类树
     *
     * @return 分类树结构
     */
    List<ReportCategory> findTree();

    /**
     * 保存分类
     *
     * @param category 分类实体
     * @return 保存后的分类实体
     */
    ReportCategory save(ReportCategory category);

    /**
     * 更新分类
     *
     * @param category 分类实体
     * @return 更新后的分类实体
     */
    ReportCategory update(ReportCategory category);

    /**
     * 删除分类
     *
     * @param categoryId 分类ID
     * @return 是否删除成功
     */
    boolean deleteById(Long categoryId);

    /**
     * 检查分类名称是否存在
     *
     * @param categoryName 分类名称
     * @param parentId 父分类ID
     * @param excludeId 排除的分类ID
     * @return 是否存在
     */
    boolean existsByName(String categoryName, Long parentId, Long excludeId);

    /**
     * 更新分类下的报表数量
     *
     * @param categoryId 分类ID
     * @param count 报表数量
     */
    void updateReportCount(Long categoryId, Integer count);

    /**
     * 获取分类的完整路径
     *
     * @param categoryId 分类ID
     * @return 分类路径
     */
    String getCategoryPath(Long categoryId);

    /**
     * 获取分类层级
     *
     * @param categoryId 分类ID
     * @return 分类层级
     */
    int getCategoryLevel(Long categoryId);
}