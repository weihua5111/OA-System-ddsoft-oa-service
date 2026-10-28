package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmFollowup;
import org.flowengine.crm.domain.query.FollowupQuery;
import org.flowengine.crm.domain.repository.FeCrmFollowupRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmFollowupMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmFollowupPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmFollowupConverter;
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
 * 跟进记录仓储实现。
 * 20261026-chenweihua：显式 del_flag 条件与显式逻辑删除，不加 @TableLogic。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmFollowupRepositoryImpl implements FeCrmFollowupRepository {

    private final FeCrmFollowupMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的兜底上限：调用方应自行收敛条数，这里再兜一层防止全表拉取 */
    private static final int LIST_LIMIT = 1000;

    /** 合并客户时单个业务对象下的跟进记录上限 */
    private static final int MERGE_LIMIT = 1000;

    @Override
    public FeCrmFollowup selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmFollowupPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmFollowupPO::getId, id)
                .eq(FeCrmFollowupPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmFollowupConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmFollowup> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<FeCrmFollowupPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmFollowupPO::getId, ids)
                .eq(FeCrmFollowupPO::getDelFlag, NOT_DELETED);
        List<FeCrmFollowupPO> records = mapper.selectList(wrapper);
        Map<Long, FeCrmFollowup> byId = records.stream()
                .map(FeCrmFollowupConverter::toDomain)
                .collect(Collectors.toMap(FeCrmFollowup::getId, Function.identity(), (a, b) -> a));
        // 保持入参顺序：批量接口的调用方按入参下标取结果，顺序变了就会张冠李戴
        List<FeCrmFollowup> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmFollowup found = byId.get(id);
            if (found != null) {
                ordered.add(found);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmFollowup> selectPage(int pageNum, int pageSize, FollowupQuery query) {
        LambdaQueryWrapper<FeCrmFollowupPO> wrapper = buildWrapper(query);
        wrapper.orderByDesc(FeCrmFollowupPO::getFollowTime)
                .orderByAsc(FeCrmFollowupPO::getId);
        Page<FeCrmFollowupPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmFollowupConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmFollowup> selectList(FollowupQuery query) {
        LambdaQueryWrapper<FeCrmFollowupPO> wrapper = buildWrapper(query);
        wrapper.orderByDesc(FeCrmFollowupPO::getFollowTime)
                .orderByAsc(FeCrmFollowupPO::getId)
                .last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream().map(FeCrmFollowupConverter::toDomain).toList();
    }

    @Override
    public List<FeCrmFollowup> selectByBiz(String bizType, Long bizId) {
        if (bizType == null || bizId == null) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<FeCrmFollowupPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmFollowupPO::getBizType, bizType)
                .eq(FeCrmFollowupPO::getBizId, bizId)
                .eq(FeCrmFollowupPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeCrmFollowupPO::getId)
                .last("LIMIT " + MERGE_LIMIT);
        return mapper.selectList(wrapper).stream().map(FeCrmFollowupConverter::toDomain).toList();
    }

    @Override
    public Long insert(FeCrmFollowup entity) {
        FeCrmFollowupPO po = FeCrmFollowupConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmFollowup entity) {
        return mapper.updateById(FeCrmFollowupConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmFollowup> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmFollowupPO> records = entities.stream().map(FeCrmFollowupConverter::toPO).toList();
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
        LambdaUpdateWrapper<FeCrmFollowupPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmFollowupPO::getId, id)
                .eq(FeCrmFollowupPO::getDelFlag, NOT_DELETED)
                .set(FeCrmFollowupPO::getDelFlag, DELETED)
                .set(FeCrmFollowupPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /**
     * 组装查询条件。
     * 20261026-chenweihua：分页与列表两条路径复用同一份条件组装，口径不分叉。
     */
    private LambdaQueryWrapper<FeCrmFollowupPO> buildWrapper(FollowupQuery query) {
        LambdaQueryWrapper<FeCrmFollowupPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmFollowupPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getBizType()), FeCrmFollowupPO::getBizType, query.getBizType())
                .eq(query.getBizId() != null, FeCrmFollowupPO::getBizId, query.getBizId())
                .eq(StringUtils.isNotBlank(query.getFollowType()),
                        FeCrmFollowupPO::getFollowType, query.getFollowType())
                .eq(query.getCreatorId() != null, FeCrmFollowupPO::getCreatorId, query.getCreatorId())
                .eq(query.getDeptId() != null, FeCrmFollowupPO::getDeptId, query.getDeptId())
                .like(StringUtils.isNotBlank(query.getKeyword()),
                        FeCrmFollowupPO::getContent, query.getKeyword())
                .ge(query.getDateStart() != null, FeCrmFollowupPO::getFollowTime,
                        query.getDateStart() == null ? null : query.getDateStart().atStartOfDay())
                .le(query.getDateEnd() != null, FeCrmFollowupPO::getFollowTime,
                        query.getDateEnd() == null ? null : LocalDateTime.of(query.getDateEnd(), LocalTime.MAX));
        return wrapper;
    }
}
