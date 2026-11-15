package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTag;
import org.flowengine.partner.domain.query.FePartnerTagQuery;
import org.flowengine.partner.domain.repository.FePartnerTagRepository;
import org.flowengine.partner.infrastructure.mapper.FePartnerTagMapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerTagPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerTagConverter;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 伙伴标签仓储实现。
 * 20261115-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）。
 * 默认排序按 name 升序 + id 升序；指定排序字段时走白名单。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerTagRepositoryImpl implements FePartnerTagRepository {

    private final FePartnerTagMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerTagPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("name", FePartnerTagPO::getName),
            Map.entry("createTime", FePartnerTagPO::getCreateTime)
    );

    @Override
    public FePartnerTag selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerTagPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerTagPO::getId, id)
                .eq(FePartnerTagPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerTagConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerTag> selectPage(int pageNum, int pageSize, FePartnerTagQuery query) {
        LambdaQueryWrapper<FePartnerTagPO> wrapper = buildWrapper(query);
        String sort = query == null ? null : query.getSort();
        if (StringUtils.isBlank(sort)) {
            wrapper.orderByAsc(FePartnerTagPO::getName).orderByAsc(FePartnerTagPO::getId);
        } else {
            PartnerSortSupport.apply(wrapper, sort, query.getOrderDirection(), SORT_WHITELIST,
                    FePartnerTagPO::getId, FePartnerTagPO::getName);
        }
        Page<FePartnerTagPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerTagConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FePartnerTag entity) {
        FePartnerTagPO po = FePartnerTagConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerTag entity) {
        return mapper.updateById(FePartnerTagConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerTagPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerTagPO::getId, ids)
                .eq(FePartnerTagPO::getDelFlag, NOT_DELETED)
                .set(FePartnerTagPO::getDelFlag, DELETED)
                .set(FePartnerTagPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public long countByName(String name, Long excludeId) {
        if (StringUtils.isBlank(name)) {
            return 0L;
        }
        LambdaQueryWrapper<FePartnerTagPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerTagPO::getName, name)
                .eq(FePartnerTagPO::getDelFlag, NOT_DELETED)
                .ne(excludeId != null, FePartnerTagPO::getId, excludeId);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    private LambdaQueryWrapper<FePartnerTagPO> buildWrapper(FePartnerTagQuery query) {
        LambdaQueryWrapper<FePartnerTagPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerTagPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.like(StringUtils.isNotBlank(query.getKeyword()), FePartnerTagPO::getName, query.getKeyword());
        return wrapper;
    }
}