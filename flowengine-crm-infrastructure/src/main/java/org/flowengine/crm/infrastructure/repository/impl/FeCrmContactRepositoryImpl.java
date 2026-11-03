package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmContact;
import org.flowengine.crm.domain.support.CrmFlagSupport;
import org.flowengine.crm.domain.query.ContactQuery;
import org.flowengine.crm.domain.repository.FeCrmContactRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmContactMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmContactPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmContactConverter;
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
 * 联系人仓储实现。
 * 20261026-chenweihua：显式 del_flag 条件与显式逻辑删除，不加 @TableLogic。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmContactRepositoryImpl implements FeCrmContactRepository {

    private final FeCrmContactMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的兜底上限：调用方应自行收敛条数，这里再兜一层防止全表拉取 */
    private static final int LIST_LIMIT = 1000;

    /** 合并客户时单个客户下的联系人上限：超过这个量说明合并动作本身过重，应当拒绝而非静默截断 */
    private static final int MERGE_LIMIT = 1000;

    /**
     * 可排序字段白名单（BP-02）。
     * key 是前端排序面板传的字段名，value 是真实列引用 —— 用列引用而不是列名字符串，
     * 列名写错编译期就报「找不到符号」，且 orderBy 永远只当 Map 的 key，拼不进 SQL。
     */
    private static final Map<String, SFunction<FeCrmContactPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("contactName", FeCrmContactPO::getContactName),
            Map.entry("customerName", FeCrmContactPO::getCustomerName),
            Map.entry("lastContactTime", FeCrmContactPO::getLastContactTime),
            Map.entry("birthday", FeCrmContactPO::getBirthday)
    );


    @Override
    public FeCrmContact selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmContactPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmContactPO::getId, id)
                .eq(FeCrmContactPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmContactConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmContact> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<FeCrmContactPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmContactPO::getId, ids)
                .eq(FeCrmContactPO::getDelFlag, NOT_DELETED);
        List<FeCrmContactPO> records = mapper.selectList(wrapper);
        Map<Long, FeCrmContact> byId = records.stream()
                .map(FeCrmContactConverter::toDomain)
                .collect(Collectors.toMap(FeCrmContact::getId, Function.identity(), (a, b) -> a));
        // 保持入参顺序：批量接口的调用方按入参下标取结果，顺序变了就会张冠李戴
        List<FeCrmContact> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmContact found = byId.get(id);
            if (found != null) {
                ordered.add(found);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmContact> selectPage(int pageNum, int pageSize, ContactQuery query) {
        LambdaQueryWrapper<FeCrmContactPO> wrapper = buildWrapper(query);
        CrmSortSupport.apply(wrapper, query.getOrderBy(), query.getOrderDirection(), SORT_WHITELIST,
                FeCrmContactPO::getId, FeCrmContactPO::getCreateTime);
        Page<FeCrmContactPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmContactConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmContact> selectList(ContactQuery query) {
        LambdaQueryWrapper<FeCrmContactPO> wrapper = buildWrapper(query);
        CrmSortSupport.apply(wrapper, query.getOrderBy(), query.getOrderDirection(), SORT_WHITELIST,
                FeCrmContactPO::getId, FeCrmContactPO::getCreateTime);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream().map(FeCrmContactConverter::toDomain).toList();
    }

    @Override
    public List<FeCrmContact> selectByCustomerId(Long customerId) {
        if (customerId == null) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<FeCrmContactPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmContactPO::getCustomerId, customerId)
                .eq(FeCrmContactPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeCrmContactPO::getId)
                .last("LIMIT " + MERGE_LIMIT);
        return mapper.selectList(wrapper).stream().map(FeCrmContactConverter::toDomain).toList();
    }

    @Override
    public Long insert(FeCrmContact entity) {
        FeCrmContactPO po = FeCrmContactConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmContact entity) {
        return mapper.updateById(FeCrmContactConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmContact> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmContactPO> records = entities.stream().map(FeCrmContactConverter::toPO).toList();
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
        LambdaUpdateWrapper<FeCrmContactPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmContactPO::getId, id)
                .eq(FeCrmContactPO::getDelFlag, NOT_DELETED)
                .set(FeCrmContactPO::getDelFlag, DELETED)
                .set(FeCrmContactPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /**
     * 统计同手机号联系人数。
     * 20261026-chenweihua：只算 del_flag='0' 的记录 —— 已删除的联系人不占号码，
     * 否则删掉重录会撞上自己留下的旧号。
     */
    @Override
    public long countByPhone(String phone, Long excludeId) {
        if (StringUtils.isBlank(phone)) {
            return 0L;
        }
        LambdaQueryWrapper<FeCrmContactPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmContactPO::getPhone, phone)
                .eq(FeCrmContactPO::getDelFlag, NOT_DELETED)
                .ne(excludeId != null, FeCrmContactPO::getId, excludeId);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    /**
     * 按手机号查联系人（只查未删除）。
     * 20261102-chenweihua（BP-06）：批量导入联系人时用它判重 ——
     * 联系人的业务身份是手机号，同名不同人太常见，按姓名判重会错并。
     */
    @Override
    public FeCrmContact selectByPhone(String phone) {
        if (StringUtils.isBlank(phone)) {
            return null;
        }
        LambdaQueryWrapper<FeCrmContactPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmContactPO::getPhone, phone.trim())
                .eq(FeCrmContactPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeCrmContactPO::getId)
                .last("LIMIT 1");
        FeCrmContactPO po = mapper.selectOne(wrapper);
        return po == null ? null : FeCrmContactConverter.toDomain(po);
    }

    /**
     * 统计同邮箱联系人数。
     * 20261026-chenweihua：只算 del_flag='0' 的记录，理由与手机号统计一致。
     */
    @Override
    public long countByEmail(String email, Long excludeId) {
        if (StringUtils.isBlank(email)) {
            return 0L;
        }
        LambdaQueryWrapper<FeCrmContactPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmContactPO::getEmail, email)
                .eq(FeCrmContactPO::getDelFlag, NOT_DELETED)
                .ne(excludeId != null, FeCrmContactPO::getId, excludeId);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    /**
     * 统计同微信号联系人数。
     * 20261026-chenweihua：只算 del_flag='0' 的记录，理由与手机号统计一致。
     */
    @Override
    public long countByWechat(String wechat, Long excludeId) {
        if (StringUtils.isBlank(wechat)) {
            return 0L;
        }
        LambdaQueryWrapper<FeCrmContactPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmContactPO::getWechat, wechat)
                .eq(FeCrmContactPO::getDelFlag, NOT_DELETED)
                .ne(excludeId != null, FeCrmContactPO::getId, excludeId);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    /**
     * 组装查询条件。
     * 20261026-chenweihua：分页与列表两条路径复用同一份条件组装，口径不分叉。
     *
     * <p>20261101-chenweihua（BP-08）：补齐原型筛选栏的其余筛选项 ——
     * 角色 / 生日区间 / 最后联系区间 / 所属客户最后跟进区间。
     * 此前前端把这些参数发过来了，但 Query 里没有对应字段，Spring 绑定不上就静默忽略，
     * 表现是「点了筛选没反应」。
     */
    private LambdaQueryWrapper<FeCrmContactPO> buildWrapper(ContactQuery query) {
        LambdaQueryWrapper<FeCrmContactPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmContactPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getCustomerId() != null, FeCrmContactPO::getCustomerId, query.getCustomerId())
                .eq(query.getOwnerId() != null, FeCrmContactPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FeCrmContactPO::getDeptId, query.getDeptId())
                .eq(query.getIsKey() != null, FeCrmContactPO::getIsKey, CrmFlagSupport.toFlag(query.getIsKey()))
                .eq(StringUtils.isNotBlank(query.getRole()), FeCrmContactPO::getRole, query.getRole())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FeCrmContactPO::getContactName, query.getKeyword())
                        .or().like(FeCrmContactPO::getPhone, query.getKeyword()))
                .ge(query.getBirthdayStart() != null, FeCrmContactPO::getBirthday, query.getBirthdayStart())
                .le(query.getBirthdayEnd() != null, FeCrmContactPO::getBirthday, query.getBirthdayEnd())
                .ge(query.getLastContactStart() != null, FeCrmContactPO::getLastContactTime, query.getLastContactStart())
                .le(query.getLastContactEnd() != null, FeCrmContactPO::getLastContactTime, query.getLastContactEnd())
                .ge(query.getDateStart() != null, FeCrmContactPO::getCreateTime,
                        query.getDateStart() == null ? null : query.getDateStart().atStartOfDay())
                .le(query.getDateEnd() != null, FeCrmContactPO::getCreateTime,
                        query.getDateEnd() == null ? null : LocalDateTime.of(query.getDateEnd(), LocalTime.MAX));
        applyLastFollowupRange(wrapper, query.getLastFollowupStart(), query.getLastFollowupEnd());
        return wrapper;
    }

    /**
     * 「最后跟进」筛的是**所属客户**的最后跟进时间（fe_crm_customer.last_followup_time），
     * 联系人表自己没这个字段 ⇒ 只能先按客户筛出 id 集合再取这些客户的联系人。
     *
     * <p>用 {@code apply} 的位置占位符（{@code {0}} / {@code {1}}）而不是拼字符串：
     * 值一律走预编译参数，SQL 片段本身是固定文本，没有用户输入拼进去。
     * 租户条件不手工写 —— 本仓库所有查询都不手写 tenant_id，由 MyBatis-Plus 的租户拦截器统一加。
     */
    private void applyLastFollowupRange(LambdaQueryWrapper<FeCrmContactPO> wrapper,
                                        LocalDateTime start, LocalDateTime end) {
        if (start == null && end == null) {
            return;
        }
        StringBuilder sql = new StringBuilder("customer_id IN (SELECT id FROM fe_crm_customer WHERE del_flag = '0'");
        List<Object> params = new ArrayList<>();
        if (start != null) {
            sql.append(" AND last_followup_time >= {").append(params.size()).append('}');
            params.add(start);
        }
        if (end != null) {
            sql.append(" AND last_followup_time <= {").append(params.size()).append('}');
            params.add(end);
        }
        sql.append(')');
        wrapper.apply(sql.toString(), params.toArray());
    }
}
