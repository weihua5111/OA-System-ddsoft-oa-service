package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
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
import org.flowengine.crm.infrastructure.repository.support.CrmSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.LocalTime;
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

    /**
     * 可排序字段白名单（BP-02）。
     * key 是前端排序面板传的字段名，value 是真实列引用 —— 用列引用而不是列名字符串，
     * 列名写错编译期就报「找不到符号」，且 orderBy 永远只当 Map 的 key，拼不进 SQL。
     */
    private static final Map<String, SFunction<FeCrmOpportunityPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("oppName", FeCrmOpportunityPO::getOppName),
            Map.entry("customerName", FeCrmOpportunityPO::getCustomerName),
            Map.entry("amount", FeCrmOpportunityPO::getAmount),
            Map.entry("lastFollowupTime", FeCrmOpportunityPO::getLastFollowupTime),
            Map.entry("expectedCloseDate", FeCrmOpportunityPO::getExpectedCloseDate)
    );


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
        wrapper.orderByDesc(FeCrmOpportunityPO::getIsTop);
        // 20261105-chenweihua（BP-14）：置顶的记录排最前 —— 放在用户排序之前，
        // 用户自己选的排序仍然是第二排序键。
        CrmSortSupport.apply(wrapper, query.getOrderBy(), query.getOrderDirection(), SORT_WHITELIST,
                FeCrmOpportunityPO::getId, FeCrmOpportunityPO::getCreateTime);
        Page<FeCrmOpportunityPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmOpportunityConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmOpportunity> selectList(OpportunityQuery query) {
        LambdaQueryWrapper<FeCrmOpportunityPO> wrapper = buildWrapper(query);
        wrapper.orderByDesc(FeCrmOpportunityPO::getIsTop);
        // 20261105-chenweihua（BP-14）：置顶的记录排最前 —— 放在用户排序之前，
        // 用户自己选的排序仍然是第二排序键。
        CrmSortSupport.apply(wrapper, query.getOrderBy(), query.getOrderDirection(), SORT_WHITELIST,
                FeCrmOpportunityPO::getId, FeCrmOpportunityPO::getCreateTime);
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
                // 20261030-chenweihua（BP-09）：来源 / 分类 / 类型三列是原型主筛选位与高级搜索面板的必备项
                .eq(StringUtils.isNotBlank(query.getSource()), FeCrmOpportunityPO::getSource, query.getSource())
                .eq(StringUtils.isNotBlank(query.getCategory()), FeCrmOpportunityPO::getCategory, query.getCategory())
                .eq(StringUtils.isNotBlank(query.getOppType()), FeCrmOpportunityPO::getOppType, query.getOppType())
                // 20261030-chenweihua（BP-09）：获取日期落在 create_time，
                // 预计签单日期落在 expected_close_date —— 两个日期位各落各的列，不能混用
                .ge(query.getDateStart() != null, FeCrmOpportunityPO::getCreateTime,
                        query.getDateStart() == null ? null : query.getDateStart().atStartOfDay())
                .le(query.getDateEnd() != null, FeCrmOpportunityPO::getCreateTime,
                        query.getDateEnd() == null ? null : LocalDateTime.of(query.getDateEnd(), LocalTime.MAX))
                .ge(query.getExpectedCloseStart() != null, FeCrmOpportunityPO::getExpectedCloseDate,
                        query.getExpectedCloseStart())
                .le(query.getExpectedCloseEnd() != null, FeCrmOpportunityPO::getExpectedCloseDate,
                        query.getExpectedCloseEnd())
                .ge(query.getAmountMin() != null, FeCrmOpportunityPO::getAmount, query.getAmountMin())
                .le(query.getAmountMax() != null, FeCrmOpportunityPO::getAmount, query.getAmountMax())
                // 20261030-chenweihua（BP-09）：成交机率区间
                .ge(query.getProbabilityMin() != null, FeCrmOpportunityPO::getProbability, query.getProbabilityMin())
                .le(query.getProbabilityMax() != null, FeCrmOpportunityPO::getProbability, query.getProbabilityMax())
                // 20261030-chenweihua（BP-09）：最后跟进 / 下次跟进区间
                .ge(query.getLastFollowupStart() != null, FeCrmOpportunityPO::getLastFollowupTime,
                        query.getLastFollowupStart())
                .le(query.getLastFollowupEnd() != null, FeCrmOpportunityPO::getLastFollowupTime,
                        query.getLastFollowupEnd())
                .ge(query.getNextFollowupStart() != null, FeCrmOpportunityPO::getNextFollowupTime,
                        query.getNextFollowupStart())
                .le(query.getNextFollowupEnd() != null, FeCrmOpportunityPO::getNextFollowupTime,
                        query.getNextFollowupEnd())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w.like(FeCrmOpportunityPO::getOppNo, query.getKeyword())
                        .or().like(FeCrmOpportunityPO::getOppName, query.getKeyword())
                        .or().like(FeCrmOpportunityPO::getCustomerName, query.getKeyword()));
        return wrapper;
    }

    @Override
    public int updateTopFlag(List<Long> ids, String flag) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        // 20261105-chenweihua（BP-14）：只改 is_top 一列，不走整行 update ——
        // 整行 update 会把调用方没带上的字段按旧值写回去，容易踩掉并发修改。
        LambdaUpdateWrapper<FeCrmOpportunityPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(FeCrmOpportunityPO::getIsTop, flag)
                .in(FeCrmOpportunityPO::getId, ids)
                .eq(FeCrmOpportunityPO::getDelFlag, NOT_DELETED);
        return mapper.update(null, wrapper);
    }


}
