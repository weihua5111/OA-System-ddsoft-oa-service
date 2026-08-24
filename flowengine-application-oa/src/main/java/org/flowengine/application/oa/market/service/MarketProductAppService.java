package org.flowengine.application.oa.market.service;

import org.flowengine.application.oa.market.dto.ProductCategoryListResp;
import org.flowengine.application.oa.market.dto.ProductCreateDTO;
import org.flowengine.application.oa.market.dto.ProductListResp;
import org.flowengine.application.oa.market.dto.ProductQueryDTO;
import org.flowengine.application.oa.market.dto.ProductVO;
import org.flowengine.application.oa.market.dto.ProductCategoryCreateDTO;

/**
 * 市场产品应用服务接口
 *
 * @author 陈伟华
 */
public interface MarketProductAppService {

    // ==================== 产品管理 ====================

    /**
     * 查询产品列表
     */
    ProductListResp listProducts(ProductQueryDTO query);

    /**
     * 获取产品详情
     */
    ProductVO getProductDetail(Long id);

    /**
     * 创建/更新产品
     */
    Long createOrUpdateProduct(ProductCreateDTO dto, Long userId, String userName);

    /**
     * 删除产品
     */
    void deleteProduct(Long id);

    /**
     * 复制产品
     */
    String copyProduct(Long id, Long userId, String userName);

    /**
     * 上线产品
     */
    void onlineProduct(Long id, Long userId, String userName);

    /**
     * 下线产品
     */
    void offlineProduct(Long id, Long userId, String userName);

    // ==================== 产品分类管理 ====================

    /**
     * 查询产品分类列表
     */
    ProductCategoryListResp listCategories();

    /**
     * 创建/更新产品分类
     */
    Long createOrUpdateCategory(ProductCategoryCreateDTO dto, Long userId, String userName);

    /**
     * 删除产品分类
     */
    void deleteCategory(Long id);
}
