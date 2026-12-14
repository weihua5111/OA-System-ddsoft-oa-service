package org.flowengine.community.domain.service.oa;

import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Map;

/**
 * OA商品管理服务接口（Domain Service）
 *
 */
public interface OaProductDomainService {

    PageResult<Object> findProductPage(String keyword, String categoryId, String status, int pageNo, int pageSize);

    Object findProductDetail(String id);

    String createProduct(Map<String, Object> data, String userId);

    void updateProduct(String id, Map<String, Object> data, String userId);

    void deleteProduct(String id, String userId);

    List<Object> findCategoryList(String parentId);

    String createCategory(Map<String, Object> data, String userId);

    void updateCategory(String id, Map<String, Object> data, String userId);

    void deleteCategory(String id, String userId);

    List<Object> findPriceList(String productId);

    String savePrice(Map<String, Object> data, String userId);

    void deletePrice(String id, String userId);

    PageResult<Object> findOrderPage(String keyword, String status, int pageNo, int pageSize);

    String createOrder(Map<String, Object> data, String userId);

    void updateOrderStatus(String id, String status, String userId);
}
