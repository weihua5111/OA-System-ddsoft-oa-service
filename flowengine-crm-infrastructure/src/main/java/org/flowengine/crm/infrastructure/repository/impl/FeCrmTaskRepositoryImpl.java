package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmTask;
import org.flowengine.crm.domain.query.TaskQuery;
import org.flowengine.crm.domain.repository.FeCrmTaskRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmTaskMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmTaskPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmTaskConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * CRM 任务仓储实现。
 * 20261026-chenweihua：显式 del_flag 条件与显式逻辑删除 —— 不加 @TableLogic，
 * 因为 @TableLogic 会让「查已删除数据」这类运维查询无处安放，而删任务后确实需要查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmTaskRepositoryImpl implements FeCrmTaskRepository {

    private final FeCrmTaskMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeCrmTask selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmTaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmTaskPO::getId, id)
                .eq(FeCrmTaskPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmTaskConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmTask> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmTaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmTaskPO::getId, ids)
                .eq(FeCrmTaskPO::getDelFlag, NOT_DELETED);
        List<FeCrmTaskPO> poList = mapper.selectList(wrapper);
        Map<Long, FeCrmTask> byId = poList.stream()
                .map(FeCrmTaskConverter::toDomain)
                .collect(Collectors.toMap(FeCrmTask::getId, Function.identity(), (a, b) -> a));
        List<FeCrmTask> result = new ArrayList<>(poList.size());
        // 按入参顺序返回：调用方按顺序拼装返回体，顺序错乱会让前端表格行序跳动
        for (Long id : ids) {
            FeCrmTask entity = byId.get(id);
            if (entity != null) {
                result.add(entity);
            }
        }
        return result;
    }

    @Override
    public PageResult<FeCrmTask> selectPage(int pageNum, int pageSize, TaskQuery query) {
        LambdaQueryWrapper<FeCrmTaskPO> wrapper = buildWrapper(query);
        wrapper.orderByAsc(FeCrmTaskPO::getDeadline).orderByDesc(FeCrmTaskPO::getId);
        Page<FeCrmTaskPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(FeCrmTaskConverter.toDomainList(poPage.getRecords()),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmTask> selectList(TaskQuery query) {
        LambdaQueryWrapper<FeCrmTaskPO> wrapper = buildWrapper(query);
        wrapper.orderByAsc(FeCrmTaskPO::getDeadline).orderByDesc(FeCrmTaskPO::getId);
        return FeCrmTaskConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public Long insert(FeCrmTask entity) {
        FeCrmTaskPO po = FeCrmTaskConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmTask entity) {
        return mapper.updateById(FeCrmTaskConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmTask> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        return mapper.updateBatchById(FeCrmTaskConverter.toPOList(entities)) ? entities.size() : 0;
    }

    @Override
    public int deleteById(Long id) {
        if (id == null) {
            return 0;
        }
        LambdaUpdateWrapper<FeCrmTaskPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmTaskPO::getId, id)
                .eq(FeCrmTaskPO::getDelFlag, NOT_DELETED)
                .set(FeCrmTaskPO::getDelFlag, DELETED)
                .set(FeCrmTaskPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /**
     * 组装查询条件。
     * 20261026-chenweihua：所有过滤条件都走 LambdaQueryWrapper，不拼裸 SQL；
     * 日期区间落在 deadline 上 —— 办公域看任务关心的是「这段时间内到期的事」。
     */
    private LambdaQueryWrapper<FeCrmTaskPO> buildWrapper(TaskQuery query) {
        LambdaQueryWrapper<FeCrmTaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmTaskPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getStatus()), FeCrmTaskPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getTaskType()), FeCrmTaskPO::getTaskType, query.getTaskType())
                .eq(query.getOwnerId() != null, FeCrmTaskPO::getOwnerId, query.getOwnerId())
                .eq(query.getCreatorId() != null, FeCrmTaskPO::getCreatorId, query.getCreatorId())
                .eq(StringUtils.isNotBlank(query.getBizType()), FeCrmTaskPO::getBizType, query.getBizType())
                .eq(query.getBizId() != null, FeCrmTaskPO::getBizId, query.getBizId())
                .eq(query.getDeptId() != null, FeCrmTaskPO::getDeptId, query.getDeptId());
        if (StringUtils.isNotBlank(query.getKeyword())) {
            String keyword = query.getKeyword();
            wrapper.and(w -> w.like(FeCrmTaskPO::getTitle, keyword)
                    .or().like(FeCrmTaskPO::getTaskNo, keyword));
        }
        if (query.getDateStart() != null) {
            wrapper.ge(FeCrmTaskPO::getDeadline, query.getDateStart().atStartOfDay());
        }
        if (query.getDateEnd() != null) {
            wrapper.lt(FeCrmTaskPO::getDeadline, query.getDateEnd().plusDays(1).atStartOfDay());
        }
        return wrapper;
    }
}
