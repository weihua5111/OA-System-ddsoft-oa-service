package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmProduct;
import org.flowengine.crm.domain.entity.FeCrmProductCategory;
import org.flowengine.crm.domain.query.ProductQuery;
import org.flowengine.crm.domain.repository.FeCrmProductRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmProductCategoryMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmProductMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmProductCategoryPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmProductPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmProductCategoryConverter;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmProductConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 产品主数据仓储实现。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 *
 * <p><b>显式 del_flag 条件 + 显式逻辑删除</b>：不加 @TableLogic，
 * 逻辑删除走一条带条件的 UPDATE，删错了还能按 del_flag 捞回来排查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmProductRepositoryImpl implements FeCrmProductRepository {

    private final FeCrmProductMapper mapper;
    private final FeCrmProductCategoryMapper categoryMapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：/list 是给下拉框用的，不加上限会把整表拉进内存 */
    private static final int LIST_LIMIT = 1000;

    /** 分类树的行数上限：分类是主数据，条数有限；加上限挡住误查 */
    private static final int CATEGORY_LIMIT = 500;

    @Override
    public FeCrmProduct selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmProductPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmProductPO::getId, id)
                .eq(FeCrmProductPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmProductConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FeCrmProduct selectByProductNo(String productNo) {
        if (StringUtils.isBlank(productNo)) {
            return null;
        }
        LambdaQueryWrapper<FeCrmProductPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmProductPO::getProductNo, productNo.trim())
                .eq(FeCrmProductPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmProductConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeCrmProduct> selectPage(int pageNum, int pageSize, ProductQuery query) {
        LambdaQueryWrapper<FeCrmProductPO> wrapper = buildWrapper(query);
        Page<FeCrmProductPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmProductConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmProduct> selectList(ProductQuery query) {
        LambdaQueryWrapper<FeCrmProductPO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmProductConverter::toDomain)
                .toList();
    }

    @Override
    public Long insert(FeCrmProduct entity) {
        FeCrmProductPO po = FeCrmProductConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmProduct entity) {
        return mapper.updateById(FeCrmProductConverter.toPO(entity));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmProductPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmProductPO::getId, id)
                .eq(FeCrmProductPO::getDelFlag, NOT_DELETED)
                .set(FeCrmProductPO::getDelFlag, DELETED)
                .set(FeCrmProductPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<FeCrmProductCategory> selectCategories() {
        LambdaQueryWrapper<FeCrmProductCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmProductCategoryPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeCrmProductCategoryPO::getCategoryLevel)
                .orderByAsc(FeCrmProductCategoryPO::getSortOrder)
                .orderByAsc(FeCrmProductCategoryPO::getId)
                .last("LIMIT " + CATEGORY_LIMIT);
        return categoryMapper.selectList(wrapper).stream()
                .map(FeCrmProductCategoryConverter::toDomain)
                .toList();
    }

    @Override
    public List<FeCrmProductCategory> selectCategoriesByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmProductCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmProductCategoryPO::getId, ids)
                .eq(FeCrmProductCategoryPO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmProductCategory> byId = new LinkedHashMap<>();
        for (FeCrmProductCategoryPO po : categoryMapper.selectList(wrapper)) {
            byId.putIfAbsent(po.getId(), FeCrmProductCategoryConverter.toDomain(po));
        }
        // 保持入参顺序：批量接口的调用方按入参下标取结果，顺序变了就会张冠李戴
        List<FeCrmProductCategory> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmProductCategory found = byId.get(id);
            if (found != null) {
                ordered.add(found);
            }
        }
        return ordered;
    }

    /** 查询条件拼装：查询条件为 null 时只保留未删除条件 */
    private LambdaQueryWrapper<FeCrmProductPO> buildWrapper(ProductQuery query) {
        LambdaQueryWrapper<FeCrmProductPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmProductPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByAsc(FeCrmProductPO::getProductNo);
        }
        if (query.getCategoryIds() != null && !query.getCategoryIds().isEmpty()) {
            wrapper.in(FeCrmProductPO::getCategoryId, query.getCategoryIds());
        } else {
            wrapper.eq(query.getCategoryId() != null, FeCrmProductPO::getCategoryId, query.getCategoryId());
        }
        wrapper.eq(StringUtils.isNotBlank(query.getStatus()), FeCrmProductPO::getStatus, query.getStatus());
        if (StringUtils.isNotBlank(query.getKeyword())) {
            String keyword = query.getKeyword();
            wrapper.and(w -> w.like(FeCrmProductPO::getProductNo, keyword)
                    .or().like(FeCrmProductPO::getProductName, keyword));
        }
        return wrapper.orderByAsc(FeCrmProductPO::getProductNo);
    }
}
