package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmSmsTemplate;
import org.flowengine.crm.domain.query.SmsTemplateQuery;
import org.flowengine.crm.domain.repository.FeCrmSmsTemplateRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmSmsTemplateMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmSmsTemplatePO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmSmsTemplateConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261102-chenweihua
 * 短信模板仓储实现（BP-07）。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 * 统计「模板数量」那一处用 {@code selectMaps} + {@code groupBy}，
 * 是一次聚合查询而不是逐个分类去数。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmSmsTemplateRepositoryImpl implements FeCrmSmsTemplateRepository {

    private final FeCrmSmsTemplateMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限 */
    private static final int LIST_LIMIT = 1000;

    @Override
    public FeCrmSmsTemplate selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmSmsTemplatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmSmsTemplatePO::getId, id)
                .eq(FeCrmSmsTemplatePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmSmsTemplateConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeCrmSmsTemplate> selectPage(int pageNum, int pageSize, SmsTemplateQuery query) {
        LambdaQueryWrapper<FeCrmSmsTemplatePO> wrapper = buildWrapper(query);
        Page<FeCrmSmsTemplatePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmSmsTemplateConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmSmsTemplate> selectList(SmsTemplateQuery query) {
        LambdaQueryWrapper<FeCrmSmsTemplatePO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmSmsTemplateConverter::toDomain)
                .toList();
    }

    @Override
    public Map<Long, Long> countByCategoryIds(List<Long> categoryIds) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            return Map.of();
        }
        QueryWrapper<FeCrmSmsTemplatePO> wrapper = new QueryWrapper<>();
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
    public Long insert(FeCrmSmsTemplate entity) {
        FeCrmSmsTemplatePO po = FeCrmSmsTemplateConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmSmsTemplate entity) {
        return mapper.updateById(FeCrmSmsTemplateConverter.toPO(entity));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmSmsTemplatePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmSmsTemplatePO::getId, id)
                .eq(FeCrmSmsTemplatePO::getDelFlag, NOT_DELETED)
                .set(FeCrmSmsTemplatePO::getDelFlag, DELETED)
                .set(FeCrmSmsTemplatePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /** 查询条件拼装：查询条件为 null 时只保留未删除条件 */
    private LambdaQueryWrapper<FeCrmSmsTemplatePO> buildWrapper(SmsTemplateQuery query) {
        LambdaQueryWrapper<FeCrmSmsTemplatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmSmsTemplatePO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByDesc(FeCrmSmsTemplatePO::getCreateTime);
        }
        wrapper.eq(query.getCategoryId() != null, FeCrmSmsTemplatePO::getCategoryId, query.getCategoryId());
        wrapper.eq(query.getCreateById() != null, FeCrmSmsTemplatePO::getCreateBy, query.getCreateById());
        if (query.getDateStart() != null) {
            wrapper.ge(FeCrmSmsTemplatePO::getCreateTime, query.getDateStart());
        }
        if (query.getDateEnd() != null) {
            wrapper.le(FeCrmSmsTemplatePO::getCreateTime, query.getDateEnd());
        }
        if (StringUtils.isNotBlank(query.getKeyword())) {
            wrapper.like(FeCrmSmsTemplatePO::getTemplateContent, query.getKeyword());
        }
        return wrapper.orderByDesc(FeCrmSmsTemplatePO::getCreateTime);
    }
}
