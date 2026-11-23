package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.support.CrmFlagSupport;
import org.flowengine.crm.domain.query.CustomerQuery;
import org.flowengine.crm.domain.repository.FeCrmCustomerRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmCustomerMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmCustomerPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmCustomerConverter;
import org.flowengine.crm.infrastructure.repository.support.CrmSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 客户仓储实现。
 * 20261026-chenweihua：显式 del_flag 条件与显式逻辑删除 —— 不加 @TableLogic，
 * 因为 @TableLogic 会让「查已删除数据」这类运维查询无处安放，而客户被删除后确实需要查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmCustomerRepositoryImpl implements FeCrmCustomerRepository {

    private final FeCrmCustomerMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 垃圾客户池标记：1 在垃圾池里 */
    private static final String TRASH_FLAG_ON = "1";

    /** 列表查询的兜底上限：调用方应自行收敛条数，这里再兜一层防止全表拉取 */
    private static final int LIST_LIMIT = 1000;

    /**
     * 可排序字段白名单（BP-02）。
     * key 是前端排序面板传的字段名，value 是真实列引用 —— 用列引用而不是列名字符串，
     * 列名写错编译期就报「找不到符号」，且 orderBy 永远只当 Map 的 key，拼不进 SQL。
     */
    private static final Map<String, SFunction<FeCrmCustomerPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("customerName", FeCrmCustomerPO::getCustomerName),
            Map.entry("status", FeCrmCustomerPO::getStatus),
            Map.entry("level", FeCrmCustomerPO::getLevel),
            Map.entry("lastFollowupTime", FeCrmCustomerPO::getLastFollowupTime),
            Map.entry("followupCount", FeCrmCustomerPO::getFollowupCount),
            Map.entry("protectExpireDate", FeCrmCustomerPO::getProtectExpireDate)
    );


    @Override
    public FeCrmCustomer selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmCustomerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmCustomerPO::getId, id)
                .eq(FeCrmCustomerPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmCustomerConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmCustomer> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<FeCrmCustomerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmCustomerPO::getId, ids)
                .eq(FeCrmCustomerPO::getDelFlag, NOT_DELETED);
        List<FeCrmCustomerPO> records = mapper.selectList(wrapper);
        Map<Long, FeCrmCustomer> byId = records.stream()
                .map(FeCrmCustomerConverter::toDomain)
                .collect(Collectors.toMap(FeCrmCustomer::getId, Function.identity(), (a, b) -> a));
        // 保持入参顺序：批量接口的调用方按入参下标取结果，顺序变了就会张冠李戴
        List<FeCrmCustomer> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmCustomer found = byId.get(id);
            if (found != null) {
                ordered.add(found);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmCustomer> selectPage(int pageNum, int pageSize, CustomerQuery query) {
        LambdaQueryWrapper<FeCrmCustomerPO> wrapper = buildWrapper(query);
        wrapper.orderByDesc(FeCrmCustomerPO::getIsTop);
        // 20261105-chenweihua（BP-14）：置顶的记录排最前 —— 放在用户排序之前，
        // 用户自己选的排序仍然是第二排序键。
        CrmSortSupport.apply(wrapper, query.getOrderBy(), query.getOrderDirection(), SORT_WHITELIST,
                FeCrmCustomerPO::getId, FeCrmCustomerPO::getCreateTime);
        Page<FeCrmCustomerPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmCustomerConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmCustomer> selectList(CustomerQuery query) {
        LambdaQueryWrapper<FeCrmCustomerPO> wrapper = buildWrapper(query);
        wrapper.orderByDesc(FeCrmCustomerPO::getIsTop);
        // 20261105-chenweihua（BP-14）：置顶的记录排最前 —— 放在用户排序之前，
        // 用户自己选的排序仍然是第二排序键。
        CrmSortSupport.apply(wrapper, query.getOrderBy(), query.getOrderDirection(), SORT_WHITELIST,
                FeCrmCustomerPO::getId, FeCrmCustomerPO::getCreateTime);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream().map(FeCrmCustomerConverter::toDomain).toList();
    }

    @Override
    public FeCrmCustomer selectByCustomerName(String customerName) {
        if (StringUtils.isBlank(customerName)) {
            return null;
        }
        LambdaQueryWrapper<FeCrmCustomerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmCustomerPO::getCustomerName, customerName.trim())
                .eq(FeCrmCustomerPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeCrmCustomerPO::getId)
                .last("LIMIT 1");
        FeCrmCustomerPO po = mapper.selectOne(wrapper);
        return po == null ? null : FeCrmCustomerConverter.toDomain(po);
    }

    @Override
    public Long insert(FeCrmCustomer entity) {
        FeCrmCustomerPO po = FeCrmCustomerConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmCustomer entity) {
        return mapper.updateById(FeCrmCustomerConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmCustomer> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmCustomerPO> records = entities.stream().map(FeCrmCustomerConverter::toPO).toList();
        return sumAffected(mapper.updateById(records));
    }

    /**
     * 汇总批量更新的影响行数。
     * 20261026-chenweihua：驱动不逐行回报时 MP 给出 SUCCESS_NO_INFO(-2)，
     * 直接求和会把一次成功的批量更新算成 0 行，调用方会误判为「没改到」。
     */
    private int sumAffected(List<BatchResult> results) {
        if (results == null) {
            return 0;
        }
        int affected = 0;
        for (BatchResult result : results) {
            for (int count : result.getUpdateCounts()) {
                affected += count >= 0 ? count : 1;
            }
        }
        return affected;
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmCustomerPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmCustomerPO::getId, id)
                .eq(FeCrmCustomerPO::getDelFlag, NOT_DELETED)
                .set(FeCrmCustomerPO::getDelFlag, DELETED)
                .set(FeCrmCustomerPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /**
     * 统计同名客户数。
     * 20261026-chenweihua：只算 del_flag='0' 的记录 —— 已逻辑删除的客户不占名字，
     * 否则客户删除后这个名字就再也用不了；excludeId 用于改自身资料时排除自己。
     */
    @Override
    public long countByCustomerName(String customerName, Long excludeId) {
        if (StringUtils.isBlank(customerName)) {
            return 0L;
        }
        LambdaQueryWrapper<FeCrmCustomerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmCustomerPO::getCustomerName, customerName)
                .eq(FeCrmCustomerPO::getDelFlag, NOT_DELETED)
                .ne(excludeId != null, FeCrmCustomerPO::getId, excludeId);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    /**
     * 组装查询条件。
     * 20261026-chenweihua：查询条件与 Query 对象一一对应，集中在这一处组装，
     * 分页与列表两条路径复用同一份口径，避免「分页能筛出来、列表筛不出来」。
     */
    private LambdaQueryWrapper<FeCrmCustomerPO> buildWrapper(CustomerQuery query) {
        LambdaQueryWrapper<FeCrmCustomerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmCustomerPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getStatus()), FeCrmCustomerPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getSource()), FeCrmCustomerPO::getSource, query.getSource())
                .eq(StringUtils.isNotBlank(query.getCustomerType()),
                        FeCrmCustomerPO::getCustomerType, query.getCustomerType())
                .eq(query.getLevel() != null, FeCrmCustomerPO::getLevel, query.getLevel())
                .eq(StringUtils.isNotBlank(query.getIndustry()), FeCrmCustomerPO::getIndustry, query.getIndustry())
                .eq(StringUtils.isNotBlank(query.getCity()), FeCrmCustomerPO::getCity, query.getCity())
                .eq(query.getIsPublic() != null, FeCrmCustomerPO::getIsPublic, CrmFlagSupport.toFlag(query.getIsPublic()))
                .eq(query.getIsKey() != null, FeCrmCustomerPO::getIsKey, CrmFlagSupport.toFlag(query.getIsKey()))
                .eq(query.getProtectFlag() != null, FeCrmCustomerPO::getProtectFlag, CrmFlagSupport.toFlag(query.getProtectFlag()))
                // 20261103-chenweihua（BP-10）：垃圾客户只出现在垃圾客户页 ——
                // 不显式指定 isTrash 时一律排除，否则「我的客户」列表里会混进已作废的客户，
                // 同一批客户在两个页签里各出现一次，条数还都对不上。
                .eq(query.getIsTrash() != null, FeCrmCustomerPO::getIsTrash, CrmFlagSupport.toFlag(query.getIsTrash()))
                .ne(query.getIsTrash() == null, FeCrmCustomerPO::getIsTrash, TRASH_FLAG_ON)
                .eq(query.getOwnerId() != null, FeCrmCustomerPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FeCrmCustomerPO::getDeptId, query.getDeptId())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FeCrmCustomerPO::getCustomerName, query.getKeyword())
                        .or().like(FeCrmCustomerPO::getCustomerNo, query.getKeyword()))
                // 20261123-chenweihua：客户名称专用模糊条件（列表页筛选条最左侧搜索框），
                // 与 keyword（名称 OR 编号）是独立条件，同时传时按 AND 叠加
                .like(StringUtils.isNotBlank(query.getCustomerName()),
                        FeCrmCustomerPO::getCustomerName, query.getCustomerName())
                .ge(query.getDateStart() != null, FeCrmCustomerPO::getCreateTime,
                        query.getDateStart() == null ? null : query.getDateStart().atStartOfDay())
                .le(query.getDateEnd() != null, FeCrmCustomerPO::getCreateTime,
                        query.getDateEnd() == null ? null : LocalDateTime.of(query.getDateEnd(), LocalTime.MAX))
                // 20261026-chenweihua：原型主筛选行的「最后跟进」筛的是最后跟进时间，
                // 与上面按创建时间的区间是两回事，各自独立过滤
                .ge(query.getLastFollowupStart() != null, FeCrmCustomerPO::getLastFollowupTime, query.getLastFollowupStart())
                .le(query.getLastFollowupEnd() != null, FeCrmCustomerPO::getLastFollowupTime, query.getLastFollowupEnd());
        return wrapper;
    }

    @Override
    public int updateTopFlag(List<Long> ids, String flag) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        // 20261105-chenweihua（BP-14）：只改 is_top 一列，不走整行 update ——
        // 整行 update 会把调用方没带上的字段按旧值写回去，容易踩掉并发修改。
        LambdaUpdateWrapper<FeCrmCustomerPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(FeCrmCustomerPO::getIsTop, flag)
                .in(FeCrmCustomerPO::getId, ids)
                .eq(FeCrmCustomerPO::getDelFlag, NOT_DELETED);
        return mapper.update(null, wrapper);
    }


}
