package org.flowengine.api.market.product.service;

import org.flowengine.api.market.product.dto.*;

import java.util.List;

/**
 * 产品应用服务接口
 *
 * @author 陈伟华
 */
public interface IProductAppService {

    // ==================== 产品管理 ====================

    /**
     * 查询产品列表
     */
    ProductListResp listProducts(ProductQueryDTO query);

    /**
     * 获取产品详情
     */
    ProductDTO getProductDetail(String id);

    /**
     * 创建产品
     */
    String createProduct(ProductCreateDTO dto, String operator);

    /**
     * 更新产品
     */
    void updateProduct(ProductUpdateDTO dto, String operator);

    /**
     * 删除产品
     */
    void deleteProduct(String id);

    /**
     * 批量删除产品
     */
    void batchDeleteProducts(String[] ids);

    /**
     * 复制产品
     */
    String copyProduct(String id, String operator);

    /**
     * 上线产品
     */
    void onlineProduct(String id);

    /**
     * 下线产品
     */
    void offlineProduct(String id);

    // ==================== 产品分类管理 ====================

    /**
     * 查询产品分类列表
     */
    List<ProductCategoryDTO> listCategories();

    /**
     * 获取产品分类详情
     */
    ProductCategoryDTO getCategoryDetail(String id);

    /**
     * 创建产品分类
     */
    String createCategory(ProductCategoryDTO dto, String operator);

    /**
     * 更新产品分类
     */
    void updateCategory(ProductCategoryDTO dto, String operator);

    /**
     * 删除产品分类
     */
    void deleteCategory(String id);

    /**
     * 获取产品分类树
     */
    List<ProductCategoryTreeDTO> getCategoryTree();

    // ==================== 字典接口 ====================

    /**
     * 获取产品状态字典
     */
    List<DictDTO> getStatusDict();

    /**
     * 获取产品类型字典
     */
    List<DictDTO> getTypeDict();
}
