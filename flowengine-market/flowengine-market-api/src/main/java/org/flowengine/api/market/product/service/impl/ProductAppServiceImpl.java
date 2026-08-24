package org.flowengine.api.market.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.api.market.product.dto.*;
import org.flowengine.api.market.product.service.IProductAppService;
import org.flowengine.market.admin.domain.entity.OaProduct;
import org.flowengine.market.admin.domain.entity.OaProductCategory;
import org.flowengine.market.admin.mapper.OaProductMapper;
import org.flowengine.market.admin.mapper.OaProductCategoryMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 产品应用服务实现类
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductAppServiceImpl implements IProductAppService {

    private final OaProductMapper productMapper;
    private final OaProductCategoryMapper categoryMapper;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ==================== 产品管理 ====================

    @Override
    public ProductListResp listProducts(ProductQueryDTO query) {
        log.info("查询产品列表: pageNum={}, pageSize={}", query.getPageNum(), query.getPageSize());

        ProductListResp resp = new ProductListResp();
        resp.setPageNum(query.getPageNum());
        resp.setPageSize(query.getPageSize());

        Page<OaProduct> page = new Page<>(query.getPageNum() != null ? query.getPageNum() : 1,
                                          query.getPageSize() != null ? query.getPageSize() : 10);

        LambdaQueryWrapper<OaProduct> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(query.getProductName() != null && !query.getProductName().isBlank(), OaProduct::getProductName, query.getProductName())
               .eq(query.getCategoryId() != null, OaProduct::getCategoryId, query.getCategoryId() != null ? String.valueOf(query.getCategoryId()) : null)
               .eq(query.getStatus() != null, OaProduct::getStatus, query.getStatus())
               .orderByDesc(OaProduct::getCreateTime);

        IPage<OaProduct> pageResult = productMapper.selectPage(page, wrapper);

        resp.setTotal(pageResult.getTotal());
        resp.setList(pageResult.getRecords().stream().map(this::convertToProductDTO).collect(Collectors.toList()));

        return resp;
    }

    @Override
    public ProductDTO getProductDetail(String id) {
        log.info("获取产品详情: id={}", id);

        if (!StringUtils.hasText(id)) {
            return new ProductDTO();
        }

        OaProduct product = productMapper.selectById(id);
        if (product == null) {
            log.warn("产品不存在: id={}", id);
            return new ProductDTO();
        }

        return convertToProductDTO(product);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String createProduct(ProductCreateDTO dto, String operator) {
        log.info("创建产品: productName={}, operator={}", dto.getProductName(), operator);

        String id = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();

        OaProduct product = new OaProduct();
        product.setId(id);
        product.setProductCode(dto.getProductCode());
        product.setProductName(dto.getProductName());
        product.setCategoryId(dto.getCategoryId() != null ? String.valueOf(dto.getCategoryId()) : null);
        product.setSpec(dto.getSpecs());
        product.setUnit(dto.getUnit());
        product.setImageUrl(dto.getCoverImage());
        product.setDescription(dto.getDescription());
        product.setOriginalPrice(dto.getOriginalPrice() != null ? dto.getOriginalPrice() : dto.getPrice());
        product.setCurrentPrice(dto.getPrice());
        product.setCostPrice(dto.getPrice());
        product.setStock(dto.getStock() != null ? dto.getStock() : 0);
        product.setSoldCount(0);
        product.setStatus(0);
        product.setSort(dto.getSort() != null ? dto.getSort() : 0);
        product.setRemarks(dto.getRemark());
        product.setCreateBy(operator);
        product.setCreateTime(now);
        product.setUpdateBy(operator);
        product.setUpdateTime(now);
        product.setDelFlag(0);

        if (dto.getCategoryId() != null) {
            product.setCategoryId(String.valueOf(dto.getCategoryId()));
            OaProductCategory category = categoryMapper.selectById(String.valueOf(dto.getCategoryId()));
            if (category != null) {
                product.setCategoryName(category.getCategoryName());
            }
        }

        productMapper.insert(product);
        log.info("产品创建成功: id={}", id);

        return id;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateProduct(ProductUpdateDTO dto, String operator) {
        log.info("更新产品: id={}, operator={}", dto.getId(), operator);

        if (!StringUtils.hasText(dto.getId())) {
            log.warn("产品ID为空，无法更新");
            return;
        }

        OaProduct product = productMapper.selectById(dto.getId());
        if (product == null) {
            log.warn("产品不存在: id={}", dto.getId());
            return;
        }

        if (StringUtils.hasText(dto.getProductName())) {
            product.setProductName(dto.getProductName());
        }
        if (StringUtils.hasText(dto.getProductCode())) {
            product.setProductCode(dto.getProductCode());
        }
        if (dto.getCategoryId() != null) {
            product.setCategoryId(String.valueOf(dto.getCategoryId()));
            OaProductCategory category = categoryMapper.selectById(String.valueOf(dto.getCategoryId()));
            if (category != null) {
                product.setCategoryName(category.getCategoryName());
            }
        }
        if (dto.getPrice() != null) {
            product.setCurrentPrice(dto.getPrice());
        }
        if (dto.getStock() != null) {
            product.setStock(dto.getStock());
        }
        if (StringUtils.hasText(dto.getUnit())) {
            product.setUnit(dto.getUnit());
        }
        if (StringUtils.hasText(dto.getCoverImage())) {
            product.setImageUrl(dto.getCoverImage());
        }
        if (StringUtils.hasText(dto.getDescription())) {
            product.setDescription(dto.getDescription());
        }
        if (dto.getSort() != null) {
            product.setSort(dto.getSort());
        }
        if (StringUtils.hasText(dto.getRemark())) {
            product.setRemarks(dto.getRemark());
        }
        if (StringUtils.hasText(dto.getSpecs())) {
            product.setSpec(dto.getSpecs());
        }

        product.setUpdateBy(operator);
        product.setUpdateTime(LocalDateTime.now());

        productMapper.updateById(product);
        log.info("产品更新成功: id={}", dto.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteProduct(String id) {
        log.info("删除产品: id={}", id);

        if (!StringUtils.hasText(id)) {
            log.warn("产品ID为空，无法删除");
            return;
        }

        productMapper.deleteById(id);
        log.info("产品删除成功: id={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchDeleteProducts(String[] ids) {
        log.info("批量删除产品: {}", Arrays.toString(ids));

        if (ids == null || ids.length == 0) {
            log.warn("产品ID数组为空");
            return;
        }

        for (String id : ids) {
            if (StringUtils.hasText(id)) {
                productMapper.deleteById(id);
            }
        }
        log.info("批量删除产品完成: count={}", ids.length);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String copyProduct(String id, String operator) {
        log.info("复制产品: id={}, operator={}", id, operator);

        OaProduct original = productMapper.selectById(id);
        if (original == null) {
            log.warn("原产品不存在: id={}", id);
            return null;
        }

        String newId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();

        OaProduct copy = new OaProduct();
        copy.setId(newId);
        copy.setProductCode(original.getProductCode() + "_copy");
        copy.setProductName(original.getProductName() + "_副本");
        copy.setCategoryId(original.getCategoryId());
        copy.setCategoryName(original.getCategoryName());
        copy.setSpec(original.getSpec());
        copy.setUnit(original.getUnit());
        copy.setImageUrl(original.getImageUrl());
        copy.setDescription(original.getDescription());
        copy.setOriginalPrice(original.getOriginalPrice());
        copy.setCurrentPrice(original.getCurrentPrice());
        copy.setCostPrice(original.getCostPrice());
        copy.setStock(original.getStock());
        copy.setSoldCount(0);
        copy.setStatus(0);
        copy.setSort(original.getSort());
        copy.setRemarks(original.getRemarks());
        copy.setCreateBy(operator);
        copy.setCreateTime(now);
        copy.setUpdateBy(operator);
        copy.setUpdateTime(now);
        copy.setDelFlag(0);

        productMapper.insert(copy);
        log.info("产品复制成功: originalId={}, newId={}", id, newId);

        return newId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void onlineProduct(String id) {
        log.info("上线产品: id={}", id);

        if (!StringUtils.hasText(id)) {
            log.warn("产品ID为空，无法上线");
            return;
        }

        OaProduct product = productMapper.selectById(id);
        if (product == null) {
            log.warn("产品不存在: id={}", id);
            return;
        }

        product.setStatus(1);
        product.setUpdateTime(LocalDateTime.now());
        productMapper.updateById(product);
        log.info("产品上线成功: id={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void offlineProduct(String id) {
        log.info("下线产品: id={}", id);

        if (!StringUtils.hasText(id)) {
            log.warn("产品ID为空，无法下线");
            return;
        }

        OaProduct product = productMapper.selectById(id);
        if (product == null) {
            log.warn("产品不存在: id={}", id);
            return;
        }

        product.setStatus(0);
        product.setUpdateTime(LocalDateTime.now());
        productMapper.updateById(product);
        log.info("产品下线成功: id={}", id);
    }

    // ==================== 产品分类管理 ====================

    @Override
    public List<ProductCategoryDTO> listCategories() {
        log.info("查询产品分类列表");

        LambdaQueryWrapper<OaProductCategory> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(OaProductCategory::getSort)
               .orderByDesc(OaProductCategory::getCreateTime);

        List<OaProductCategory> categories = categoryMapper.selectList(wrapper);

        return categories.stream().map(this::convertToCategoryDTO).collect(Collectors.toList());
    }

    @Override
    public ProductCategoryDTO getCategoryDetail(String id) {
        log.info("获取产品分类详情: id={}", id);

        if (!StringUtils.hasText(id)) {
            return new ProductCategoryDTO();
        }

        OaProductCategory category = categoryMapper.selectById(id);
        if (category == null) {
            log.warn("分类不存在: id={}", id);
            return new ProductCategoryDTO();
        }

        return convertToCategoryDTO(category);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String createCategory(ProductCategoryDTO dto, String operator) {
        log.info("创建产品分类: categoryName={}, operator={}", dto.getCategoryName(), operator);

        String id = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();

        OaProductCategory category = new OaProductCategory();
        category.setId(id);
        category.setCategoryCode(dto.getCategoryCode());
        category.setCategoryName(dto.getCategoryName());
        category.setParentId(dto.getParentId());
        category.setIcon(dto.getIcon());
        category.setSort(dto.getSort() != null ? dto.getSort() : 0);
        category.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
        category.setCreateBy(operator);
        category.setCreateTime(now);
        category.setUpdateBy(operator);
        category.setUpdateTime(now);
        category.setDelFlag(0);

        if (StringUtils.hasText(dto.getParentId())) {
            OaProductCategory parent = categoryMapper.selectById(dto.getParentId());
            if (parent != null) {
                category.setLevel(parent.getLevel() + 1);
            } else {
                category.setLevel(1);
            }
        } else {
            category.setLevel(1);
        }

        categoryMapper.insert(category);
        log.info("分类创建成功: id={}", id);

        return id;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCategory(ProductCategoryDTO dto, String operator) {
        log.info("更新产品分类: id={}, operator={}", dto.getId(), operator);

        if (!StringUtils.hasText(dto.getId())) {
            log.warn("分类ID为空，无法更新");
            return;
        }

        OaProductCategory category = categoryMapper.selectById(dto.getId());
        if (category == null) {
            log.warn("分类不存在: id={}", dto.getId());
            return;
        }

        if (StringUtils.hasText(dto.getCategoryName())) {
            category.setCategoryName(dto.getCategoryName());
        }
        if (StringUtils.hasText(dto.getCategoryCode())) {
            category.setCategoryCode(dto.getCategoryCode());
        }
        if (StringUtils.hasText(dto.getParentId())) {
            category.setParentId(dto.getParentId());
            OaProductCategory parent = categoryMapper.selectById(dto.getParentId());
            if (parent != null) {
                category.setLevel(parent.getLevel() + 1);
            }
        }
        if (StringUtils.hasText(dto.getIcon())) {
            category.setIcon(dto.getIcon());
        }
        if (dto.getSort() != null) {
            category.setSort(dto.getSort());
        }
        if (dto.getStatus() != null) {
            category.setStatus(dto.getStatus());
        }

        category.setUpdateBy(operator);
        category.setUpdateTime(LocalDateTime.now());

        categoryMapper.updateById(category);
        log.info("分类更新成功: id={}", dto.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(String id) {
        log.info("删除产品分类: id={}", id);

        if (!StringUtils.hasText(id)) {
            log.warn("分类ID为空，无法删除");
            return;
        }

        LambdaQueryWrapper<OaProductCategory> childWrapper = new LambdaQueryWrapper<>();
        childWrapper.eq(OaProductCategory::getParentId, id);
        long childCount = categoryMapper.selectCount(childWrapper);
        if (childCount > 0) {
            log.warn("分类存在子分类，无法删除: id={}, childCount={}", id, childCount);
            throw new ServiceException("该分类存在子分类，无法删除");
        }

        LambdaQueryWrapper<OaProduct> productWrapper = new LambdaQueryWrapper<>();
        productWrapper.eq(OaProduct::getCategoryId, id);
        long productCount = productMapper.selectCount(productWrapper);
        if (productCount > 0) {
            log.warn("分类存在关联产品，无法删除: id={}, productCount={}", id, productCount);
            throw new ServiceException("该分类存在关联产品，无法删除");
        }

        categoryMapper.deleteById(id);
        log.info("分类删除成功: id={}", id);
    }

    @Override
    public List<ProductCategoryTreeDTO> getCategoryTree() {
        log.info("获取产品分类树");

        LambdaQueryWrapper<OaProductCategory> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(OaProductCategory::getSort)
               .orderByDesc(OaProductCategory::getCreateTime);

        List<OaProductCategory> allCategories = categoryMapper.selectList(wrapper);

        Map<String, List<OaProductCategory>> childrenMap = allCategories.stream()
                .filter(c -> StringUtils.hasText(c.getParentId()))
                .collect(Collectors.groupingBy(OaProductCategory::getParentId));

        List<ProductCategoryTreeDTO> roots = allCategories.stream()
                .filter(c -> !StringUtils.hasText(c.getParentId()) || "0".equals(c.getParentId()))
                .map(category -> buildTreeNode(category, childrenMap))
                .collect(Collectors.toList());

        return roots;
    }

    private ProductCategoryTreeDTO buildTreeNode(OaProductCategory category,
                                                   Map<String, List<OaProductCategory>> childrenMap) {
        ProductCategoryTreeDTO node = new ProductCategoryTreeDTO();
        node.setId(category.getId());
        node.setCategoryName(category.getCategoryName());
        node.setCategoryCode(category.getCategoryCode());
        node.setParentId(category.getParentId());
        node.setSort(category.getSort());
        node.setStatus(category.getStatus());
        node.setIcon(category.getIcon());

        List<OaProductCategory> children = childrenMap.get(category.getId());
        if (children != null && !children.isEmpty()) {
            node.setChildren(children.stream()
                    .map(child -> buildTreeNode(child, childrenMap))
                    .collect(Collectors.toList()));
            node.setHasChildren(true);
        } else {
            node.setChildren(new ArrayList<>());
            node.setHasChildren(false);
        }

        return node;
    }

    // ==================== 字典接口 ====================

    @Override
    public List<DictDTO> getStatusDict() {
        List<DictDTO> dict = new ArrayList<>();

        DictDTO item1 = new DictDTO();
        item1.setLabel("下架");
        item1.setValue("0");
        dict.add(item1);

        DictDTO item2 = new DictDTO();
        item2.setLabel("上架");
        item2.setValue("1");
        dict.add(item2);

        DictDTO item3 = new DictDTO();
        item3.setLabel("待审核");
        item3.setValue("2");
        dict.add(item3);

        return dict;
    }

    @Override
    public List<DictDTO> getTypeDict() {
        List<DictDTO> dict = new ArrayList<>();

        DictDTO item1 = new DictDTO();
        item1.setLabel("实物商品");
        item1.setValue("1");
        dict.add(item1);

        DictDTO item2 = new DictDTO();
        item2.setLabel("虚拟商品");
        item2.setValue("2");
        dict.add(item2);

        DictDTO item3 = new DictDTO();
        item3.setLabel("服务商品");
        item3.setValue("3");
        dict.add(item3);

        return dict;
    }

    // ==================== 私有转换方法 ====================

    private ProductDTO convertToProductDTO(OaProduct product) {
        ProductDTO dto = new ProductDTO();
        dto.setId(product.getId());
        dto.setProductName(product.getProductName());
        dto.setProductCode(product.getProductCode());
        dto.setCategoryId(product.getCategoryIdAsLong());
        dto.setCategoryName(product.getCategoryName());
        dto.setPrice(product.getCurrentPrice());
        dto.setStock(product.getStock());
        dto.setUnit(product.getUnit());
        dto.setCoverImage(product.getImageUrl());
        dto.setDescription(product.getDescription());
        dto.setSort(product.getSort());
        dto.setStatus(product.getStatus());
        dto.setViewCount(product.getSoldCount());
        dto.setSalesCount(product.getSoldCount());
        dto.setRemark(product.getRemarks());
        dto.setCreateBy(product.getCreateBy());
        dto.setCreateTime(product.getCreateTime() != null ? product.getCreateTime().format(DATE_FORMATTER) : null);
        dto.setUpdateBy(product.getUpdateBy());
        dto.setUpdateTime(product.getUpdateTime() != null ? product.getUpdateTime().format(DATE_FORMATTER) : null);
        return dto;
    }

    private ProductCategoryDTO convertToCategoryDTO(OaProductCategory category) {
        ProductCategoryDTO dto = new ProductCategoryDTO();
        dto.setId(category.getId());
        dto.setCategoryName(category.getCategoryName());
        dto.setCategoryCode(category.getCategoryCode());
        dto.setParentId(category.getParentId());
        dto.setLevel(category.getLevel());
        dto.setIcon(category.getIcon());
        dto.setSort(category.getSort());
        dto.setStatus(category.getStatus());
        dto.setDescription(category.getRemarks());
        dto.setCreateBy(category.getCreateBy());
        dto.setCreateTime(category.getCreateTime() != null ? category.getCreateTime().format(DATE_FORMATTER) : null);
        dto.setUpdateBy(category.getUpdateBy());
        dto.setUpdateTime(category.getUpdateTime() != null ? category.getUpdateTime().format(DATE_FORMATTER) : null);
        return dto;
    }
}
