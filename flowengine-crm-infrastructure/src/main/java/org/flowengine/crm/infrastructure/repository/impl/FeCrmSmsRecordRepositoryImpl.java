package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmSmsRecord;
import org.flowengine.crm.domain.query.SmsRecordQuery;
import org.flowengine.crm.domain.repository.FeCrmSmsRecordRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmSmsRecordMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmSmsRecordPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmSmsRecordConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261026-chenweihua
 * 短信记录仓储实现。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 *
 * <p><b>显式 del_flag 条件 + 显式逻辑删除</b>：不加 @TableLogic，
 * 逻辑删除走一条带条件的 UPDATE，删错了还能按 del_flag 捞回来排查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmSmsRecordRepositoryImpl implements FeCrmSmsRecordRepository {

    private final FeCrmSmsRecordMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：/list 是给下拉框用的，不加上限会把整表拉进内存 */
    private static final int LIST_LIMIT = 1000;

    @Override
    public FeCrmSmsRecord selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmSmsRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmSmsRecordPO::getId, id)
                .eq(FeCrmSmsRecordPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmSmsRecordConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmSmsRecord> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmSmsRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmSmsRecordPO::getId, ids)
                .eq(FeCrmSmsRecordPO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmSmsRecord> byId = new LinkedHashMap<>();
        for (FeCrmSmsRecordPO po : mapper.selectList(wrapper)) {
            byId.put(po.getId(), FeCrmSmsRecordConverter.toDomain(po));
        }
        List<FeCrmSmsRecord> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmSmsRecord entity = byId.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmSmsRecord> selectPage(int pageNum, int pageSize, SmsRecordQuery query) {
        LambdaQueryWrapper<FeCrmSmsRecordPO> wrapper = buildWrapper(query);
        Page<FeCrmSmsRecordPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmSmsRecordConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmSmsRecord> selectList(SmsRecordQuery query) {
        LambdaQueryWrapper<FeCrmSmsRecordPO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmSmsRecordConverter::toDomain)
                .toList();
    }

    @Override
    public Long insert(FeCrmSmsRecord entity) {
        FeCrmSmsRecordPO po = FeCrmSmsRecordConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmSmsRecord entity) {
        return mapper.updateById(FeCrmSmsRecordConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmSmsRecord> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmSmsRecordPO> poList = entities.stream()
                .map(FeCrmSmsRecordConverter::toPO)
                .toList();
        return mapper.updateById(poList).stream()
                .mapToInt(result -> result.getUpdateCounts() == null ? 0 : Arrays.stream(result.getUpdateCounts()).sum())
                .sum();
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmSmsRecordPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmSmsRecordPO::getId, id)
                .eq(FeCrmSmsRecordPO::getDelFlag, NOT_DELETED)
                .set(FeCrmSmsRecordPO::getDelFlag, DELETED)
                .set(FeCrmSmsRecordPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /**
     * 查询条件拼装：查询条件为 null 时只保留未删除条件。
     * 20261026-chenweihua：日期区间落在发送时间上 —— 这一列是短信记录的业务时刻且有索引，
     * 「某段时间发了多少条短信」是这张表最主要的用法。
     */
    private LambdaQueryWrapper<FeCrmSmsRecordPO> buildWrapper(SmsRecordQuery query) {
        LambdaQueryWrapper<FeCrmSmsRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmSmsRecordPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByDesc(FeCrmSmsRecordPO::getSendTime).orderByDesc(FeCrmSmsRecordPO::getId);
        }
        wrapper.eq(StringUtils.isNotBlank(query.getBizType()), FeCrmSmsRecordPO::getBizType, query.getBizType())
                .eq(query.getBizId() != null, FeCrmSmsRecordPO::getBizId, query.getBizId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeCrmSmsRecordPO::getStatus, query.getStatus())
                .eq(query.getCreatorId() != null, FeCrmSmsRecordPO::getCreatorId, query.getCreatorId())
                .eq(query.getDeptId() != null, FeCrmSmsRecordPO::getDeptId, query.getDeptId())
                .ge(query.getDateStart() != null, FeCrmSmsRecordPO::getSendTime, query.getDateStart() == null ? null : query.getDateStart().atStartOfDay())
                .lt(query.getDateEnd() != null, FeCrmSmsRecordPO::getSendTime,
                        query.getDateEnd() == null ? null : query.getDateEnd().plusDays(1).atStartOfDay())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w.like(FeCrmSmsRecordPO::getReceiverPhone, query.getKeyword())
                        .or().like(FeCrmSmsRecordPO::getBizName, query.getKeyword()));
        return wrapper.orderByDesc(FeCrmSmsRecordPO::getSendTime).orderByDesc(FeCrmSmsRecordPO::getId);
    }
}
