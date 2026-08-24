package org.flowengine.business.domain.repository;

import org.flowengine.business.domain.po.FeBusinessConfigPO;
import org.flowengine.business.domain.po.FeBusinessConfigCategoryPO;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.List;

/**
 * 业务配置仓储接口（定义在 Domain 层，委托 Infrastructure 实现）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface BusinessConfigRepository {

    // ==================== Config 相关 ====================

    /**
     * 分页查询业务配置列表
     */
    IPage<FeBusinessConfigPO> selectConfigPage(Page<FeBusinessConfigPO> page, FeBusinessConfigPO dto);

    /**
     * 根据ID查询业务配置详情
     */
    FeBusinessConfigPO selectConfigById(Long id);

    /**
     * 根据配置编码查询
     */
    FeBusinessConfigPO selectConfigByCode(String configCode);

    /**
     * 根据ID列表查询配置
     */
    List<FeBusinessConfigPO> selectByIds(List<Long> ids);

    /**
     * 查询配置分类下的配置列表
     */
    List<FeBusinessConfigPO> selectByCategoryId(Long categoryId, Boolean enabled);

    /**
     * 查询配置分类下的配置数量
     */
    Integer selectConfigCountByCategoryId(Long categoryId);

    /**
     * 插入业务配置
     */
    void insert(FeBusinessConfigPO po);

    /**
     * 更新业务配置
     */
    void updateById(FeBusinessConfigPO po);

    /**
     * 删除业务配置
     */
    void deleteById(Long id);

    /**
     * 批量删除业务配置
     */
    void deleteBatchIds(List<Long> ids);

    // ==================== Category 相关 ====================

    /**
     * 根据ID查询分类详情
     */
    FeBusinessConfigCategoryPO selectCategoryById(Long id);

    /**
     * 根据分类编码查询
     */
    FeBusinessConfigCategoryPO selectCategoryByCode(String categoryCode);

    /**
     * 分页查询分类列表
     */
    IPage<FeBusinessConfigCategoryPO> selectCategoryPage(Page<FeBusinessConfigCategoryPO> page, Long parentId);

    /**
     * 查询父分类下的子分类数量
     */
    Integer selectChildCountByParentId(Long parentId);

    /**
     * 插入分类
     */
    void insertCategory(FeBusinessConfigCategoryPO po);

    /**
     * 更新分类
     */
    void updateCategoryById(FeBusinessConfigCategoryPO po);

    /**
     * 删除分类
     */
    void deleteCategoryById(Long id);
}
