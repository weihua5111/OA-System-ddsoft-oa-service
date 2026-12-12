package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmSchedule;
import org.flowengine.crm.domain.query.ScheduleQuery;
import org.flowengine.crm.domain.repository.FeCrmScheduleRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmScheduleMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmSchedulePO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmScheduleConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * CRM 日程仓储实现。
 * 显式 del_flag 条件与显式逻辑删除 —— 不加 @TableLogic，
 * 因为 @TableLogic 会让「查已删除数据」这类运维查询无处安放，而删日程后确实需要查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmScheduleRepositoryImpl implements FeCrmScheduleRepository {

    private final FeCrmScheduleMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表行数上限：对齐兄弟记录类仓储（CallRecord/SmsRecord/EmailTask 等）的 1000 口径 */
    private static final int LIST_LIMIT = 1000;

    @Override
    public FeCrmSchedule selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmSchedulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmSchedulePO::getId, id)
                .eq(FeCrmSchedulePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmScheduleConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmSchedule> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmSchedulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmSchedulePO::getId, ids)
                .eq(FeCrmSchedulePO::getDelFlag, NOT_DELETED);
        List<FeCrmSchedulePO> poList = mapper.selectList(wrapper);
        Map<Long, FeCrmSchedule> byId = poList.stream()
                .map(FeCrmScheduleConverter::toDomain)
                .collect(Collectors.toMap(FeCrmSchedule::getId, Function.identity(), (a, b) -> a));
        List<FeCrmSchedule> result = new ArrayList<>(poList.size());
        // 按入参顺序返回：调用方按顺序拼装返回体，顺序错乱会让前端表格行序跳动
        for (Long id : ids) {
            FeCrmSchedule entity = byId.get(id);
            if (entity != null) {
                result.add(entity);
            }
        }
        return result;
    }

    @Override
    public PageResult<FeCrmSchedule> selectPage(int pageNum, int pageSize, ScheduleQuery query) {
        LambdaQueryWrapper<FeCrmSchedulePO> wrapper = buildWrapper(query);
        wrapper.orderByAsc(FeCrmSchedulePO::getStartTime).orderByDesc(FeCrmSchedulePO::getId);
        Page<FeCrmSchedulePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(FeCrmScheduleConverter.toDomainList(poPage.getRecords()),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmSchedule> selectList(ScheduleQuery query) {
        LambdaQueryWrapper<FeCrmSchedulePO> wrapper = buildWrapper(query);
        wrapper.orderByAsc(FeCrmSchedulePO::getStartTime).orderByDesc(FeCrmSchedulePO::getId);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return FeCrmScheduleConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public Long insert(FeCrmSchedule entity) {
        FeCrmSchedulePO po = FeCrmScheduleConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmSchedule entity) {
        return mapper.updateById(FeCrmScheduleConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmSchedule> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        return mapper.updateBatchById(FeCrmScheduleConverter.toPOList(entities)) ? entities.size() : 0;
    }

    @Override
    public int deleteById(Long id) {
        if (id == null) {
            return 0;
        }
        LambdaUpdateWrapper<FeCrmSchedulePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmSchedulePO::getId, id)
                .eq(FeCrmSchedulePO::getDelFlag, NOT_DELETED)
                .set(FeCrmSchedulePO::getDelFlag, DELETED)
                .set(FeCrmSchedulePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /**
     * 组装查询条件。
     * 所有过滤条件都走 LambdaQueryWrapper，不拼裸 SQL；
     * 日期区间落在 start_time 上 —— 日历视图按「某一天有哪些日程」定位。
     */
    private LambdaQueryWrapper<FeCrmSchedulePO> buildWrapper(ScheduleQuery query) {
        LambdaQueryWrapper<FeCrmSchedulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmSchedulePO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getStatus()), FeCrmSchedulePO::getStatus, query.getStatus())
                .eq(query.getOwnerId() != null, FeCrmSchedulePO::getOwnerId, query.getOwnerId())
                .eq(query.getCreatorId() != null, FeCrmSchedulePO::getCreatorId, query.getCreatorId())
                .eq(query.getDeptId() != null, FeCrmSchedulePO::getDeptId, query.getDeptId());
        if (StringUtils.isNotBlank(query.getKeyword())) {
            wrapper.like(FeCrmSchedulePO::getTitle, query.getKeyword());
        }
        if (query.getDateStart() != null) {
            wrapper.ge(FeCrmSchedulePO::getStartTime, query.getDateStart().atStartOfDay());
        }
        if (query.getDateEnd() != null) {
            wrapper.lt(FeCrmSchedulePO::getStartTime, query.getDateEnd().plusDays(1).atStartOfDay());
        }
        return wrapper;
    }
}
