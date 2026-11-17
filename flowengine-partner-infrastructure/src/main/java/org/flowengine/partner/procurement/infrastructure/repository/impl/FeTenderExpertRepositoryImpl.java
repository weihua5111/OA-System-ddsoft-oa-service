package org.flowengine.partner.procurement.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderExpert;
import org.flowengine.partner.procurement.domain.query.FeTenderExpertQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderExpertRepository;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderExpertPO;
import org.flowengine.partner.procurement.infrastructure.persistence.converter.FeTenderExpertConverter;
import org.flowengine.partner.procurement.infrastructure.persistence.mapper.FeTenderExpertMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 评标专家仓储实现（06 卷）。20261117-chenweihua：selectAll 供抽取洗牌/专家数/冲突回避率指标；零裸 SQL。
 */
@RequiredArgsConstructor
@Repository
public class FeTenderExpertRepositoryImpl implements FeTenderExpertRepository {

    private final FeTenderExpertMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FeTenderExpertPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("name", FeTenderExpertPO::getName),
            Map.entry("status", FeTenderExpertPO::getStatus),
            Map.entry("drawCount", FeTenderExpertPO::getDrawCount),
            Map.entry("createTime", FeTenderExpertPO::getCreateTime)
    );

    @Override
    public FeTenderExpert selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderExpertPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderExpertPO::getId, id).eq(FeTenderExpertPO::getDelFlag, NOT_DELETED);
        return FeTenderExpertConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeTenderExpert> selectPage(int pageNum, int pageSize, FeTenderExpertQuery query) {
        LambdaQueryWrapper<FeTenderExpertPO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeTenderExpertPO::getId, FeTenderExpertPO::getCreateTime);
        Page<FeTenderExpertPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeTenderExpertConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeTenderExpert> selectAll() {
        LambdaQueryWrapper<FeTenderExpertPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderExpertPO::getDelFlag, NOT_DELETED).orderByAsc(FeTenderExpertPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderExpertConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderExpert> selectByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderExpertPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderExpertPO::getDelFlag, NOT_DELETED).in(FeTenderExpertPO::getId, ids)
                .orderByAsc(FeTenderExpertPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderExpertConverter::toDomain).toList();
    }

    @Override
    public int insert(FeTenderExpert entity) {
        FeTenderExpertPO po = FeTenderExpertConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int update(FeTenderExpert entity) {
        return mapper.updateById(FeTenderExpertConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FeTenderExpertPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FeTenderExpertPO::getId, ids).eq(FeTenderExpertPO::getDelFlag, NOT_DELETED)
                .set(FeTenderExpertPO::getDelFlag, DELETED)
                .set(FeTenderExpertPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FeTenderExpertPO> buildWrapper(FeTenderExpertQuery query) {
        LambdaQueryWrapper<FeTenderExpertPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderExpertPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getStatus()), FeTenderExpertPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getMajor()), FeTenderExpertPO::getMajor, query.getMajor())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FeTenderExpertPO::getName, query.getKeyword())
                        .or().like(FeTenderExpertPO::getOrg, query.getKeyword()));
        return wrapper;
    }
}