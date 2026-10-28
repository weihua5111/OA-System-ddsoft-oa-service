package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmImportRecord;
import org.flowengine.crm.domain.query.ImportRecordQuery;
import org.flowengine.crm.domain.repository.FeCrmImportRecordRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmImportRecordMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmImportRecordPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmImportRecordConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261026-chenweihua
 * 导入记录仓储实现。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 *
 * <p><b>显式 del_flag 条件 + 显式逻辑删除</b>：不加 @TableLogic，
 * 逻辑删除走一条带条件的 UPDATE，删错了还能按 del_flag 捞回来排查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmImportRecordRepositoryImpl implements FeCrmImportRecordRepository {

    private final FeCrmImportRecordMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：/list 是给下拉框用的，不加上限会把整表拉进内存 */
    private static final int LIST_LIMIT = 1000;

    @Override
    public FeCrmImportRecord selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmImportRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmImportRecordPO::getId, id)
                .eq(FeCrmImportRecordPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmImportRecordConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmImportRecord> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmImportRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmImportRecordPO::getId, ids)
                .eq(FeCrmImportRecordPO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmImportRecord> byId = new LinkedHashMap<>();
        for (FeCrmImportRecordPO po : mapper.selectList(wrapper)) {
            byId.put(po.getId(), FeCrmImportRecordConverter.toDomain(po));
        }
        List<FeCrmImportRecord> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmImportRecord entity = byId.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmImportRecord> selectPage(int pageNum, int pageSize, ImportRecordQuery query) {
        LambdaQueryWrapper<FeCrmImportRecordPO> wrapper = buildWrapper(query);
        Page<FeCrmImportRecordPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmImportRecordConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmImportRecord> selectList(ImportRecordQuery query) {
        LambdaQueryWrapper<FeCrmImportRecordPO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmImportRecordConverter::toDomain)
                .toList();
    }

    @Override
    public Long insert(FeCrmImportRecord entity) {
        FeCrmImportRecordPO po = FeCrmImportRecordConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmImportRecord entity) {
        return mapper.updateById(FeCrmImportRecordConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmImportRecord> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmImportRecordPO> poList = entities.stream()
                .map(FeCrmImportRecordConverter::toPO)
                .toList();
        return mapper.updateById(poList).stream()
                .mapToInt(result -> result.getUpdateCounts() == null ? 0 : Arrays.stream(result.getUpdateCounts()).sum())
                .sum();
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmImportRecordPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmImportRecordPO::getId, id)
                .eq(FeCrmImportRecordPO::getDelFlag, NOT_DELETED)
                .set(FeCrmImportRecordPO::getDelFlag, DELETED)
                .set(FeCrmImportRecordPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /**
     * 查询条件拼装：查询条件为 null 时只保留未删除条件。
     * 20261026-chenweihua：日期区间落在创建时间上而不是导入时间上 ——
     * 导入时间是导入任务跑完才回填的，还在处理中的记录这一列是空的，
     * 按导入时间筛会把「处理中」的记录整批筛掉，用户看到的是「导入记录不见了」。
     */
    private LambdaQueryWrapper<FeCrmImportRecordPO> buildWrapper(ImportRecordQuery query) {
        LambdaQueryWrapper<FeCrmImportRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmImportRecordPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByDesc(FeCrmImportRecordPO::getCreateTime).orderByDesc(FeCrmImportRecordPO::getId);
        }
        wrapper.eq(StringUtils.isNotBlank(query.getModule()), FeCrmImportRecordPO::getModule, query.getModule())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeCrmImportRecordPO::getStatus, query.getStatus())
                .eq(query.getCreatorId() != null, FeCrmImportRecordPO::getCreatorId, query.getCreatorId())
                .eq(query.getDeptId() != null, FeCrmImportRecordPO::getDeptId, query.getDeptId())
                .ge(query.getDateStart() != null, FeCrmImportRecordPO::getCreateTime, query.getDateStart() == null ? null : query.getDateStart().atStartOfDay())
                .lt(query.getDateEnd() != null, FeCrmImportRecordPO::getCreateTime,
                        query.getDateEnd() == null ? null : query.getDateEnd().plusDays(1).atStartOfDay())
                .like(StringUtils.isNotBlank(query.getKeyword()), FeCrmImportRecordPO::getFileName, query.getKeyword());
        return wrapper.orderByDesc(FeCrmImportRecordPO::getCreateTime).orderByDesc(FeCrmImportRecordPO::getId);
    }
}
