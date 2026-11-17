package org.flowengine.partner.procurement.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.query.FeTenderLotQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderLotPO;
import org.flowengine.partner.procurement.infrastructure.persistence.converter.FeTenderLotConverter;
import org.flowengine.partner.procurement.infrastructure.persistence.mapper.FeTenderLotMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 标段仓储实现（06 卷）。20261117-chenweihua：显式 del_flag；selectByProjectId(s) 供项目详情聚合；零裸 SQL。
 */
@RequiredArgsConstructor
@Repository
public class FeTenderLotRepositoryImpl implements FeTenderLotRepository {

    private final FeTenderLotMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FeTenderLotPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("lotNo", FeTenderLotPO::getLotNo),
            Map.entry("title", FeTenderLotPO::getTitle),
            Map.entry("budget", FeTenderLotPO::getBudget),
            Map.entry("cap", FeTenderLotPO::getCap),
            Map.entry("status", FeTenderLotPO::getStatus),
            Map.entry("registerDeadline", FeTenderLotPO::getRegisterDeadline),
            Map.entry("bidDeadline", FeTenderLotPO::getBidDeadline),
            Map.entry("createTime", FeTenderLotPO::getCreateTime)
    );

    @Override
    public FeTenderLot selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderLotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderLotPO::getId, id).eq(FeTenderLotPO::getDelFlag, NOT_DELETED);
        return FeTenderLotConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeTenderLot> selectPage(int pageNum, int pageSize, FeTenderLotQuery query) {
        LambdaQueryWrapper<FeTenderLotPO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeTenderLotPO::getId, FeTenderLotPO::getCreateTime);
        Page<FeTenderLotPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeTenderLotConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeTenderLot> selectAll() {
        LambdaQueryWrapper<FeTenderLotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderLotPO::getDelFlag, NOT_DELETED).orderByAsc(FeTenderLotPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderLotConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderLot> selectByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderLotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderLotPO::getDelFlag, NOT_DELETED).in(FeTenderLotPO::getId, ids)
                .orderByAsc(FeTenderLotPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderLotConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderLot> selectByProjectId(Long projectId) {
        if (projectId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderLotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderLotPO::getDelFlag, NOT_DELETED).eq(FeTenderLotPO::getProjectId, projectId)
                .orderByAsc(FeTenderLotPO::getLotNo).orderByAsc(FeTenderLotPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderLotConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderLot> selectByProjectIds(Collection<Long> projectIds) {
        if (projectIds == null || projectIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderLotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderLotPO::getDelFlag, NOT_DELETED).in(FeTenderLotPO::getProjectId, projectIds)
                .orderByAsc(FeTenderLotPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderLotConverter::toDomain).toList();
    }

    @Override
    public int insert(FeTenderLot entity) {
        FeTenderLotPO po = FeTenderLotConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int update(FeTenderLot entity) {
        return mapper.updateById(FeTenderLotConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FeTenderLotPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FeTenderLotPO::getId, ids).eq(FeTenderLotPO::getDelFlag, NOT_DELETED)
                .set(FeTenderLotPO::getDelFlag, DELETED)
                .set(FeTenderLotPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FeTenderLotPO> buildWrapper(FeTenderLotQuery query) {
        LambdaQueryWrapper<FeTenderLotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderLotPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getProjectId() != null, FeTenderLotPO::getProjectId, query.getProjectId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeTenderLotPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getEvalMethod()), FeTenderLotPO::getEvalMethod, query.getEvalMethod())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FeTenderLotPO::getLotNo, query.getKeyword())
                        .or().like(FeTenderLotPO::getTitle, query.getKeyword()));
        return wrapper;
    }
}