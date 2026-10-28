package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmPayment;
import org.flowengine.crm.domain.query.PaymentQuery;
import org.flowengine.crm.domain.repository.FeCrmPaymentRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmPaymentMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmPaymentPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmPaymentConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 回款单仓储实现。
 * 20261026-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同回款计划仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmPaymentRepositoryImpl implements FeCrmPaymentRepository {

    private final FeCrmPaymentMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：/list 是给下拉框用的，不加上限会把整表拉进内存 */
    private static final int LIST_LIMIT = 1000;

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
        Page<FeCrmPaymentPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmPaymentConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmPayment> selectList(PaymentQuery query) {
        LambdaQueryWrapper<FeCrmPaymentPO> wrapper = buildWrapper(query);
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
        return com.baomidou.mybatisplus.extension.toolkit.Db.updateBatchById(poList) ? poList.size() : 0;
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
            return wrapper.orderByDesc(FeCrmPaymentPO::getPaymentDate).orderByAsc(FeCrmPaymentPO::getId);
        }
        wrapper.eq(query.getCustomerId() != null, FeCrmPaymentPO::getCustomerId, query.getCustomerId())
                .eq(query.getOrderId() != null, FeCrmPaymentPO::getOrderId, query.getOrderId())
                .eq(query.getOwnerId() != null, FeCrmPaymentPO::getOwnerId, query.getOwnerId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeCrmPaymentPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getMethod()), FeCrmPaymentPO::getMethod, query.getMethod())
                .ge(query.getDateStart() != null, FeCrmPaymentPO::getPaymentDate, query.getDateStart())
                .le(query.getDateEnd() != null, FeCrmPaymentPO::getPaymentDate, query.getDateEnd());
        if (StringUtils.isNotBlank(query.getKeyword())) {
            String keyword = query.getKeyword();
            wrapper.and(w -> w.like(FeCrmPaymentPO::getPaymentNo, keyword)
                    .or().like(FeCrmPaymentPO::getCustomerName, keyword)
                    .or().like(FeCrmPaymentPO::getOrderNo, keyword));
        }
        return wrapper.orderByDesc(FeCrmPaymentPO::getPaymentDate).orderByAsc(FeCrmPaymentPO::getId);
    }
}
