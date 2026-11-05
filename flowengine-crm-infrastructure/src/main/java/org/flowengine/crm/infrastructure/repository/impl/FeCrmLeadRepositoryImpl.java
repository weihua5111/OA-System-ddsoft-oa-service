package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmLead;
import org.flowengine.crm.domain.support.CrmFlagSupport;
import org.flowengine.crm.domain.query.LeadQuery;
import org.flowengine.crm.domain.repository.FeCrmLeadRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmLeadMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmLeadPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmLeadConverter;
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
 * 销售线索仓储实现。
 * 20261026-chenweihua：显式 del_flag 条件与显式逻辑删除，不加 @TableLogic，
 * 理由与客户仓储一致（客户/线索删除后仍需可查）。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmLeadRepositoryImpl implements FeCrmLeadRepository {

    private final FeCrmLeadMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的兜底上限：调用方应自行收敛条数，这里再兜一层防止全表拉取 */
    private static final int LIST_LIMIT = 1000;

    /**
     * 可排序字段白名单（BP-02）。
     * key 是前端排序面板传的字段名，value 是真实列引用 —— 用列引用而不是列名字符串，
     * 列名写错编译期就报「找不到符号」，且 orderBy 永远只当 Map 的 key，拼不进 SQL。
     */
    private static final Map<String, SFunction<FeCrmLeadPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("leadNo", FeCrmLeadPO::getLeadNo),
            Map.entry("customerName", FeCrmLeadPO::getCustomerName),
            Map.entry("source", FeCrmLeadPO::getSource),
            Map.entry("status", FeCrmLeadPO::getStatus),
            Map.entry("contactName", FeCrmLeadPO::getContactName),
            Map.entry("contactPhone", FeCrmLeadPO::getContactPhone),
            Map.entry("followupCount", FeCrmLeadPO::getFollowupCount),
            Map.entry("lastFollowupTime", FeCrmLeadPO::getLastFollowupTime),
            Map.entry("nextFollowupTime", FeCrmLeadPO::getNextFollowupTime),
            Map.entry("remark", FeCrmLeadPO::getRemark),
            Map.entry("deptId", FeCrmLeadPO::getDeptId),
            Map.entry("createTime", FeCrmLeadPO::getCreateTime),
            Map.entry("updateTime", FeCrmLeadPO::getUpdateTime)
    );


    @Override
    public FeCrmLead selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmLeadPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmLeadPO::getId, id)
                .eq(FeCrmLeadPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmLeadConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmLead> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<FeCrmLeadPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmLeadPO::getId, ids)
                .eq(FeCrmLeadPO::getDelFlag, NOT_DELETED);
        List<FeCrmLeadPO> records = mapper.selectList(wrapper);
        Map<Long, FeCrmLead> byId = records.stream()
                .map(FeCrmLeadConverter::toDomain)
                .collect(Collectors.toMap(FeCrmLead::getId, Function.identity(), (a, b) -> a));
        // 保持入参顺序：批量接口的调用方按入参下标取结果，顺序变了就会张冠李戴
        List<FeCrmLead> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmLead found = byId.get(id);
            if (found != null) {
                ordered.add(found);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmLead> selectPage(int pageNum, int pageSize, LeadQuery query) {
        LambdaQueryWrapper<FeCrmLeadPO> wrapper = buildWrapper(query);
        wrapper.orderByDesc(FeCrmLeadPO::getIsTop);
        // 20261105-chenweihua（BP-14）：置顶的记录排最前 —— 放在用户排序之前，
        // 用户自己选的排序仍然是第二排序键。
        CrmSortSupport.apply(wrapper, query.getOrderBy(), query.getOrderDirection(), SORT_WHITELIST,
                FeCrmLeadPO::getId, FeCrmLeadPO::getCreateTime);
        Page<FeCrmLeadPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmLeadConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmLead> selectList(LeadQuery query) {
        LambdaQueryWrapper<FeCrmLeadPO> wrapper = buildWrapper(query);
        wrapper.orderByDesc(FeCrmLeadPO::getIsTop);
        // 20261105-chenweihua（BP-14）：置顶的记录排最前 —— 放在用户排序之前，
        // 用户自己选的排序仍然是第二排序键。
        CrmSortSupport.apply(wrapper, query.getOrderBy(), query.getOrderDirection(), SORT_WHITELIST,
                FeCrmLeadPO::getId, FeCrmLeadPO::getCreateTime);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream().map(FeCrmLeadConverter::toDomain).toList();
    }

    @Override
    public Long insert(FeCrmLead entity) {
        FeCrmLeadPO po = FeCrmLeadConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmLead entity) {
        return mapper.updateById(FeCrmLeadConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmLead> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmLeadPO> records = entities.stream().map(FeCrmLeadConverter::toPO).toList();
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
        LambdaUpdateWrapper<FeCrmLeadPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmLeadPO::getId, id)
                .eq(FeCrmLeadPO::getDelFlag, NOT_DELETED)
                .set(FeCrmLeadPO::getDelFlag, DELETED)
                .set(FeCrmLeadPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /**
     * 统计同名线索数。
     * 20261026-chenweihua：只算 del_flag='0' 的记录，理由与客户同名统计一致。
     */
    @Override
    public long countByLeadName(String leadName, Long excludeId) {
        if (StringUtils.isBlank(leadName)) {
            return 0L;
        }
        LambdaQueryWrapper<FeCrmLeadPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmLeadPO::getLeadName, leadName)
                .eq(FeCrmLeadPO::getDelFlag, NOT_DELETED)
                .ne(excludeId != null, FeCrmLeadPO::getId, excludeId);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    /**
     * 按线索名称查线索（只查未删除）。
     * 20261102-chenweihua（BP-06）：批量导入线索时用它判重 ——
     * 同名线索多半是同一来源重复提交，重复入库会让跟进工作量翻倍。
     */
    @Override
    public FeCrmLead selectByLeadName(String leadName) {
        if (StringUtils.isBlank(leadName)) {
            return null;
        }
        LambdaQueryWrapper<FeCrmLeadPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmLeadPO::getLeadName, leadName.trim())
                .eq(FeCrmLeadPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeCrmLeadPO::getId)
                .last("LIMIT 1");
        FeCrmLeadPO po = mapper.selectOne(wrapper);
        return po == null ? null : FeCrmLeadConverter.toDomain(po);
    }

    /**
     * 统计同手机号线索数。
     * 20261026-chenweihua：只算 del_flag='0' 的记录，理由与客户同名统计一致。
     */
    @Override
    public long countByContactPhone(String contactPhone, Long excludeId) {
        if (StringUtils.isBlank(contactPhone)) {
            return 0L;
        }
        LambdaQueryWrapper<FeCrmLeadPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmLeadPO::getContactPhone, contactPhone)
                .eq(FeCrmLeadPO::getDelFlag, NOT_DELETED)
                .ne(excludeId != null, FeCrmLeadPO::getId, excludeId);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    /**
     * 按联系电话查线索（只查未删除）。
     * 20261102-chenweihua（BP-06）：批量导入线索时用它判重 ——
     * 同一个号码挂在两条线索上，等于把同一个自然人算成两个商机。
     */
    @Override
    public FeCrmLead selectByContactPhone(String contactPhone) {
        if (StringUtils.isBlank(contactPhone)) {
            return null;
        }
        LambdaQueryWrapper<FeCrmLeadPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmLeadPO::getContactPhone, contactPhone.trim())
                .eq(FeCrmLeadPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeCrmLeadPO::getId)
                .last("LIMIT 1");
        FeCrmLeadPO po = mapper.selectOne(wrapper);
        return po == null ? null : FeCrmLeadConverter.toDomain(po);
    }

    /**
     * 统计同邮箱线索数。
     * 20261026-chenweihua：只算 del_flag='0' 的记录，理由与客户同名统计一致。
     */
    @Override
    public long countByContactEmail(String contactEmail, Long excludeId) {
        if (StringUtils.isBlank(contactEmail)) {
            return 0L;
        }
        LambdaQueryWrapper<FeCrmLeadPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmLeadPO::getContactEmail, contactEmail)
                .eq(FeCrmLeadPO::getDelFlag, NOT_DELETED)
                .ne(excludeId != null, FeCrmLeadPO::getId, excludeId);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    /**
     * 组装查询条件。
     * 20261026-chenweihua：分页与列表两条路径复用同一份条件组装，口径不分叉。
     */
    private LambdaQueryWrapper<FeCrmLeadPO> buildWrapper(LeadQuery query) {
        LambdaQueryWrapper<FeCrmLeadPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmLeadPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getStatus()), FeCrmLeadPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getSource()), FeCrmLeadPO::getSource, query.getSource())
                .eq(query.getLevel() != null, FeCrmLeadPO::getLevel, query.getLevel())
                .eq(query.getIsPublic() != null, FeCrmLeadPO::getIsPublic, CrmFlagSupport.toFlag(query.getIsPublic()))
                // 20261102-chenweihua（BP-12）：角色 / 尊称是原型高级搜索面板里的两个筛选位，
                // 此前因为线索表没有这两列而标灰；列补上后一并解禁
                .eq(StringUtils.isNotBlank(query.getRole()), FeCrmLeadPO::getRole, query.getRole())
                .eq(StringUtils.isNotBlank(query.getHonorific()), FeCrmLeadPO::getHonorific, query.getHonorific())
                .eq(query.getOwnerId() != null, FeCrmLeadPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FeCrmLeadPO::getDeptId, query.getDeptId())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FeCrmLeadPO::getLeadName, query.getKeyword())
                        .or().like(FeCrmLeadPO::getLeadNo, query.getKeyword()))
                .ge(query.getDateStart() != null, FeCrmLeadPO::getCreateTime,
                        query.getDateStart() == null ? null : query.getDateStart().atStartOfDay())
                .le(query.getDateEnd() != null, FeCrmLeadPO::getCreateTime,
                        query.getDateEnd() == null ? null : LocalDateTime.of(query.getDateEnd(), LocalTime.MAX))
                // 20261026-chenweihua：原型主筛选行的「最后跟进」筛的是最后跟进时间，
                // 与上面按创建时间的区间是两回事，各自独立过滤
                .ge(query.getLastFollowupStart() != null, FeCrmLeadPO::getLastFollowupTime, query.getLastFollowupStart())
                .le(query.getLastFollowupEnd() != null, FeCrmLeadPO::getLastFollowupTime, query.getLastFollowupEnd());
        return wrapper;
    }

    @Override
    public int updateTopFlag(List<Long> ids, String flag) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        // 20261105-chenweihua（BP-14）：只改 is_top 一列，不走整行 update ——
        // 整行 update 会把调用方没带上的字段按旧值写回去，容易踩掉并发修改。
        LambdaUpdateWrapper<FeCrmLeadPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(FeCrmLeadPO::getIsTop, flag)
                .in(FeCrmLeadPO::getId, ids)
                .eq(FeCrmLeadPO::getDelFlag, NOT_DELETED);
        return mapper.update(null, wrapper);
    }


}
