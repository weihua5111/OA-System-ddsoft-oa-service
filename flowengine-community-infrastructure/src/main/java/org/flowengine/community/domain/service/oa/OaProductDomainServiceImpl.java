package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.domain.model.common.PageResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.infrastructure.oa.mapper.*;
import org.flowengine.community.infrastructure.oa.persistence.*;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * OA商品管理服务实现（Infrastructure Domain Service）
 *
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaProductDomainServiceImpl implements OaProductDomainService {

    private final OaProductMapper productMapper;
    private final OaProductCategoryMapper categoryMapper;
    private final OaProductOrderMapper orderMapper;
    private final OaProductPriceMapper priceMapper;

    @Override
    @SuppressWarnings("unchecked")
    public PageResult<Object> findProductPage(String keyword, String categoryId, String status, int pageNo, int pageSize) {
        long start = System.currentTimeMillis();
        Page<OaProductPO> page = new Page<>(pageNo, pageSize);
        LambdaQueryWrapper<OaProductPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaProductPO::getDelFlag, "0")
                .like(keyword != null, OaProductPO::getProductName, keyword)
                .eq(categoryId != null, OaProductPO::getCategoryId, categoryId)
                .eq(status != null, OaProductPO::getStatus, status)
                .orderByDesc(OaProductPO::getCreateTime);
        IPage<OaProductPO> result = productMapper.selectPage(page, wrapper);
        log.info("Product list query, keyword={}, categoryId={}, cost={}ms", keyword, categoryId, System.currentTimeMillis() - start);
        return OaPageResults.from(result);
    }

    @Override
    public Object findProductDetail(String id) {
        return productMapper.selectById(id);
    }

    @Override
    @Transactional
    public String createProduct(Map<String, Object> data, String userId) {
        OaProductPO product = new OaProductPO();
        product.setId(UUID.randomUUID().toString());
        product.setProductName((String) data.get("productName"));
        product.setProductCode((String) data.get("productCode"));
        product.setCategoryId((String) data.get("categoryId"));
        product.setCoverUrl((String) data.get("coverUrl"));
        product.setDescription((String) data.get("description"));
        product.setContent((String) data.get("content"));
        product.setStatus((String) data.getOrDefault("status", "1"));
        product.setCreateBy(userId);
        product.setCreateTime(LocalDateTime.now());
        product.setUpdateBy(userId);
        product.setUpdateTime(LocalDateTime.now());
        product.setDelFlag("0");

        productMapper.insert(product);
        log.info("Product created id={}", product.getId());
        return product.getId();
    }

    @Override
    @Transactional
    public void updateProduct(String id, Map<String, Object> data, String userId) {
        OaProductPO existing = productMapper.selectById(id);
        if (existing == null) throw new ServiceException("商品不存在");

        if (data.containsKey("productName")) existing.setProductName((String) data.get("productName"));
        if (data.containsKey("productCode")) existing.setProductCode((String) data.get("productCode"));
        if (data.containsKey("categoryId")) existing.setCategoryId((String) data.get("categoryId"));
        if (data.containsKey("coverUrl")) existing.setCoverUrl((String) data.get("coverUrl"));
        if (data.containsKey("description")) existing.setDescription((String) data.get("description"));
        if (data.containsKey("content")) existing.setContent((String) data.get("content"));
        if (data.containsKey("status")) existing.setStatus((String) data.get("status"));

        existing.setUpdateBy(userId);
        existing.setUpdateTime(LocalDateTime.now());
        productMapper.updateById(existing);
        log.info("Product updated id={}", id);
    }

    @Override
    @Transactional
    public void deleteProduct(String id, String userId) {
        OaProductPO existing = productMapper.selectById(id);
        if (existing == null) throw new ServiceException("商品不存在");
        existing.setDelFlag("1");
        existing.setUpdateBy(userId);
        existing.setUpdateTime(LocalDateTime.now());
        productMapper.updateById(existing);
        log.info("Product deleted id={}", id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findCategoryList(String parentId) {
        LambdaQueryWrapper<OaProductCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaProductCategoryPO::getDelFlag, "0")
                .eq(parentId != null, OaProductCategoryPO::getParentId, parentId)
                .orderByAsc(OaProductCategoryPO::getSort);
        return (List<Object>) (List<?>) categoryMapper.selectList(wrapper);
    }

    @Override
    @Transactional
    public String createCategory(Map<String, Object> data, String userId) {
        OaProductCategoryPO category = new OaProductCategoryPO();
        category.setId(UUID.randomUUID().toString());
        category.setCategoryName((String) data.get("categoryName"));
        category.setParentId((String) data.get("parentId"));
        category.setSort((Integer) data.get("sort"));
        category.setCreateBy(userId);
        category.setCreateTime(LocalDateTime.now());
        category.setUpdateBy(userId);
        category.setUpdateTime(LocalDateTime.now());
        category.setDelFlag("0");

        categoryMapper.insert(category);
        log.info("Product category created id={}", category.getId());
        return category.getId();
    }

    @Override
    @Transactional
    public void updateCategory(String id, Map<String, Object> data, String userId) {
        OaProductCategoryPO existing = categoryMapper.selectById(id);
        if (existing == null) throw new ServiceException("分类不存在");

        if (data.containsKey("categoryName")) existing.setCategoryName((String) data.get("categoryName"));
        if (data.containsKey("parentId")) existing.setParentId((String) data.get("parentId"));
        if (data.containsKey("sort")) existing.setSort((Integer) data.get("sort"));

        existing.setUpdateBy(userId);
        existing.setUpdateTime(LocalDateTime.now());
        categoryMapper.updateById(existing);
        log.info("Product category updated id={}", id);
    }

    @Override
    @Transactional
    public void deleteCategory(String id, String userId) {
        OaProductCategoryPO existing = categoryMapper.selectById(id);
        if (existing == null) throw new ServiceException("分类不存在");
        existing.setDelFlag("1");
        existing.setUpdateBy(userId);
        existing.setUpdateTime(LocalDateTime.now());
        categoryMapper.updateById(existing);
        log.info("Product category deleted id={}", id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findPriceList(String productId) {
        List<OaProductPricePO> list = priceMapper.selectList(
                new LambdaQueryWrapper<OaProductPricePO>()
                        .eq(OaProductPricePO::getProductId, productId)
                        .eq(OaProductPricePO::getDelFlag, "0")
                        .orderByAsc(OaProductPricePO::getPrice)
        );
        return (List<Object>) (List<?>) list;
    }

    @Override
    @Transactional
    @SuppressWarnings("unchecked")
    public String savePrice(Map<String, Object> data, String userId) {
        OaProductPricePO price = new OaProductPricePO();
        if (data.containsKey("id") && data.get("id") != null && !((String) data.get("id")).isEmpty()) {
            price.setId((String) data.get("id"));
            price.setUpdateBy(userId);
            price.setUpdateTime(LocalDateTime.now());
            priceMapper.updateById(price);
        } else {
            price.setId(UUID.randomUUID().toString());
            price.setProductId((String) data.get("productId"));
            if (data.containsKey("price")) price.setPrice(new BigDecimal(data.get("price").toString()));
            price.setCreateBy(userId);
            price.setCreateTime(LocalDateTime.now());
            price.setDelFlag("0");
            priceMapper.insert(price);
        }
        log.info("Product price saved id={}", price.getId());
        return price.getId();
    }

    @Override
    @Transactional
    public void deletePrice(String id, String userId) {
        OaProductPricePO existing = priceMapper.selectById(id);
        if (existing == null) throw new ServiceException("价格不存在");
        existing.setDelFlag("1");
        existing.setUpdateBy(userId);
        existing.setUpdateTime(LocalDateTime.now());
        priceMapper.updateById(existing);
        log.info("Product price deleted id={}", id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public PageResult<Object> findOrderPage(String keyword, String status, int pageNo, int pageSize) {
        long start = System.currentTimeMillis();
        Page<OaProductOrderPO> page = new Page<>(pageNo, pageSize);
        LambdaQueryWrapper<OaProductOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaProductOrderPO::getDelFlag, "0")
                .like(keyword != null, OaProductOrderPO::getCustomerName, keyword)
                .eq(status != null, OaProductOrderPO::getStatus, status)
                .orderByDesc(OaProductOrderPO::getCreateTime);
        IPage<OaProductOrderPO> result = orderMapper.selectPage(page, wrapper);
        log.info("Order list query, cost={}ms", System.currentTimeMillis() - start);
        return OaPageResults.from(result);
    }

    @Override
    @Transactional
    public String createOrder(Map<String, Object> data, String userId) {
        String productId = (String) data.get("productId");
        OaProductPO product = productMapper.selectById(productId);
        if (product == null) throw new ServiceException("商品不存在");

        OaProductOrderPO order = new OaProductOrderPO();
        order.setId(UUID.randomUUID().toString());
        order.setOrderNo("ORD" + System.currentTimeMillis());
        order.setProductId((String) data.get("productId"));
        if (data.containsKey("quantity")) order.setQuantity((Integer) data.get("quantity"));
        order.setStatus("0");
        order.setCreateBy(userId);
        order.setCreateTime(LocalDateTime.now());
        order.setUpdateBy(userId);
        order.setUpdateTime(LocalDateTime.now());
        order.setDelFlag("0");

        orderMapper.insert(order);
        log.info("Order created id={}", order.getId());
        return order.getId();
    }

    @Override
    @Transactional
    public void updateOrderStatus(String id, String status, String userId) {
        OaProductOrderPO order = orderMapper.selectById(id);
        if (order == null) throw new ServiceException("订单不存在");
        order.setStatus(status);
        order.setUpdateBy(userId);
        order.setUpdateTime(LocalDateTime.now());
        orderMapper.updateById(order);
        log.info("Order status updated id={}, status={}", id, status);
    }
}
