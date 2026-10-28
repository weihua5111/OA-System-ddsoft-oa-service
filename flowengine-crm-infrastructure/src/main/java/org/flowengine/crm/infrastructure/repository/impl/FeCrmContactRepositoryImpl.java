package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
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
        wrapper.orderByDesc(FeCrmContactPO::getCreateTime)
                .orderByAsc(FeCrmContactPO::getId);
        Page<FeCrmContactPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmContactConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmContact> selectList(ContactQuery query) {
        LambdaQueryWrapper<FeCrmContactPO> wrapper = buildWrapper(query);
        wrapper.orderByDesc(FeCrmContactPO::getCreateTime)
                .orderByAsc(FeCrmContactPO::getId)
                .last("LIMIT " + LIST_LIMIT);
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
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FeCrmContactPO::getContactName, query.getKeyword())
                        .or().like(FeCrmContactPO::getPhone, query.getKeyword()))
                .ge(query.getDateStart() != null, FeCrmContactPO::getCreateTime,
                        query.getDateStart() == null ? null : query.getDateStart().atStartOfDay())
                .le(query.getDateEnd() != null, FeCrmContactPO::getCreateTime,
                        query.getDateEnd() == null ? null : LocalDateTime.of(query.getDateEnd(), LocalTime.MAX));
        return wrapper;
    }
}
