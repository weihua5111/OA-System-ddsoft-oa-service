package org.flowengine.partner.procurement.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderNews;
import org.flowengine.partner.procurement.domain.query.FeTenderNewsQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderNewsRepository;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderNewsPO;
import org.flowengine.partner.procurement.infrastructure.persistence.converter.FeTenderNewsConverter;
import org.flowengine.partner.procurement.infrastructure.persistence.mapper.FeTenderNewsMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 门户资讯仓储实现（06 卷）。20261117-chenweihua：默认 publishAt 倒序；零裸 SQL。
 */
@RequiredArgsConstructor
@Repository
public class FeTenderNewsRepositoryImpl implements FeTenderNewsRepository {

    private final FeTenderNewsMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FeTenderNewsPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("title", FeTenderNewsPO::getTitle),
            Map.entry("tag", FeTenderNewsPO::getTag),
            Map.entry("publishAt", FeTenderNewsPO::getPublishAt),
            Map.entry("createTime", FeTenderNewsPO::getCreateTime)
    );

    @Override
    public FeTenderNews selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderNewsPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderNewsPO::getId, id).eq(FeTenderNewsPO::getDelFlag, NOT_DELETED);
        return FeTenderNewsConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeTenderNews> selectPage(int pageNum, int pageSize, FeTenderNewsQuery query) {
        LambdaQueryWrapper<FeTenderNewsPO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeTenderNewsPO::getId, FeTenderNewsPO::getPublishAt);
        Page<FeTenderNewsPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeTenderNewsConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeTenderNews> selectAll() {
        LambdaQueryWrapper<FeTenderNewsPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderNewsPO::getDelFlag, NOT_DELETED).orderByAsc(FeTenderNewsPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderNewsConverter::toDomain).toList();
    }

    @Override
    public int insert(FeTenderNews entity) {
        FeTenderNewsPO po = FeTenderNewsConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int update(FeTenderNews entity) {
        return mapper.updateById(FeTenderNewsConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FeTenderNewsPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FeTenderNewsPO::getId, ids).eq(FeTenderNewsPO::getDelFlag, NOT_DELETED)
                .set(FeTenderNewsPO::getDelFlag, DELETED)
                .set(FeTenderNewsPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FeTenderNewsPO> buildWrapper(FeTenderNewsQuery query) {
        LambdaQueryWrapper<FeTenderNewsPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderNewsPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getTag()), FeTenderNewsPO::getTag, query.getTag())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FeTenderNewsPO::getTitle, query.getKeyword()));
        return wrapper;
    }
}