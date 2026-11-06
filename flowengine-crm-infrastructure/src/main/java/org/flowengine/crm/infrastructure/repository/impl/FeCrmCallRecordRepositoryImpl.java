package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCallRecord;
import org.flowengine.crm.domain.query.CallRecordQuery;
import org.flowengine.crm.domain.repository.FeCrmCallRecordRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmCallRecordMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmCallRecordPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmCallRecordConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261026-chenweihua
 * 通话记录仓储实现。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 *
 * <p><b>显式 del_flag 条件 + 显式逻辑删除</b>：不加 @TableLogic，
 * 逻辑删除走一条带条件的 UPDATE，删错了还能按 del_flag 捞回来排查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmCallRecordRepositoryImpl implements FeCrmCallRecordRepository {

    private final FeCrmCallRecordMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：/list 是给下拉框用的，不加上限会把整表拉进内存 */
    private static final int LIST_LIMIT = 1000;

    @Override
    public FeCrmCallRecord selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmCallRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmCallRecordPO::getId, id)
                .eq(FeCrmCallRecordPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmCallRecordConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmCallRecord> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmCallRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmCallRecordPO::getId, ids)
                .eq(FeCrmCallRecordPO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmCallRecord> byId = new LinkedHashMap<>();
        for (FeCrmCallRecordPO po : mapper.selectList(wrapper)) {
            byId.put(po.getId(), FeCrmCallRecordConverter.toDomain(po));
        }
        List<FeCrmCallRecord> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmCallRecord entity = byId.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmCallRecord> selectPage(int pageNum, int pageSize, CallRecordQuery query) {
        LambdaQueryWrapper<FeCrmCallRecordPO> wrapper = buildWrapper(query);
        Page<FeCrmCallRecordPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmCallRecordConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmCallRecord> selectList(CallRecordQuery query) {
        LambdaQueryWrapper<FeCrmCallRecordPO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmCallRecordConverter::toDomain)
                .toList();
    }

    @Override
    public Long insert(FeCrmCallRecord entity) {
        FeCrmCallRecordPO po = FeCrmCallRecordConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmCallRecord entity) {
        return mapper.updateById(FeCrmCallRecordConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmCallRecord> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmCallRecordPO> poList = entities.stream()
                .map(FeCrmCallRecordConverter::toPO)
                .toList();
        return mapper.updateById(poList).stream()
                .mapToInt(result -> result.getUpdateCounts() == null ? 0 : Arrays.stream(result.getUpdateCounts()).sum())
                .sum();
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmCallRecordPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmCallRecordPO::getId, id)
                .eq(FeCrmCallRecordPO::getDelFlag, NOT_DELETED)
                .set(FeCrmCallRecordPO::getDelFlag, DELETED)
                .set(FeCrmCallRecordPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /**
     * 查询条件拼装：查询条件为 null 时只保留未删除条件。
     * 20261026-chenweihua：日期区间落在通话时间上 —— 这一列是通话记录的业务时刻且有索引，
     * 「某段时间内打了多少通电话」是这张表最主要的用法。
     * 20261106-chenweihua：ownerId 命中 caller_id —— 主叫人就是这条通话的归属人，
     * 不接这个条件，通话记录列表在任何口径下都是全量。
     */
    private LambdaQueryWrapper<FeCrmCallRecordPO> buildWrapper(CallRecordQuery query) {
        LambdaQueryWrapper<FeCrmCallRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmCallRecordPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByDesc(FeCrmCallRecordPO::getCallTime).orderByDesc(FeCrmCallRecordPO::getId);
        }
        wrapper.eq(StringUtils.isNotBlank(query.getBizType()), FeCrmCallRecordPO::getBizType, query.getBizType())
                .eq(query.getBizId() != null, FeCrmCallRecordPO::getBizId, query.getBizId())
                .eq(StringUtils.isNotBlank(query.getDirection()), FeCrmCallRecordPO::getDirection, query.getDirection())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeCrmCallRecordPO::getStatus, query.getStatus())
                .eq(query.getOwnerId() != null, FeCrmCallRecordPO::getCallerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FeCrmCallRecordPO::getDeptId, query.getDeptId())
                .ge(query.getDateStart() != null, FeCrmCallRecordPO::getCallTime, query.getDateStart() == null ? null : query.getDateStart().atStartOfDay())
                .lt(query.getDateEnd() != null, FeCrmCallRecordPO::getCallTime,
                        query.getDateEnd() == null ? null : query.getDateEnd().plusDays(1).atStartOfDay())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w.like(FeCrmCallRecordPO::getCallNo, query.getKeyword())
                        .or().like(FeCrmCallRecordPO::getBizName, query.getKeyword())
                        .or().like(FeCrmCallRecordPO::getCallerName, query.getKeyword())
                        .or().like(FeCrmCallRecordPO::getCalleePhone, query.getKeyword()));
        return wrapper.orderByDesc(FeCrmCallRecordPO::getCallTime).orderByDesc(FeCrmCallRecordPO::getId);
    }
}
