package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.domain.service.oa.OaProductDomainService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * OA商品管理服务 - 应用层门面，委托给 DomainService
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaProductService {

    private final OaProductDomainService domainService;

    public IPage<Object> findProductPage(String keyword, String categoryId, String status, int pageNo, int pageSize) {
        return domainService.findProductPage(keyword, categoryId, status, pageNo, pageSize);
    }

    public Object findProductDetail(String id) {
        return domainService.findProductDetail(id);
    }

    public String createProduct(Map<String, Object> data, String userId) {
        return domainService.createProduct(data, userId);
    }

    public void updateProduct(String id, Map<String, Object> data, String userId) {
        domainService.updateProduct(id, data, userId);
    }

    public void deleteProduct(String id, String userId) {
        domainService.deleteProduct(id, userId);
    }

    public List<Object> findCategoryList(String parentId) {
        return domainService.findCategoryList(parentId);
    }

    public String createCategory(Map<String, Object> data, String userId) {
        return domainService.createCategory(data, userId);
    }

    public void updateCategory(String id, Map<String, Object> data, String userId) {
        domainService.updateCategory(id, data, userId);
    }

    public void deleteCategory(String id, String userId) {
        domainService.deleteCategory(id, userId);
    }

    public List<Object> findPriceList(String productId) {
        return domainService.findPriceList(productId);
    }

    public String savePrice(Map<String, Object> data, String userId) {
        return domainService.savePrice(data, userId);
    }

    public void deletePrice(String id, String userId) {
        domainService.deletePrice(id, userId);
    }

    public IPage<Object> findOrderPage(String keyword, String status, int pageNo, int pageSize) {
        return domainService.findOrderPage(keyword, status, pageNo, pageSize);
    }

    public String createOrder(Map<String, Object> data, String userId) {
        return domainService.createOrder(data, userId);
    }

    public void updateOrderStatus(String id, String status, String userId) {
        domainService.updateOrderStatus(id, status, userId);
    }
}
