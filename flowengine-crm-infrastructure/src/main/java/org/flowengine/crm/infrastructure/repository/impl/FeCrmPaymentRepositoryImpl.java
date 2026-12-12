package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmPayment;
import org.flowengine.crm.domain.query.PaymentQuery;
import org.flowengine.crm.domain.repository.FeCrmPaymentRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmPaymentMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmPaymentPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmPaymentConverter;
import org.flowengine.crm.infrastructure.repository.support.CrmBatchSupport;
import org.flowengine.crm.infrastructure.repository.support.CrmSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 回款单仓储实现。
 * 显式 del_flag 条件与显式逻辑删除，理由同回款计划仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmPaymentRepositoryImpl implements FeCrmPaymentRepository {

    private final FeCrmPaymentMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：/list 是给下拉框用的，不加上限会把整表拉进内存 */
    private static final int LIST_LIMIT = 1000;

    /**
     * 可排序字段白名单（BP-02）。
     * key 是前端排序面板传的字段名，value 是真实列引用 —— 用列引用而不是列名字符串，
     * 列名写错编译期就报「找不到符号」，且 orderBy 永远只当 Map 的 key，拼不进 SQL。
     */
    private static final Map<String, SFunction<FeCrmPaymentPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("paymentNo", FeCrmPaymentPO::getPaymentNo),
            Map.entry("paymentDate", FeCrmPaymentPO::getPaymentDate),
            Map.entry("amount", FeCrmPaymentPO::getAmount),
            Map.entry("method", FeCrmPaymentPO::getMethod),
            Map.entry("status", FeCrmPaymentPO::getStatus)
    );


    @Override
    public FeCrmPayment selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmPaymentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmPaymentPO::getId, id)
                .eq(FeCrmPaymentPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmPaymentConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmPayment> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmPaymentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmPaymentPO::getId, ids)
                .eq(FeCrmPaymentPO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmPayment> byId = new LinkedHashMap<>();
        for (FeCrmPaymentPO po : mapper.selectList(wrapper)) {
            byId.put(po.getId(), FeCrmPaymentConverter.toDomain(po));
        }
        List<FeCrmPayment> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmPayment entity = byId.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmPayment> selectPage(int pageNum, int pageSize, PaymentQuery query) {
        LambdaQueryWrapper<FeCrmPaymentPO> wrapper = buildWrapper(query);
        wrapper.orderByDesc(FeCrmPaymentPO::getIsTop);
        // 置顶的记录排最前 —— 放在用户排序之前，
        // 用户自己选的排序仍然是第二排序键。
        CrmSortSupport.apply(wrapper, query == null ? null : query.getOrderBy(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeCrmPaymentPO::getId, FeCrmPaymentPO::getPaymentDate);
        Page<FeCrmPaymentPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmPaymentConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmPayment> selectList(PaymentQuery query) {
        LambdaQueryWrapper<FeCrmPaymentPO> wrapper = buildWrapper(query);
        wrapper.orderByDesc(FeCrmPaymentPO::getIsTop);
        // 置顶的记录排最前 —— 放在用户排序之前，
        // 用户自己选的排序仍然是第二排序键。
        // 默认排序与 selectPage 同口径：业务日期倒序 —— create_time 只是入库时间，
        // 补录的历史单据按入库时间排会插到最前，业务列表要按业务发生日期看
        CrmSortSupport.apply(wrapper, query == null ? null : query.getOrderBy(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeCrmPaymentPO::getId, FeCrmPaymentPO::getPaymentDate);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmPaymentConverter::toDomain)
                .toList();
    }

    @Override
    public Long insert(FeCrmPayment entity) {
        FeCrmPaymentPO po = FeCrmPaymentConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmPayment entity) {
        return mapper.updateById(FeCrmPaymentConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmPayment> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmPaymentPO> poList = entities.stream()
                .map(FeCrmPaymentConverter::toPO)
                .toList();
        return CrmBatchSupport.sumAffected(mapper.updateById(poList));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmPaymentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmPaymentPO::getId, id)
                .eq(FeCrmPaymentPO::getDelFlag, NOT_DELETED)
                .set(FeCrmPaymentPO::getDelFlag, DELETED)
                .set(FeCrmPaymentPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /** 查询条件拼装：日期区间落在 payment_date 上，回款日期是财务口径的主时间轴 */
    private LambdaQueryWrapper<FeCrmPaymentPO> buildWrapper(PaymentQuery query) {
        LambdaQueryWrapper<FeCrmPaymentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmPaymentPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getCustomerId() != null, FeCrmPaymentPO::getCustomerId, query.getCustomerId())
                .eq(query.getOrderId() != null, FeCrmPaymentPO::getOrderId, query.getOrderId())
                // 批量汇总「已回款金额」时按本页订单 id 一次查出来
                .in(query.getOrderIds() != null && !query.getOrderIds().isEmpty(),
                        FeCrmPaymentPO::getOrderId, query.getOrderIds())
                .eq(query.getOwnerId() != null, FeCrmPaymentPO::getOwnerId, query.getOwnerId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeCrmPaymentPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getMethod()), FeCrmPaymentPO::getMethod, query.getMethod())
                .ge(query.getDateStart() != null, FeCrmPaymentPO::getPaymentDate, query.getDateStart())
                // 部门（财务域「下属」页签）/ 期次 / 回款类型 / 提交与审批时间
                .eq(query.getDeptId() != null, FeCrmPaymentPO::getDeptId, query.getDeptId())
                .eq(query.getPeriod() != null, FeCrmPaymentPO::getPeriod, query.getPeriod())
                .eq(StringUtils.isNotBlank(query.getPaymentType()), FeCrmPaymentPO::getPaymentType, query.getPaymentType())
                .ge(query.getApplyTimeStart() != null, FeCrmPaymentPO::getApplyTime, query.getApplyTimeStart())
                .le(query.getApplyTimeEnd() != null, FeCrmPaymentPO::getApplyTime, query.getApplyTimeEnd())
                .ge(query.getApproveTimeStart() != null, FeCrmPaymentPO::getApproveTime, query.getApproveTimeStart())
                .le(query.getApproveTimeEnd() != null, FeCrmPaymentPO::getApproveTime, query.getApproveTimeEnd())
                .le(query.getDateEnd() != null, FeCrmPaymentPO::getPaymentDate, query.getDateEnd());
        if (StringUtils.isNotBlank(query.getKeyword())) {
            String keyword = query.getKeyword();
            wrapper.and(w -> w.like(FeCrmPaymentPO::getPaymentNo, keyword)
                    .or().like(FeCrmPaymentPO::getCustomerName, keyword)
                    .or().like(FeCrmPaymentPO::getOrderNo, keyword));
        }
        // 「逾期状态」筛选 —— 逾期是订单级属性，
        // 逾期订单集合由应用层先查出来，这里只负责按集合收窄。
        if (query.getOverdueOrderIds() != null && !query.getOverdueOrderIds().isEmpty()) {
            wrapper.in(FeCrmPaymentPO::getOrderId, query.getOverdueOrderIds());
        }
        if (query.getExcludeOverdueOrderIds() != null && !query.getExcludeOverdueOrderIds().isEmpty()) {
            // 未挂订单的回款单没有逾期期次，属于「正常」，所以要显式放行 order_id 为空的行
            List<Long> excluded = query.getExcludeOverdueOrderIds();
            wrapper.and(w -> w.isNull(FeCrmPaymentPO::getOrderId)
                    .or().notIn(FeCrmPaymentPO::getOrderId, excluded));
        }
        return wrapper;
    }

    @Override
    public int updateTopFlag(List<Long> ids, String flag) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        // 只改 is_top 一列，不走整行 update ——
        // 整行 update 会把调用方没带上的字段按旧值写回去，容易踩掉并发修改。
        LambdaUpdateWrapper<FeCrmPaymentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(FeCrmPaymentPO::getIsTop, flag)
                .in(FeCrmPaymentPO::getId, ids)
                .eq(FeCrmPaymentPO::getDelFlag, NOT_DELETED);
        return mapper.update(null, wrapper);
    }


}
