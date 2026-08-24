package org.flowengine.domain.repository.oaproject.market;

import org.flowengine.domain.po.oaproject.market.FeMarketProductPO;
import org.flowengine.domain.po.oaproject.market.FeMarketProductCategoryPO;

import java.util.List;

/**
 * 市场产品仓储接口（定义在 Domain 层，委托 Infrastructure 实现）
 *
 * @author 陈伟华
 */
public interface MarketProductRepository {

    /**
     * 查询所有产品列表
     */
    List<FeMarketProductPO> selectList();

    /**
     * 根据ID查询产品
     */
    FeMarketProductPO selectById(Long id);

    /**
     * 插入产品
     */
    void insert(FeMarketProductPO po);

    /**
     * 更新产品
     */
    void updateById(FeMarketProductPO po);

    /**
     * 删除产品
     */
    void deleteById(Long id);

    // ==================== Category 相关 ====================

    /**
     * 查询所有分类列表
     */
    List<FeMarketProductCategoryPO> selectCategoryList();

    /**
     * 根据ID查询分类
     */
    FeMarketProductCategoryPO selectCategoryById(Long id);

    /**
     * 插入分类
     */
    void insertCategory(FeMarketProductCategoryPO po);

    /**
     * 更新分类
     */
    void updateCategoryById(FeMarketProductCategoryPO po);

    /**
     * 删除分类
     */
    void deleteCategoryById(Long id);
}