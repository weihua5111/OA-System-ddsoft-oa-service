package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmWorkOrder;
import org.flowengine.crm.domain.query.WorkOrderQuery;
import org.flowengine.crm.domain.repository.FeCrmWorkOrderRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmWorkOrderMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmWorkOrderPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmWorkOrderConverter;
import org.flowengine.crm.infrastructure.repository.support.CrmSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * CRM 工单仓储实现。
 * 显式 del_flag 条件与显式逻辑删除 —— 不加 @TableLogic，
 * 因为 @TableLogic 会让「查已删除数据」这类运维查询无处安放，而删工单后确实需要查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmWorkOrderRepositoryImpl implements FeCrmWorkOrderRepository {

    private final FeCrmWorkOrderMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表行数上限：对齐兄弟业务单据仓储（Order/Opportunity/Approval）的 200 口径 */
    private static final int LIST_LIMIT = 200;

    /**
     * 可排序字段白名单（BP-02）。
     * key 是前端排序面板传的字段名，value 是真实列引用 —— 用列引用而不是列名字符串，
     * 列名写错编译期就报「找不到符号」，且 orderBy 永远只当 Map 的 key，拼不进 SQL。
     */
    private static final Map<String, SFunction<FeCrmWorkOrderPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("orderNo", FeCrmWorkOrderPO::getOrderNo),
            Map.entry("title", FeCrmWorkOrderPO::getTitle),
            Map.entry("orderType", FeCrmWorkOrderPO::getOrderType),
            Map.entry("handlerName", FeCrmWorkOrderPO::getHandlerName),
            Map.entry("createTime", FeCrmWorkOrderPO::getCreateTime),
            Map.entry("status", FeCrmWorkOrderPO::getStatus),
            Map.entry("priority", FeCrmWorkOrderPO::getPriority),
            Map.entry("creatorName", FeCrmWorkOrderPO::getCreatorName),
            Map.entry("finishTime", FeCrmWorkOrderPO::getFinishTime)
    );


    @Override
    public FeCrmWorkOrder selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmWorkOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmWorkOrderPO::getId, id)
                .eq(FeCrmWorkOrderPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmWorkOrderConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmWorkOrder> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmWorkOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmWorkOrderPO::getId, ids)
                .eq(FeCrmWorkOrderPO::getDelFlag, NOT_DELETED);
        List<FeCrmWorkOrderPO> poList = mapper.selectList(wrapper);
        Map<Long, FeCrmWorkOrder> byId = poList.stream()
                .map(FeCrmWorkOrderConverter::toDomain)
                .collect(Collectors.toMap(FeCrmWorkOrder::getId, Function.identity(), (a, b) -> a));
        List<FeCrmWorkOrder> result = new ArrayList<>(poList.size());
        // 按入参顺序返回：调用方按顺序拼装返回体，顺序错乱会让前端表格行序跳动
        for (Long id : ids) {
            FeCrmWorkOrder entity = byId.get(id);
            if (entity != null) {
                result.add(entity);
            }
        }
        return result;
    }

    @Override
    public PageResult<FeCrmWorkOrder> selectPage(int pageNum, int pageSize, WorkOrderQuery query) {
        LambdaQueryWrapper<FeCrmWorkOrderPO> wrapper = buildWrapper(query);
        CrmSortSupport.apply(wrapper, query == null ? null : query.getOrderBy(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeCrmWorkOrderPO::getId, FeCrmWorkOrderPO::getCreateTime);
        Page<FeCrmWorkOrderPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(FeCrmWorkOrderConverter.toDomainList(poPage.getRecords()),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmWorkOrder> selectList(WorkOrderQuery query) {
        LambdaQueryWrapper<FeCrmWorkOrderPO> wrapper = buildWrapper(query);
        CrmSortSupport.apply(wrapper, query == null ? null : query.getOrderBy(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeCrmWorkOrderPO::getId, FeCrmWorkOrderPO::getCreateTime);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return FeCrmWorkOrderConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public Long insert(FeCrmWorkOrder entity) {
        FeCrmWorkOrderPO po = FeCrmWorkOrderConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmWorkOrder entity) {
        return mapper.updateById(FeCrmWorkOrderConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmWorkOrder> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        return mapper.updateBatchById(FeCrmWorkOrderConverter.toPOList(entities)) ? entities.size() : 0;
    }

    @Override
    public int deleteById(Long id) {
        if (id == null) {
            return 0;
        }
        LambdaUpdateWrapper<FeCrmWorkOrderPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmWorkOrderPO::getId, id)
                .eq(FeCrmWorkOrderPO::getDelFlag, NOT_DELETED)
                .set(FeCrmWorkOrderPO::getDelFlag, DELETED)
                .set(FeCrmWorkOrderPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /**
     * 组装查询条件。
     * 所有过滤条件都走 LambdaQueryWrapper，不拼裸 SQL；
     * 数据范围用 visibleToId（我发起的 或 我处理的），显式页签用 creatorId / handlerId 各命中一列。
     */
    private LambdaQueryWrapper<FeCrmWorkOrderPO> buildWrapper(WorkOrderQuery query) {
        LambdaQueryWrapper<FeCrmWorkOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmWorkOrderPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getStatus()), FeCrmWorkOrderPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getOrderType()), FeCrmWorkOrderPO::getOrderType, query.getOrderType())
                .eq(StringUtils.isNotBlank(query.getPriority()), FeCrmWorkOrderPO::getPriority, query.getPriority())
                .eq(query.getCustomerId() != null, FeCrmWorkOrderPO::getCustomerId, query.getCustomerId())
                .eq(query.getCreatorId() != null, FeCrmWorkOrderPO::getCreatorId, query.getCreatorId())
                .eq(query.getDeptId() != null, FeCrmWorkOrderPO::getDeptId, query.getDeptId());
        // 口径与显式筛选拆开。visibleToId 是数据范围写进来的「我发起的 或 我处理的」，
        // 用 OR 包住两个列，避免未分配处理人（handler_id 为空）的工单在收敛后直接消失；
        // handlerId 是前端「我处理的」页签的显式筛选，精确命中一列，不再和口径抢同一个字段。
        if (query.getVisibleToId() != null) {
            Long visibleTo = query.getVisibleToId();
            wrapper.and(w -> w.eq(FeCrmWorkOrderPO::getCreatorId, visibleTo)
                    .or().eq(FeCrmWorkOrderPO::getHandlerId, visibleTo));
        }
        wrapper.eq(query.getHandlerId() != null, FeCrmWorkOrderPO::getHandlerId, query.getHandlerId());
        if (StringUtils.isNotBlank(query.getKeyword())) {
            String keyword = query.getKeyword();
            wrapper.and(w -> w.like(FeCrmWorkOrderPO::getTitle, keyword)
                    .or().like(FeCrmWorkOrderPO::getOrderNo, keyword));
        }
        if (query.getDateStart() != null) {
            wrapper.ge(FeCrmWorkOrderPO::getCreateTime, query.getDateStart().atStartOfDay());
        }
        if (query.getDateEnd() != null) {
            wrapper.lt(FeCrmWorkOrderPO::getCreateTime, query.getDateEnd().plusDays(1).atStartOfDay());
        }
        return wrapper;
    }
}
