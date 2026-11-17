package org.flowengine.partner.procurement.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.query.FeTenderEvaluationQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderEvaluationRepository;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderEvaluationPO;
import org.flowengine.partner.procurement.infrastructure.persistence.converter.FeTenderEvaluationConverter;
import org.flowengine.partner.procurement.infrastructure.persistence.mapper.FeTenderEvaluationMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 评标仓储实现（06 卷）。20261117-chenweihua：每标段一条（开标后预建）；selectByLotId 非唯一单条用 selectList+findFirst；零裸 SQL。
 */
@RequiredArgsConstructor
@Repository
public class FeTenderEvaluationRepositoryImpl implements FeTenderEvaluationRepository {

    private final FeTenderEvaluationMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FeTenderEvaluationPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("status", FeTenderEvaluationPO::getStatus),
            Map.entry("createTime", FeTenderEvaluationPO::getCreateTime)
    );

    @Override
    public FeTenderEvaluation selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderEvaluationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderEvaluationPO::getId, id).eq(FeTenderEvaluationPO::getDelFlag, NOT_DELETED);
        return FeTenderEvaluationConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeTenderEvaluation> selectPage(int pageNum, int pageSize, FeTenderEvaluationQuery query) {
        LambdaQueryWrapper<FeTenderEvaluationPO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeTenderEvaluationPO::getId, FeTenderEvaluationPO::getCreateTime);
        Page<FeTenderEvaluationPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeTenderEvaluationConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeTenderEvaluation> selectAll() {
        LambdaQueryWrapper<FeTenderEvaluationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderEvaluationPO::getDelFlag, NOT_DELETED).orderByAsc(FeTenderEvaluationPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderEvaluationConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderEvaluation> selectByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderEvaluationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderEvaluationPO::getDelFlag, NOT_DELETED).in(FeTenderEvaluationPO::getId, ids)
                .orderByAsc(FeTenderEvaluationPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderEvaluationConverter::toDomain).toList();
    }

    @Override
    public FeTenderEvaluation selectByLotId(Long lotId) {
        if (lotId == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderEvaluationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderEvaluationPO::getDelFlag, NOT_DELETED).eq(FeTenderEvaluationPO::getLotId, lotId)
                .orderByAsc(FeTenderEvaluationPO::getId);
        return mapper.selectList(wrapper).stream().findFirst()
                .map(FeTenderEvaluationConverter::toDomain).orElse(null);
    }

    @Override
    public List<FeTenderEvaluation> selectByLotIds(Collection<Long> lotIds) {
        if (lotIds == null || lotIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderEvaluationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderEvaluationPO::getDelFlag, NOT_DELETED).in(FeTenderEvaluationPO::getLotId, lotIds)
                .orderByAsc(FeTenderEvaluationPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderEvaluationConverter::toDomain).toList();
    }

    @Override
    public int insert(FeTenderEvaluation entity) {
        FeTenderEvaluationPO po = FeTenderEvaluationConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int update(FeTenderEvaluation entity) {
        return mapper.updateById(FeTenderEvaluationConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FeTenderEvaluationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FeTenderEvaluationPO::getId, ids).eq(FeTenderEvaluationPO::getDelFlag, NOT_DELETED)
                .set(FeTenderEvaluationPO::getDelFlag, DELETED)
                .set(FeTenderEvaluationPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FeTenderEvaluationPO> buildWrapper(FeTenderEvaluationQuery query) {
        LambdaQueryWrapper<FeTenderEvaluationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderEvaluationPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getProjectId() != null, FeTenderEvaluationPO::getProjectId, query.getProjectId())
                .eq(query.getLotId() != null, FeTenderEvaluationPO::getLotId, query.getLotId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeTenderEvaluationPO::getStatus, query.getStatus());
        return wrapper;
    }
}