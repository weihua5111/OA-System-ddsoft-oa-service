package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmOpportunity;
import org.flowengine.crm.domain.query.OpportunityQuery;
import org.flowengine.crm.domain.repository.FeCrmOpportunityRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmOpportunityMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmOpportunityPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmOpportunityConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261026-chenweihua
 * 商机仓储实现。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导，
 * 改列名时编译期就能发现，不会像字符串 SQL 那样到运行时才炸。
 *
 * <p><b>显式 del_flag 条件 + 显式逻辑删除</b>：不加 @TableLogic，
 * 逻辑删除走一条带条件的 UPDATE，删错了还能按 del_flag 捞回来排查。
 */
@Repository
@RequiredArgsConstructor
public class FeCrmOpportunityRepositoryImpl implements FeCrmOpportunityRepository {

    private final FeCrmOpportunityMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表接口的条数上限，防止下拉框被十万条商机拖垮 */
    private static final int LIST_LIMIT = 200;

    @Override
    public FeCrmOpportunity selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmOpportunityPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmOpportunityPO::getId, id)
                .eq(FeCrmOpportunityPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmOpportunityConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmOpportunity> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmOpportunityPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmOpportunityPO::getId, ids)
                .eq(FeCrmOpportunityPO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmOpportunity> found = new HashMap<>();
        for (FeCrmOpportunityPO po : mapper.selectList(wrapper)) {
            FeCrmOpportunity entity = FeCrmOpportunityConverter.toDomain(po);
            found.put(entity.getId(), entity);
        }
        // 按入参顺序回填：in 查询的返回顺序由数据库决定，调用方依赖顺序时不能直接返回
        List<FeCrmOpportunity> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmOpportunity entity = found.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmOpportunity> selectPage(int pageNum, int pageSize, OpportunityQuery query) {
        LambdaQueryWrapper<FeCrmOpportunityPO> wrapper = buildWrapper(query);
        Page<FeCrmOpportunityPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmOpportunityConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmOpportunity> selectList(OpportunityQuery query) {
        LambdaQueryWrapper<FeCrmOpportunityPO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream().map(FeCrmOpportunityConverter::toDomain).toList();
    }

    @Override
    public Long insert(FeCrmOpportunity entity) {
        FeCrmOpportunityPO po = FeCrmOpportunityConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmOpportunity entity) {
        return mapper.updateById(FeCrmOpportunityConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmOpportunity> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmOpportunityPO> poList = entities.stream().map(FeCrmOpportunityConverter::toPO).toList();
        return mapper.updateById(poList).stream()
                .mapToInt(result -> result.getUpdateCounts() == null ? 0 : Arrays.stream(result.getUpdateCounts()).sum())
                .sum();
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmOpportunityPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmOpportunityPO::getId, id)
                .eq(FeCrmOpportunityPO::getDelFlag, NOT_DELETED)
                .set(FeCrmOpportunityPO::getDelFlag, DELETED)
                .set(FeCrmOpportunityPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /** 查询条件拼装：查询条件为 null 时只保留未删除条件 */
    private LambdaQueryWrapper<FeCrmOpportunityPO> buildWrapper(OpportunityQuery query) {
        LambdaQueryWrapper<FeCrmOpportunityPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmOpportunityPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getOwnerId() != null, FeCrmOpportunityPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FeCrmOpportunityPO::getDeptId, query.getDeptId())
                .eq(query.getCustomerId() != null, FeCrmOpportunityPO::getCustomerId, query.getCustomerId())
                .eq(StringUtils.isNotBlank(query.getStage()), FeCrmOpportunityPO::getStage, query.getStage())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeCrmOpportunityPO::getStatus, query.getStatus())
                .ge(query.getDateStart() != null, FeCrmOpportunityPO::getExpectedCloseDate, query.getDateStart())
                .le(query.getDateEnd() != null, FeCrmOpportunityPO::getExpectedCloseDate, query.getDateEnd())
                .ge(query.getAmountMin() != null, FeCrmOpportunityPO::getAmount, query.getAmountMin())
                .le(query.getAmountMax() != null, FeCrmOpportunityPO::getAmount, query.getAmountMax())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w.like(FeCrmOpportunityPO::getOppNo, query.getKeyword())
                        .or().like(FeCrmOpportunityPO::getOppName, query.getKeyword())
                        .or().like(FeCrmOpportunityPO::getCustomerName, query.getKeyword()))
                .orderByDesc(FeCrmOpportunityPO::getCreateTime)
                .orderByDesc(FeCrmOpportunityPO::getId);
        return wrapper;
    }
}
