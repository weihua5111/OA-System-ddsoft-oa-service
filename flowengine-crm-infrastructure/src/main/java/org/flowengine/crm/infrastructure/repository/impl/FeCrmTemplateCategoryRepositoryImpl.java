package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmTemplateCategory;
import org.flowengine.crm.domain.query.TemplateCategoryQuery;
import org.flowengine.crm.domain.repository.FeCrmTemplateCategoryRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmTemplateCategoryMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmTemplateCategoryPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmTemplateCategoryConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 模板分类仓储实现（BP-07）。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 *
 * <p><b>显式 del_flag 条件 + 显式逻辑删除</b>：不加 @TableLogic，
 * 逻辑删除走一条带条件的 UPDATE，删错了还能按 del_flag 捞回来排查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmTemplateCategoryRepositoryImpl implements FeCrmTemplateCategoryRepository {

    private final FeCrmTemplateCategoryMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：分类是主数据，条数有限；加上限挡住误查 */
    private static final int LIST_LIMIT = 500;

    @Override
    public FeCrmTemplateCategory selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmTemplateCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmTemplateCategoryPO::getId, id)
                .eq(FeCrmTemplateCategoryPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmTemplateCategoryConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FeCrmTemplateCategory selectByName(String categoryName, String categoryType) {
        if (StringUtils.isBlank(categoryName)) {
            return null;
        }
        LambdaQueryWrapper<FeCrmTemplateCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmTemplateCategoryPO::getCategoryName, categoryName)
                .eq(StringUtils.isNotBlank(categoryType), FeCrmTemplateCategoryPO::getCategoryType, categoryType)
                .eq(FeCrmTemplateCategoryPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmTemplateCategoryConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeCrmTemplateCategory> selectPage(int pageNum, int pageSize, TemplateCategoryQuery query) {
        LambdaQueryWrapper<FeCrmTemplateCategoryPO> wrapper = buildWrapper(query);
        Page<FeCrmTemplateCategoryPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmTemplateCategoryConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmTemplateCategory> selectList(TemplateCategoryQuery query) {
        LambdaQueryWrapper<FeCrmTemplateCategoryPO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmTemplateCategoryConverter::toDomain)
                .toList();
    }

    @Override
    public List<FeCrmTemplateCategory> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmTemplateCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmTemplateCategoryPO::getId, ids)
                .eq(FeCrmTemplateCategoryPO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmTemplateCategory> byId = new LinkedHashMap<>();
        for (FeCrmTemplateCategoryPO po : mapper.selectList(wrapper)) {
            byId.putIfAbsent(po.getId(), FeCrmTemplateCategoryConverter.toDomain(po));
        }
        // 保持入参顺序：批量接口的调用方按入参下标取结果，顺序变了就会张冠李戴
        List<FeCrmTemplateCategory> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmTemplateCategory found = byId.get(id);
            if (found != null) {
                ordered.add(found);
            }
        }
        return ordered;
    }

    @Override
    public Long insert(FeCrmTemplateCategory entity) {
        FeCrmTemplateCategoryPO po = FeCrmTemplateCategoryConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmTemplateCategory entity) {
        return mapper.updateById(FeCrmTemplateCategoryConverter.toPO(entity));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmTemplateCategoryPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmTemplateCategoryPO::getId, id)
                .eq(FeCrmTemplateCategoryPO::getDelFlag, NOT_DELETED)
                .set(FeCrmTemplateCategoryPO::getDelFlag, DELETED)
                .set(FeCrmTemplateCategoryPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /** 查询条件拼装：查询条件为 null 时只保留未删除条件 */
    private LambdaQueryWrapper<FeCrmTemplateCategoryPO> buildWrapper(TemplateCategoryQuery query) {
        LambdaQueryWrapper<FeCrmTemplateCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmTemplateCategoryPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByAsc(FeCrmTemplateCategoryPO::getSortOrder)
                    .orderByAsc(FeCrmTemplateCategoryPO::getId);
        }
        wrapper.eq(StringUtils.isNotBlank(query.getCategoryType()),
                FeCrmTemplateCategoryPO::getCategoryType, query.getCategoryType());
        wrapper.eq(StringUtils.isNotBlank(query.getEnabled()),
                FeCrmTemplateCategoryPO::getEnabled, query.getEnabled());
        if (StringUtils.isNotBlank(query.getKeyword())) {
            wrapper.like(FeCrmTemplateCategoryPO::getCategoryName, query.getKeyword());
        }
        return wrapper.orderByAsc(FeCrmTemplateCategoryPO::getSortOrder)
                .orderByAsc(FeCrmTemplateCategoryPO::getId);
    }
}
