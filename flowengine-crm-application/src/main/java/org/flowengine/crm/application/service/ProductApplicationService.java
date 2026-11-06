package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.api.vo.CrmProductCategoryTreeVO;
import org.flowengine.crm.application.cmd.ProductCmd;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmProduct;
import org.flowengine.crm.domain.entity.FeCrmProductCategory;
import org.flowengine.crm.domain.query.ProductQuery;
import org.flowengine.crm.domain.repository.FeCrmProductRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20261031-chenweihua
 * 产品主数据应用服务。
 *
 * <p><b>只注入 Repository 端口</b>（规范 R4）：出现任何持久化实现字段即违规。
 *
 * <p><b>没有事务</b>：产品的增删改都是单表写入，包一层事务不带来额外收益。
 *
 * <p><b>列表不按登录人收敛</b>（20261106-chenweihua 审计 C-2 豁免档）：产品是主数据，
 * 商机与订单都要从同一份目录里选；表里没有归属人 / 部门列，只有 create_by（录入人），
 * 按录入人收敛会让商机与订单选不到别人维护的产品，等于逼着每个人各建一份重复目录
 * （同编号只靠库侧的 uk_crm_product_no 拦，服务层没有重复校验）。
 */
@Slf4j
@Service("crmProductApplicationService")
@RequiredArgsConstructor
public class ProductApplicationService {

    private final FeCrmProductRepository productRepository;

    /** 逻辑删除标记：0 有效 */
    private static final String NOT_DELETED = "0";

    /** 默认状态：启用 */
    private static final String DEFAULT_STATUS = "active";

    /** 分页上限：产品目录是主数据，条数有限 */
    private static final int PAGE_LIMIT = 200;

    /** 产品分页 */
    public PageResult<FeCrmProduct> page(int pageNum, int pageSize, ProductQuery query) {
        int safePage = Math.max(pageNum, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), PAGE_LIMIT);
        ProductQuery effective = prepare(query);
        PageResult<FeCrmProduct> result = productRepository.selectPage(safePage, safeSize, effective);
        fillCategoryName(result.getRows());
        return result;
    }

    /** 产品列表（下拉选择用） */
    public List<FeCrmProduct> list(ProductQuery query) {
        List<FeCrmProduct> rows = productRepository.selectList(prepare(query));
        fillCategoryName(rows);
        return rows;
    }

    /**
     * 产品分类树。
     *
     * <p>整棵树一次给前端：分类是主数据，条数有限，
     * 比「点一级再发一次请求拿子级」少一半往返。
     */
    public List<CrmProductCategoryTreeVO> categoryTree() {
        List<FeCrmProductCategory> categories = productRepository.selectCategories();
        Map<Long, CrmProductCategoryTreeVO> nodes = new LinkedHashMap<>();
        for (FeCrmProductCategory category : categories) {
            CrmProductCategoryTreeVO node = new CrmProductCategoryTreeVO();
            node.setId(category.getId());
            node.setCategoryNo(category.getCategoryNo());
            node.setCategoryName(category.getCategoryName());
            node.setCategoryLevel(category.getCategoryLevel());
            nodes.put(category.getId(), node);
        }
        List<CrmProductCategoryTreeVO> roots = new ArrayList<>();
        for (FeCrmProductCategory category : categories) {
            CrmProductCategoryTreeVO node = nodes.get(category.getId());
            CrmProductCategoryTreeVO parent = category.getParentId() == null
                    ? null
                    : nodes.get(category.getParentId());
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    /**
     * 分类及其所有下级分类的 id。
     *
     * <p>点一级分类时右侧要看到它下面**全部**产品（不只是直属分类的产品），
     * 所以查询条件里带的是「自己 + 所有后代」。
     */
    public List<Long> descendantCategoryIds(Long categoryId) {
        if (categoryId == null) {
            return List.of();
        }
        List<FeCrmProductCategory> categories = productRepository.selectCategories();
        Set<Long> collected = new LinkedHashSet<>();
        collected.add(categoryId);
        boolean changed = true;
        while (changed) {
            changed = false;
            for (FeCrmProductCategory category : categories) {
                Long parentId = category.getParentId();
                if (parentId != null && collected.contains(parentId) && collected.add(category.getId())) {
                    changed = true;
                }
            }
        }
        return List.copyOf(collected);
    }

    /** 新建产品 */
    public Long create(ProductCmd cmd) {
        validate(cmd);
        FeCrmProduct entity = toEntity(cmd);
        entity.setStatus(cmd.getStatus() == null ? DEFAULT_STATUS : cmd.getStatus());
        entity.setDelFlag(NOT_DELETED);
        return productRepository.insert(entity);
    }

    /** 修改产品 */
    public void update(ProductCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("产品主键不能为空");
        }
        FeCrmProduct existing = productRepository.selectById(cmd.getId());
        if (existing == null) {
            throw new ServiceException("产品不存在或已删除");
        }
        validate(cmd);
        FeCrmProduct entity = toEntity(cmd);
        entity.setId(cmd.getId());
        productRepository.update(entity);
    }

    /** 删除产品（逻辑删除） */
    public void remove(Long id) {
        if (id == null) {
            throw new ServiceException("产品主键不能为空");
        }
        productRepository.deleteById(id);
    }

    /** 查询条件补齐：把「分类 id」换算成「分类 id + 所有下级」 */
    private ProductQuery prepare(ProductQuery query) {
        if (query == null) {
            return new ProductQuery();
        }
        if (query.getCategoryId() != null && (query.getCategoryIds() == null || query.getCategoryIds().isEmpty())) {
            query.setCategoryIds(descendantCategoryIds(query.getCategoryId()));
        }
        return query;
    }

    /** 回填分类名：产品表只冗余了分类 id，名称在分类表里 */
    private void fillCategoryName(List<FeCrmProduct> products) {
        if (products == null || products.isEmpty()) {
            return;
        }
        Set<Long> categoryIds = new LinkedHashSet<>();
        for (FeCrmProduct product : products) {
            if (product.getCategoryId() != null) {
                categoryIds.add(product.getCategoryId());
            }
        }
        if (categoryIds.isEmpty()) {
            return;
        }
        Map<Long, String> nameById = new LinkedHashMap<>();
        for (FeCrmProductCategory category : productRepository.selectCategoriesByIds(List.copyOf(categoryIds))) {
            nameById.put(category.getId(), category.getCategoryName());
        }
        for (FeCrmProduct product : products) {
            product.setCategoryName(nameById.get(product.getCategoryId()));
        }
    }

    /** 必填校验 */
    private void validate(ProductCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("产品参数不能为空");
        }
        if (StringUtils.isBlank(cmd.getProductName())) {
            throw new ServiceException("产品名称不能为空");
        }
    }

    /** 入参转领域实体 */
    private FeCrmProduct toEntity(ProductCmd cmd) {
        FeCrmProduct entity = new FeCrmProduct();
        entity.setProductNo(cmd.getProductNo());
        entity.setProductName(cmd.getProductName());
        entity.setCategoryId(cmd.getCategoryId());
        entity.setUnit(cmd.getUnit());
        entity.setStandardPrice(cmd.getStandardPrice() == null ? BigDecimal.ZERO : cmd.getStandardPrice());
        entity.setCostPrice(cmd.getCostPrice() == null ? BigDecimal.ZERO : cmd.getCostPrice());
        entity.setSpec(cmd.getSpec());
        entity.setStatus(cmd.getStatus());
        entity.setRemark(cmd.getRemark());
        return entity;
    }
}
