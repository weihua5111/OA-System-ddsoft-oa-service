package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmExpense;
import org.flowengine.crm.domain.query.ExpenseQuery;
import org.flowengine.crm.domain.repository.FeCrmExpenseRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmExpenseMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmExpensePO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmExpenseConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 费用仓储实现。
 * 20261026-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同回款计划仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmExpenseRepositoryImpl implements FeCrmExpenseRepository {

    private final FeCrmExpenseMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：/list 是给下拉框用的，不加上限会把整表拉进内存 */
    private static final int LIST_LIMIT = 1000;

    @Override
    public FeCrmExpense selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmExpensePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmExpensePO::getId, id)
                .eq(FeCrmExpensePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmExpenseConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmExpense> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmExpensePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmExpensePO::getId, ids)
                .eq(FeCrmExpensePO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmExpense> byId = new LinkedHashMap<>();
        for (FeCrmExpensePO po : mapper.selectList(wrapper)) {
            byId.put(po.getId(), FeCrmExpenseConverter.toDomain(po));
        }
        List<FeCrmExpense> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmExpense entity = byId.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmExpense> selectPage(int pageNum, int pageSize, ExpenseQuery query) {
        LambdaQueryWrapper<FeCrmExpensePO> wrapper = buildWrapper(query);
        Page<FeCrmExpensePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmExpenseConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmExpense> selectList(ExpenseQuery query) {
        LambdaQueryWrapper<FeCrmExpensePO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmExpenseConverter::toDomain)
                .toList();
    }

    @Override
    public Long insert(FeCrmExpense entity) {
        FeCrmExpensePO po = FeCrmExpenseConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmExpense entity) {
        return mapper.updateById(FeCrmExpenseConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmExpense> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmExpensePO> poList = entities.stream()
                .map(FeCrmExpenseConverter::toPO)
                .toList();
        return com.baomidou.mybatisplus.extension.toolkit.Db.updateBatchById(poList) ? poList.size() : 0;
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmExpensePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmExpensePO::getId, id)
                .eq(FeCrmExpensePO::getDelFlag, NOT_DELETED)
                .set(FeCrmExpensePO::getDelFlag, DELETED)
                .set(FeCrmExpensePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /** 查询条件拼装：日期区间落在 expense_date 上 */
    private LambdaQueryWrapper<FeCrmExpensePO> buildWrapper(ExpenseQuery query) {
        LambdaQueryWrapper<FeCrmExpensePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmExpensePO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByDesc(FeCrmExpensePO::getExpenseDate).orderByAsc(FeCrmExpensePO::getId);
        }
        wrapper.eq(query.getCustomerId() != null, FeCrmExpensePO::getCustomerId, query.getCustomerId())
                .eq(query.getOpportunityId() != null, FeCrmExpensePO::getOpportunityId, query.getOpportunityId())
                .eq(query.getOrderId() != null, FeCrmExpensePO::getOrderId, query.getOrderId())
                .eq(query.getOwnerId() != null, FeCrmExpensePO::getOwnerId, query.getOwnerId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeCrmExpensePO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getExpenseType()), FeCrmExpensePO::getExpenseType, query.getExpenseType())
                .ge(query.getDateStart() != null, FeCrmExpensePO::getExpenseDate, query.getDateStart())
                .le(query.getDateEnd() != null, FeCrmExpensePO::getExpenseDate, query.getDateEnd());
        if (StringUtils.isNotBlank(query.getKeyword())) {
            String keyword = query.getKeyword();
            wrapper.and(w -> w.like(FeCrmExpensePO::getExpenseNo, keyword)
                    .or().like(FeCrmExpensePO::getCustomerName, keyword)
                    .or().like(FeCrmExpensePO::getOpportunityName, keyword));
        }
        return wrapper.orderByDesc(FeCrmExpensePO::getExpenseDate).orderByAsc(FeCrmExpensePO::getId);
    }
}
