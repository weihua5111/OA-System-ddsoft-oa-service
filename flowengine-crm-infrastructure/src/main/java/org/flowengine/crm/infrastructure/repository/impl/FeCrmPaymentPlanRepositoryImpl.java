package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmPaymentPlan;
import org.flowengine.crm.domain.query.PaymentPlanQuery;
import org.flowengine.crm.domain.repository.FeCrmPaymentPlanRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmPaymentPlanMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmPaymentPlanPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmPaymentPlanConverter;
import org.flowengine.crm.infrastructure.repository.support.CrmBatchSupport;
import org.flowengine.crm.infrastructure.repository.support.CrmSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 回款计划仓储实现。
 * 显式 del_flag 条件与显式逻辑删除 —— 不加 @TableLogic，
 * 否则「查已删除数据」这类运维查询无处安放，而计划作废后确实需要查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmPaymentPlanRepositoryImpl implements FeCrmPaymentPlanRepository {

    private final FeCrmPaymentPlanMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：/list 是给下拉框用的，不加上限会把整表拉进内存 */
    private static final int LIST_LIMIT = 1000;

    /**
     * 可排序字段白名单（BP-02）。
     * key 是前端排序面板传的字段名，value 是真实列引用 —— 用列引用而不是列名字符串，
     * 列名写错编译期就报「找不到符号」，且 orderBy 永远只当 Map 的 key，拼不进 SQL。
     */
    private static final Map<String, SFunction<FeCrmPaymentPlanPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("planNo", FeCrmPaymentPlanPO::getPlanNo),
            Map.entry("planDate", FeCrmPaymentPlanPO::getPlanDate),
            Map.entry("planAmount", FeCrmPaymentPlanPO::getPlanAmount),
            Map.entry("receivedAmount", FeCrmPaymentPlanPO::getReceivedAmount),
            Map.entry("status", FeCrmPaymentPlanPO::getStatus)
    );


    @Override
    public FeCrmPaymentPlan selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmPaymentPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmPaymentPlanPO::getId, id)
                .eq(FeCrmPaymentPlanPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmPaymentPlanConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmPaymentPlan> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmPaymentPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmPaymentPlanPO::getId, ids)
                .eq(FeCrmPaymentPlanPO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmPaymentPlan> byId = new LinkedHashMap<>();
        for (FeCrmPaymentPlanPO po : mapper.selectList(wrapper)) {
            byId.put(po.getId(), FeCrmPaymentPlanConverter.toDomain(po));
        }
        List<FeCrmPaymentPlan> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmPaymentPlan entity = byId.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmPaymentPlan> selectPage(int pageNum, int pageSize, PaymentPlanQuery query) {
        LambdaQueryWrapper<FeCrmPaymentPlanPO> wrapper = buildWrapper(query);
        CrmSortSupport.apply(wrapper, query == null ? null : query.getOrderBy(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeCrmPaymentPlanPO::getId, FeCrmPaymentPlanPO::getPlanDate);
        Page<FeCrmPaymentPlanPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmPaymentPlanConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmPaymentPlan> selectList(PaymentPlanQuery query) {
        LambdaQueryWrapper<FeCrmPaymentPlanPO> wrapper = buildWrapper(query);
        // 默认排序与 selectPage 同口径：业务日期倒序 —— create_time 只是入库时间，
        // 补录的历史单据按入库时间排会插到最前，业务列表要按业务发生日期看
        CrmSortSupport.apply(wrapper, query == null ? null : query.getOrderBy(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeCrmPaymentPlanPO::getId, FeCrmPaymentPlanPO::getPlanDate);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmPaymentPlanConverter::toDomain)
                .toList();
    }

    @Override
    public Long insert(FeCrmPaymentPlan entity) {
        FeCrmPaymentPlanPO po = FeCrmPaymentPlanConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmPaymentPlan entity) {
        return mapper.updateById(FeCrmPaymentPlanConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmPaymentPlan> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmPaymentPlanPO> poList = entities.stream()
                .map(FeCrmPaymentPlanConverter::toPO)
                .toList();
        return CrmBatchSupport.sumAffected(mapper.updateById(poList));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmPaymentPlanPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmPaymentPlanPO::getId, id)
                .eq(FeCrmPaymentPlanPO::getDelFlag, NOT_DELETED)
                .set(FeCrmPaymentPlanPO::getDelFlag, DELETED)
                .set(FeCrmPaymentPlanPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /**
     * 查询条件拼装。
     * status 与 statuses 同时存在时取并集 —— 前端筛选框是单选、
     * 而逾期清单需要多状态，两个入口最终落到同一条 SQL，避免两套口径。
     */
    private LambdaQueryWrapper<FeCrmPaymentPlanPO> buildWrapper(PaymentPlanQuery query) {
        LambdaQueryWrapper<FeCrmPaymentPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmPaymentPlanPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getCustomerId() != null, FeCrmPaymentPlanPO::getCustomerId, query.getCustomerId())
                .eq(query.getOrderId() != null, FeCrmPaymentPlanPO::getOrderId, query.getOrderId())
                // 按本页订单一次性取回款计划，算逾期天数用
                .in(query.getOrderIds() != null && !query.getOrderIds().isEmpty(),
                        FeCrmPaymentPlanPO::getOrderId, query.getOrderIds())
                .eq(query.getOwnerId() != null, FeCrmPaymentPlanPO::getOwnerId, query.getOwnerId())
                .ge(query.getDateStart() != null, FeCrmPaymentPlanPO::getPlanDate, query.getDateStart())
                // 部门（财务域「下属」页签）与回款期次
                .eq(query.getDeptId() != null, FeCrmPaymentPlanPO::getDeptId, query.getDeptId())
                .eq(query.getPeriod() != null, FeCrmPaymentPlanPO::getPeriod, query.getPeriod())
                .le(query.getDateEnd() != null, FeCrmPaymentPlanPO::getPlanDate, query.getDateEnd());
        if (query.getStatuses() != null && !query.getStatuses().isEmpty()) {
            List<String> statuses = new ArrayList<>(query.getStatuses());
            if (StringUtils.isNotBlank(query.getStatus())) {
                statuses.add(query.getStatus());
            }
            wrapper.in(FeCrmPaymentPlanPO::getStatus, statuses);
        } else if (StringUtils.isNotBlank(query.getStatus())) {
            wrapper.eq(FeCrmPaymentPlanPO::getStatus, query.getStatus());
        }

        // 逾期筛选 —— 已过计划日且未收齐的期次。
        // 「未收齐」包含部分回款：只回了一部分也是没回齐。
        if (Boolean.TRUE.equals(query.getOverdueOnly())) {
            wrapper.lt(FeCrmPaymentPlanPO::getPlanDate, LocalDate.now())
                    .ne(FeCrmPaymentPlanPO::getStatus, "received");
        }
        if (StringUtils.isNotBlank(query.getKeyword())) {
            String keyword = query.getKeyword();
            wrapper.and(w -> w.like(FeCrmPaymentPlanPO::getPlanNo, keyword)
                    .or().like(FeCrmPaymentPlanPO::getCustomerName, keyword)
                    .or().like(FeCrmPaymentPlanPO::getOrderNo, keyword));
        }
        return wrapper;
    }
}
