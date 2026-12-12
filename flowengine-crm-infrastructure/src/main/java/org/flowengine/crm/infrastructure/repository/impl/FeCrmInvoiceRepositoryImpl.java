package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmInvoice;
import org.flowengine.crm.domain.query.InvoiceQuery;
import org.flowengine.crm.domain.repository.FeCrmInvoiceRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmInvoiceMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmInvoicePO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmInvoiceConverter;
import org.flowengine.crm.infrastructure.repository.support.CrmBatchSupport;
import org.flowengine.crm.infrastructure.repository.support.CrmSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 发票仓储实现。
 * 显式 del_flag 条件与显式逻辑删除，理由同回款计划仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmInvoiceRepositoryImpl implements FeCrmInvoiceRepository {

    private final FeCrmInvoiceMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：/list 是给下拉框用的，不加上限会把整表拉进内存 */
    private static final int LIST_LIMIT = 1000;

    /**
     * 可排序字段白名单（BP-02）。
     * key 是前端排序面板传的字段名，value 是真实列引用 —— 用列引用而不是列名字符串，
     * 列名写错编译期就报「找不到符号」，且 orderBy 永远只当 Map 的 key，拼不进 SQL。
     */
    private static final Map<String, SFunction<FeCrmInvoicePO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("invoiceNo", FeCrmInvoicePO::getInvoiceNo),
            Map.entry("invoiceDate", FeCrmInvoicePO::getInvoiceDate),
            Map.entry("amount", FeCrmInvoicePO::getAmount),
            Map.entry("invoiceType", FeCrmInvoicePO::getInvoiceType)
    );


    @Override
    public FeCrmInvoice selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmInvoicePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmInvoicePO::getId, id)
                .eq(FeCrmInvoicePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmInvoiceConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmInvoice> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmInvoicePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmInvoicePO::getId, ids)
                .eq(FeCrmInvoicePO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmInvoice> byId = new LinkedHashMap<>();
        for (FeCrmInvoicePO po : mapper.selectList(wrapper)) {
            byId.put(po.getId(), FeCrmInvoiceConverter.toDomain(po));
        }
        List<FeCrmInvoice> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmInvoice entity = byId.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmInvoice> selectPage(int pageNum, int pageSize, InvoiceQuery query) {
        LambdaQueryWrapper<FeCrmInvoicePO> wrapper = buildWrapper(query);
        CrmSortSupport.apply(wrapper, query == null ? null : query.getOrderBy(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeCrmInvoicePO::getId, FeCrmInvoicePO::getInvoiceDate);
        Page<FeCrmInvoicePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmInvoiceConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmInvoice> selectList(InvoiceQuery query) {
        LambdaQueryWrapper<FeCrmInvoicePO> wrapper = buildWrapper(query);
        // 默认排序与 selectPage 同口径：业务日期倒序 —— create_time 只是入库时间，
        // 补录的历史单据按入库时间排会插到最前，业务列表要按业务发生日期看
        CrmSortSupport.apply(wrapper, query == null ? null : query.getOrderBy(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeCrmInvoicePO::getId, FeCrmInvoicePO::getInvoiceDate);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmInvoiceConverter::toDomain)
                .toList();
    }

    @Override
    public Long insert(FeCrmInvoice entity) {
        FeCrmInvoicePO po = FeCrmInvoiceConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmInvoice entity) {
        return mapper.updateById(FeCrmInvoiceConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmInvoice> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmInvoicePO> poList = entities.stream()
                .map(FeCrmInvoiceConverter::toPO)
                .toList();
        return CrmBatchSupport.sumAffected(mapper.updateById(poList));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmInvoicePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmInvoicePO::getId, id)
                .eq(FeCrmInvoicePO::getDelFlag, NOT_DELETED)
                .set(FeCrmInvoicePO::getDelFlag, DELETED)
                .set(FeCrmInvoicePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /** 查询条件拼装：日期区间落在 invoice_date 上 */
    private LambdaQueryWrapper<FeCrmInvoicePO> buildWrapper(InvoiceQuery query) {
        LambdaQueryWrapper<FeCrmInvoicePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmInvoicePO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getCustomerId() != null, FeCrmInvoicePO::getCustomerId, query.getCustomerId())
                .eq(query.getOrderId() != null, FeCrmInvoicePO::getOrderId, query.getOrderId())
                // 批量汇总「已开票金额」时按本页订单 id 一次查出来
                .in(query.getOrderIds() != null && !query.getOrderIds().isEmpty(),
                        FeCrmInvoicePO::getOrderId, query.getOrderIds())
                .eq(query.getOwnerId() != null, FeCrmInvoicePO::getOwnerId, query.getOwnerId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeCrmInvoicePO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getInvoiceType()), FeCrmInvoicePO::getInvoiceType, query.getInvoiceType())
                .ge(query.getDateStart() != null, FeCrmInvoicePO::getInvoiceDate, query.getDateStart())
                // 部门（财务域「下属」页签）与订单归属人
                .eq(query.getDeptId() != null, FeCrmInvoicePO::getDeptId, query.getDeptId())
                .eq(query.getOrderOwnerId() != null, FeCrmInvoicePO::getOrderOwnerId, query.getOrderOwnerId())
                .le(query.getDateEnd() != null, FeCrmInvoicePO::getInvoiceDate, query.getDateEnd());
        if (StringUtils.isNotBlank(query.getKeyword())) {
            String keyword = query.getKeyword();
            wrapper.and(w -> w.like(FeCrmInvoicePO::getInvoiceNo, keyword)
                    .or().like(FeCrmInvoicePO::getInvoiceCode, keyword)
                    .or().like(FeCrmInvoicePO::getCustomerName, keyword));
        }
        return wrapper;
    }
}
