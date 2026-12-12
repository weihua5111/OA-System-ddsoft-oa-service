package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmOrder;
import org.flowengine.crm.domain.query.OrderQuery;
import org.flowengine.crm.domain.repository.FeCrmOrderRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmOrderMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmOrderPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmOrderConverter;
import org.flowengine.crm.infrastructure.repository.support.CrmSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 订单仓储实现。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导，
 * 改列名时编译期就能发现，不会像字符串 SQL 那样到运行时才炸。
 *
 * <p><b>显式 del_flag 条件 + 显式逻辑删除</b>：不加 @TableLogic，
 * 逻辑删除走一条带条件的 UPDATE，删错了还能按 del_flag 捞回来排查。
 */
@Repository
@RequiredArgsConstructor
public class FeCrmOrderRepositoryImpl implements FeCrmOrderRepository {

    private final FeCrmOrderMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表接口的条数上限，防止下拉框被十万条订单拖垮 */
    private static final int LIST_LIMIT = 200;

    /**
     * 可排序字段白名单（BP-02）。
     * key 是前端排序面板传的字段名，value 是真实列引用 —— 用列引用而不是列名字符串，
     * 列名写错编译期就报「找不到符号」，且 orderBy 永远只当 Map 的 key，拼不进 SQL。
     */
    private static final Map<String, SFunction<FeCrmOrderPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("orderNo", FeCrmOrderPO::getOrderNo),
            Map.entry("orderName", FeCrmOrderPO::getOrderName),
            Map.entry("customerName", FeCrmOrderPO::getCustomerName),
            Map.entry("amount", FeCrmOrderPO::getAmount),
            Map.entry("orderDate", FeCrmOrderPO::getOrderDate)
    );


    @Override
    public FeCrmOrder selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmOrderPO::getId, id)
                .eq(FeCrmOrderPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmOrderConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmOrder> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmOrderPO::getId, ids)
                .eq(FeCrmOrderPO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmOrder> found = new HashMap<>();
        for (FeCrmOrderPO po : mapper.selectList(wrapper)) {
            FeCrmOrder entity = FeCrmOrderConverter.toDomain(po);
            found.put(entity.getId(), entity);
        }
        // 按入参顺序回填：in 查询的返回顺序由数据库决定，调用方依赖顺序时不能直接返回
        List<FeCrmOrder> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmOrder entity = found.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmOrder> selectPage(int pageNum, int pageSize, OrderQuery query) {
        LambdaQueryWrapper<FeCrmOrderPO> wrapper = buildWrapper(query);
        wrapper.orderByDesc(FeCrmOrderPO::getIsTop);
        // 置顶的记录排最前 —— 放在用户排序之前，
        // 用户自己选的排序仍然是第二排序键。
        CrmSortSupport.apply(wrapper, query == null ? null : query.getOrderBy(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeCrmOrderPO::getId, FeCrmOrderPO::getCreateTime);
        Page<FeCrmOrderPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmOrderConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmOrder> selectList(OrderQuery query) {
        LambdaQueryWrapper<FeCrmOrderPO> wrapper = buildWrapper(query);
        wrapper.orderByDesc(FeCrmOrderPO::getIsTop);
        // 置顶的记录排最前 —— 放在用户排序之前，
        // 用户自己选的排序仍然是第二排序键。
        CrmSortSupport.apply(wrapper, query == null ? null : query.getOrderBy(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeCrmOrderPO::getId, FeCrmOrderPO::getCreateTime);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream().map(FeCrmOrderConverter::toDomain).toList();
    }

    @Override
    public Long insert(FeCrmOrder entity) {
        FeCrmOrderPO po = FeCrmOrderConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmOrder entity) {
        return mapper.updateById(FeCrmOrderConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmOrder> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmOrderPO> poList = entities.stream().map(FeCrmOrderConverter::toPO).toList();
        return mapper.updateById(poList).stream()
                .mapToInt(result -> result.getUpdateCounts() == null ? 0 : Arrays.stream(result.getUpdateCounts()).sum())
                .sum();
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmOrderPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmOrderPO::getId, id)
                .eq(FeCrmOrderPO::getDelFlag, NOT_DELETED)
                .set(FeCrmOrderPO::getDelFlag, DELETED)
                .set(FeCrmOrderPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /** 查询条件拼装：查询条件为 null 时只保留未删除条件 */
    private LambdaQueryWrapper<FeCrmOrderPO> buildWrapper(OrderQuery query) {
        LambdaQueryWrapper<FeCrmOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmOrderPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getOwnerId() != null, FeCrmOrderPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FeCrmOrderPO::getDeptId, query.getDeptId())
                .eq(query.getCustomerId() != null, FeCrmOrderPO::getCustomerId, query.getCustomerId())
                .eq(query.getOpportunityId() != null, FeCrmOrderPO::getOpportunityId, query.getOpportunityId())
                .eq(StringUtils.isNotBlank(query.getOrderStatus()), FeCrmOrderPO::getOrderStatus, query.getOrderStatus())
                .eq(StringUtils.isNotBlank(query.getPayStatus()), FeCrmOrderPO::getPayStatus, query.getPayStatus())
                .eq(StringUtils.isNotBlank(query.getDeliveryStatus()), FeCrmOrderPO::getDeliveryStatus, query.getDeliveryStatus())
                .ge(query.getDateStart() != null, FeCrmOrderPO::getOrderDate, query.getDateStart())
                .le(query.getDateEnd() != null, FeCrmOrderPO::getOrderDate, query.getDateEnd())
                // 创建时间单独一对字段：dateStart/dateEnd 是签单日期，混用会把「按创建时间筛」筛成签单日期
                .ge(query.getCreateTimeStart() != null, FeCrmOrderPO::getCreateTime,
                        query.getCreateTimeStart() == null ? null : query.getCreateTimeStart().atStartOfDay())
                .le(query.getCreateTimeEnd() != null, FeCrmOrderPO::getCreateTime,
                        query.getCreateTimeEnd() == null ? null : query.getCreateTimeEnd().atTime(23, 59, 59))
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w.like(FeCrmOrderPO::getOrderNo, query.getKeyword())
                        .or().like(FeCrmOrderPO::getOrderName, query.getKeyword())
                        .or().like(FeCrmOrderPO::getCustomerName, query.getKeyword()));
        return wrapper;
    }

    @Override
    public int updateTopFlag(List<Long> ids, String flag) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        // 只改 is_top 一列，不走整行 update ——
        // 整行 update 会把调用方没带上的字段按旧值写回去，容易踩掉并发修改。
        LambdaUpdateWrapper<FeCrmOrderPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(FeCrmOrderPO::getIsTop, flag)
                .in(FeCrmOrderPO::getId, ids)
                .eq(FeCrmOrderPO::getDelFlag, NOT_DELETED);
        return mapper.update(null, wrapper);
    }


}
