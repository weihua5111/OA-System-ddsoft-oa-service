package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCompetitor;
import org.flowengine.crm.domain.query.CompetitorQuery;
import org.flowengine.crm.domain.repository.FeCrmCompetitorRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmCompetitorMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmCompetitorPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmCompetitorConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261026-chenweihua
 * 竞争对手仓储实现。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 *
 * <p><b>不做归属人收敛</b>：竞争对手情报是全员共享资料，仓储层按原样过滤，
 * 需要收敛的话由应用层按业务口径决定（契约 §3 未把竞争对手列为归属类资源）。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmCompetitorRepositoryImpl implements FeCrmCompetitorRepository {

    private final FeCrmCompetitorMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：/list 是给下拉框用的，不加上限会把整表拉进内存 */
    private static final int LIST_LIMIT = 1000;

    @Override
    public FeCrmCompetitor selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmCompetitorPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmCompetitorPO::getId, id)
                .eq(FeCrmCompetitorPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmCompetitorConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmCompetitor> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmCompetitorPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmCompetitorPO::getId, ids)
                .eq(FeCrmCompetitorPO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmCompetitor> byId = new LinkedHashMap<>();
        for (FeCrmCompetitorPO po : mapper.selectList(wrapper)) {
            byId.put(po.getId(), FeCrmCompetitorConverter.toDomain(po));
        }
        List<FeCrmCompetitor> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmCompetitor entity = byId.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmCompetitor> selectPage(int pageNum, int pageSize, CompetitorQuery query) {
        LambdaQueryWrapper<FeCrmCompetitorPO> wrapper = buildWrapper(query);
        Page<FeCrmCompetitorPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmCompetitorConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmCompetitor> selectList(CompetitorQuery query) {
        LambdaQueryWrapper<FeCrmCompetitorPO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmCompetitorConverter::toDomain)
                .toList();
    }

    @Override
    public Long insert(FeCrmCompetitor entity) {
        FeCrmCompetitorPO po = FeCrmCompetitorConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmCompetitor entity) {
        return mapper.updateById(FeCrmCompetitorConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmCompetitor> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmCompetitorPO> poList = entities.stream()
                .map(FeCrmCompetitorConverter::toPO)
                .toList();
        return mapper.updateById(poList).stream()
                .mapToInt(result -> result.getUpdateCounts() == null ? 0 : Arrays.stream(result.getUpdateCounts()).sum())
                .sum();
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmCompetitorPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmCompetitorPO::getId, id)
                .eq(FeCrmCompetitorPO::getDelFlag, NOT_DELETED)
                .set(FeCrmCompetitorPO::getDelFlag, DELETED)
                .set(FeCrmCompetitorPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /** 查询条件拼装：日期区间落在创建时间上 */
    private LambdaQueryWrapper<FeCrmCompetitorPO> buildWrapper(CompetitorQuery query) {
        LambdaQueryWrapper<FeCrmCompetitorPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmCompetitorPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByDesc(FeCrmCompetitorPO::getCreateTime).orderByDesc(FeCrmCompetitorPO::getId);
        }
        wrapper.eq(query.getOwnerId() != null, FeCrmCompetitorPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FeCrmCompetitorPO::getDeptId, query.getDeptId())
                .eq(StringUtils.isNotBlank(query.getIndustry()), FeCrmCompetitorPO::getIndustry, query.getIndustry())
                .eq(StringUtils.isNotBlank(query.getScale()), FeCrmCompetitorPO::getScale, query.getScale())
                .eq(StringUtils.isNotBlank(query.getProvince()), FeCrmCompetitorPO::getProvince, query.getProvince())
                .eq(StringUtils.isNotBlank(query.getCity()), FeCrmCompetitorPO::getCity, query.getCity())
                .ge(query.getDateStart() != null, FeCrmCompetitorPO::getCreateTime,
                        query.getDateStart() == null ? null : query.getDateStart().atStartOfDay())
                .le(query.getDateEnd() != null, FeCrmCompetitorPO::getCreateTime,
                        query.getDateEnd() == null ? null : LocalDateTime.of(query.getDateEnd(), LocalTime.MAX))
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w.like(FeCrmCompetitorPO::getCompetitorNo, query.getKeyword())
                        .or().like(FeCrmCompetitorPO::getCompetitorName, query.getKeyword())
                        .or().like(FeCrmCompetitorPO::getIndustry, query.getKeyword())
                        .or().like(FeCrmCompetitorPO::getCity, query.getKeyword()));
        return wrapper.orderByDesc(FeCrmCompetitorPO::getCreateTime).orderByDesc(FeCrmCompetitorPO::getId);
    }
}
