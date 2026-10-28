package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmExportRecord;
import org.flowengine.crm.domain.query.ExportRecordQuery;
import org.flowengine.crm.domain.repository.FeCrmExportRecordRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmExportRecordMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmExportRecordPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmExportRecordConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261026-chenweihua
 * 导出记录仓储实现。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 *
 * <p><b>显式 del_flag 条件 + 显式逻辑删除</b>：不加 @TableLogic，
 * 逻辑删除走一条带条件的 UPDATE，删错了还能按 del_flag 捞回来排查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmExportRecordRepositoryImpl implements FeCrmExportRecordRepository {

    private final FeCrmExportRecordMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：/list 是给下拉框用的，不加上限会把整表拉进内存 */
    private static final int LIST_LIMIT = 1000;

    @Override
    public FeCrmExportRecord selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmExportRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmExportRecordPO::getId, id)
                .eq(FeCrmExportRecordPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmExportRecordConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmExportRecord> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmExportRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmExportRecordPO::getId, ids)
                .eq(FeCrmExportRecordPO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmExportRecord> byId = new LinkedHashMap<>();
        for (FeCrmExportRecordPO po : mapper.selectList(wrapper)) {
            byId.put(po.getId(), FeCrmExportRecordConverter.toDomain(po));
        }
        List<FeCrmExportRecord> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmExportRecord entity = byId.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmExportRecord> selectPage(int pageNum, int pageSize, ExportRecordQuery query) {
        LambdaQueryWrapper<FeCrmExportRecordPO> wrapper = buildWrapper(query);
        Page<FeCrmExportRecordPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmExportRecordConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmExportRecord> selectList(ExportRecordQuery query) {
        LambdaQueryWrapper<FeCrmExportRecordPO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmExportRecordConverter::toDomain)
                .toList();
    }

    @Override
    public Long insert(FeCrmExportRecord entity) {
        FeCrmExportRecordPO po = FeCrmExportRecordConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmExportRecord entity) {
        return mapper.updateById(FeCrmExportRecordConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmExportRecord> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmExportRecordPO> poList = entities.stream()
                .map(FeCrmExportRecordConverter::toPO)
                .toList();
        return mapper.updateById(poList).stream()
                .mapToInt(result -> result.getUpdateCounts() == null ? 0 : Arrays.stream(result.getUpdateCounts()).sum())
                .sum();
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmExportRecordPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmExportRecordPO::getId, id)
                .eq(FeCrmExportRecordPO::getDelFlag, NOT_DELETED)
                .set(FeCrmExportRecordPO::getDelFlag, DELETED)
                .set(FeCrmExportRecordPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /**
     * 查询条件拼装：查询条件为 null 时只保留未删除条件。
     * 20261026-chenweihua：日期区间落在创建时间上而不是导出时间上 ——
     * 导出时间是导出任务跑完才回填的，还在处理中的记录这一列是空的，
     * 按导出时间筛会把「处理中」的记录整批筛掉，用户看到的是「导出记录不见了」。
     */
    private LambdaQueryWrapper<FeCrmExportRecordPO> buildWrapper(ExportRecordQuery query) {
        LambdaQueryWrapper<FeCrmExportRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmExportRecordPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByDesc(FeCrmExportRecordPO::getCreateTime).orderByDesc(FeCrmExportRecordPO::getId);
        }
        wrapper.eq(StringUtils.isNotBlank(query.getModule()), FeCrmExportRecordPO::getModule, query.getModule())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeCrmExportRecordPO::getStatus, query.getStatus())
                .eq(query.getCreatorId() != null, FeCrmExportRecordPO::getCreatorId, query.getCreatorId())
                .eq(query.getDeptId() != null, FeCrmExportRecordPO::getDeptId, query.getDeptId())
                .ge(query.getDateStart() != null, FeCrmExportRecordPO::getCreateTime, query.getDateStart() == null ? null : query.getDateStart().atStartOfDay())
                .lt(query.getDateEnd() != null, FeCrmExportRecordPO::getCreateTime,
                        query.getDateEnd() == null ? null : query.getDateEnd().plusDays(1).atStartOfDay())
                .like(StringUtils.isNotBlank(query.getKeyword()), FeCrmExportRecordPO::getFileName, query.getKeyword());
        return wrapper.orderByDesc(FeCrmExportRecordPO::getCreateTime).orderByDesc(FeCrmExportRecordPO::getId);
    }
}
