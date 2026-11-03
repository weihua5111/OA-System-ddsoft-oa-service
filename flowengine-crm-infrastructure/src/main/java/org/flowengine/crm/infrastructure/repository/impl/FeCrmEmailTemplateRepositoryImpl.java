package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmEmailTemplate;
import org.flowengine.crm.domain.query.EmailTemplateQuery;
import org.flowengine.crm.domain.repository.FeCrmEmailTemplateRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmEmailTemplateMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmEmailTemplatePO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmEmailTemplateConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261102-chenweihua
 * 邮件模板仓储实现（BP-07）。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmEmailTemplateRepositoryImpl implements FeCrmEmailTemplateRepository {

    private final FeCrmEmailTemplateMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限 */
    private static final int LIST_LIMIT = 1000;

    @Override
    public FeCrmEmailTemplate selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmEmailTemplatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmEmailTemplatePO::getId, id)
                .eq(FeCrmEmailTemplatePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmEmailTemplateConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeCrmEmailTemplate> selectPage(int pageNum, int pageSize, EmailTemplateQuery query) {
        LambdaQueryWrapper<FeCrmEmailTemplatePO> wrapper = buildWrapper(query);
        Page<FeCrmEmailTemplatePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmEmailTemplateConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmEmailTemplate> selectList(EmailTemplateQuery query) {
        LambdaQueryWrapper<FeCrmEmailTemplatePO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmEmailTemplateConverter::toDomain)
                .toList();
    }

    @Override
    public Map<Long, Long> countByCategoryIds(List<Long> categoryIds) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            return Map.of();
        }
        QueryWrapper<FeCrmEmailTemplatePO> wrapper = new QueryWrapper<>();
        wrapper.select("category_id", "COUNT(1) AS cnt");
        wrapper.eq("del_flag", NOT_DELETED);
        wrapper.in("category_id", categoryIds);
        wrapper.groupBy("category_id");
        Map<Long, Long> counts = new LinkedHashMap<>();
        for (Map<String, Object> row : mapper.selectMaps(wrapper)) {
            Object categoryId = row.get("category_id");
            Object cnt = row.get("cnt");
            if (categoryId == null || cnt == null) {
                continue;
            }
            counts.put(((Number) categoryId).longValue(), ((Number) cnt).longValue());
        }
        return counts;
    }

    @Override
    public Long insert(FeCrmEmailTemplate entity) {
        FeCrmEmailTemplatePO po = FeCrmEmailTemplateConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmEmailTemplate entity) {
        return mapper.updateById(FeCrmEmailTemplateConverter.toPO(entity));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmEmailTemplatePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmEmailTemplatePO::getId, id)
                .eq(FeCrmEmailTemplatePO::getDelFlag, NOT_DELETED)
                .set(FeCrmEmailTemplatePO::getDelFlag, DELETED)
                .set(FeCrmEmailTemplatePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /** 查询条件拼装：查询条件为 null 时只保留未删除条件 */
    private LambdaQueryWrapper<FeCrmEmailTemplatePO> buildWrapper(EmailTemplateQuery query) {
        LambdaQueryWrapper<FeCrmEmailTemplatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmEmailTemplatePO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByDesc(FeCrmEmailTemplatePO::getCreateTime);
        }
        wrapper.eq(query.getCategoryId() != null, FeCrmEmailTemplatePO::getCategoryId, query.getCategoryId());
        wrapper.eq(query.getCreateById() != null, FeCrmEmailTemplatePO::getCreateBy, query.getCreateById());
        if (query.getDateStart() != null) {
            wrapper.ge(FeCrmEmailTemplatePO::getCreateTime, query.getDateStart());
        }
        if (query.getDateEnd() != null) {
            wrapper.le(FeCrmEmailTemplatePO::getCreateTime, query.getDateEnd());
        }
        if (StringUtils.isNotBlank(query.getKeyword())) {
            wrapper.like(FeCrmEmailTemplatePO::getTemplateTitle, query.getKeyword());
        }
        return wrapper.orderByDesc(FeCrmEmailTemplatePO::getCreateTime);
    }
}
