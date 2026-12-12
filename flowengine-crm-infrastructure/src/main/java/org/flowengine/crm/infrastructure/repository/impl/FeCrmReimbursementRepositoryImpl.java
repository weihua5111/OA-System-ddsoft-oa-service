package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmReimbursement;
import org.flowengine.crm.domain.query.ReimbursementQuery;
import org.flowengine.crm.domain.repository.FeCrmReimbursementRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmReimbursementMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmReimbursementPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmReimbursementConverter;
import org.flowengine.crm.infrastructure.repository.support.CrmBatchSupport;
import org.flowengine.crm.infrastructure.repository.support.CrmSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 报销单仓储实现。
 * 显式 del_flag 条件与显式逻辑删除，理由同回款计划仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmReimbursementRepositoryImpl implements FeCrmReimbursementRepository {

    private final FeCrmReimbursementMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：/list 是给下拉框用的，不加上限会把整表拉进内存 */
    private static final int LIST_LIMIT = 1000;

    /**
     * 可排序字段白名单（BP-02）。
     * key 是前端排序面板传的字段名，value 是真实列引用 —— 用列引用而不是列名字符串，
     * 列名写错编译期就报「找不到符号」，且 orderBy 永远只当 Map 的 key，拼不进 SQL。
     */
    private static final Map<String, SFunction<FeCrmReimbursementPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("reimbursementNo", FeCrmReimbursementPO::getReimbursementNo),
            Map.entry("applyTime", FeCrmReimbursementPO::getApplyTime),
            Map.entry("amount", FeCrmReimbursementPO::getAmount),
            Map.entry("status", FeCrmReimbursementPO::getStatus)
    );


    @Override
    public FeCrmReimbursement selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmReimbursementPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmReimbursementPO::getId, id)
                .eq(FeCrmReimbursementPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmReimbursementConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmReimbursement> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmReimbursementPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmReimbursementPO::getId, ids)
                .eq(FeCrmReimbursementPO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmReimbursement> byId = new LinkedHashMap<>();
        for (FeCrmReimbursementPO po : mapper.selectList(wrapper)) {
            byId.put(po.getId(), FeCrmReimbursementConverter.toDomain(po));
        }
        List<FeCrmReimbursement> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmReimbursement entity = byId.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmReimbursement> selectPage(int pageNum, int pageSize, ReimbursementQuery query) {
        LambdaQueryWrapper<FeCrmReimbursementPO> wrapper = buildWrapper(query);
        CrmSortSupport.apply(wrapper, query == null ? null : query.getOrderBy(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeCrmReimbursementPO::getId, FeCrmReimbursementPO::getApplyTime);
        Page<FeCrmReimbursementPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmReimbursementConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmReimbursement> selectList(ReimbursementQuery query) {
        LambdaQueryWrapper<FeCrmReimbursementPO> wrapper = buildWrapper(query);
        // 默认排序与 selectPage 同口径：业务日期倒序 —— create_time 只是入库时间，
        // 补录的历史单据按入库时间排会插到最前，业务列表要按业务发生日期看
        CrmSortSupport.apply(wrapper, query == null ? null : query.getOrderBy(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeCrmReimbursementPO::getId, FeCrmReimbursementPO::getApplyTime);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmReimbursementConverter::toDomain)
                .toList();
    }

    @Override
    public Long insert(FeCrmReimbursement entity) {
        FeCrmReimbursementPO po = FeCrmReimbursementConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmReimbursement entity) {
        return mapper.updateById(FeCrmReimbursementConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmReimbursement> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmReimbursementPO> poList = entities.stream()
                .map(FeCrmReimbursementConverter::toPO)
                .toList();
        return CrmBatchSupport.sumAffected(mapper.updateById(poList));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmReimbursementPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmReimbursementPO::getId, id)
                .eq(FeCrmReimbursementPO::getDelFlag, NOT_DELETED)
                .set(FeCrmReimbursementPO::getDelFlag, DELETED)
                .set(FeCrmReimbursementPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /**
     * 查询条件拼装。
     * apply_time 是 timestamp，dateEnd 用「次日 00:00 开区间」比较 ——
     * 用 le(23:59:59) 的写法会在有毫秒精度时漏掉当天最后一条申请。
     */
    private LambdaQueryWrapper<FeCrmReimbursementPO> buildWrapper(ReimbursementQuery query) {
        LambdaQueryWrapper<FeCrmReimbursementPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmReimbursementPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getApplicantId() != null, FeCrmReimbursementPO::getApplicantId, query.getApplicantId())
                .eq(query.getDeptId() != null, FeCrmReimbursementPO::getDeptId, query.getDeptId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeCrmReimbursementPO::getStatus, query.getStatus())
                .ge(query.getDateStart() != null, FeCrmReimbursementPO::getApplyTime,
                        query.getDateStart() == null ? null : query.getDateStart().atStartOfDay())
                .lt(query.getDateEnd() != null, FeCrmReimbursementPO::getApplyTime,
                        query.getDateEnd() == null ? null : query.getDateEnd().plusDays(1).atStartOfDay());
        if (StringUtils.isNotBlank(query.getKeyword())) {
            String keyword = query.getKeyword();
            wrapper.and(w -> w.like(FeCrmReimbursementPO::getReimbursementNo, keyword)
                    .or().like(FeCrmReimbursementPO::getApplicantName, keyword));
        }
        return wrapper;
    }
}
