package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmTarget;
import org.flowengine.crm.domain.enums.TargetScopeEnum;
import org.flowengine.crm.domain.query.TargetQuery;
import org.flowengine.crm.domain.repository.FeCrmTargetRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmTargetMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmTargetPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmTargetConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261026-chenweihua
 * 业绩目标仓储实现。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导，
 * 改列名时编译期就能发现，不会像字符串 SQL 那样到运行时才炸。
 *
 * <p><b>显式 del_flag 条件 + 显式逻辑删除</b>：不加 @TableLogic，
 * 逻辑删除走一条带条件的 UPDATE，删错了还能按 del_flag 捞回来排查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmTargetRepositoryImpl implements FeCrmTargetRepository {

    private final FeCrmTargetMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：/list 是给下拉框用的，不加上限会把整表拉进内存 */
    private static final int LIST_LIMIT = 1000;

    @Override
    public FeCrmTarget selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmTargetPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmTargetPO::getId, id)
                .eq(FeCrmTargetPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmTargetConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmTarget> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmTargetPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmTargetPO::getId, ids)
                .eq(FeCrmTargetPO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmTarget> byId = new LinkedHashMap<>();
        for (FeCrmTargetPO po : mapper.selectList(wrapper)) {
            byId.put(po.getId(), FeCrmTargetConverter.toDomain(po));
        }
        List<FeCrmTarget> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmTarget entity = byId.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmTarget> selectPage(int pageNum, int pageSize, TargetQuery query) {
        LambdaQueryWrapper<FeCrmTargetPO> wrapper = buildWrapper(query);
        Page<FeCrmTargetPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmTargetConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmTarget> selectList(TargetQuery query) {
        LambdaQueryWrapper<FeCrmTargetPO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmTargetConverter::toDomain)
                .toList();
    }

    @Override
    public Long insert(FeCrmTarget entity) {
        FeCrmTargetPO po = FeCrmTargetConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmTarget entity) {
        return mapper.updateById(FeCrmTargetConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmTarget> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmTargetPO> poList = entities.stream()
                .map(FeCrmTargetConverter::toPO)
                .toList();
        return mapper.updateById(poList).stream()
                .mapToInt(result -> result.getUpdateCounts() == null ? 0 : Arrays.stream(result.getUpdateCounts()).sum())
                .sum();
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmTargetPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmTargetPO::getId, id)
                .eq(FeCrmTargetPO::getDelFlag, NOT_DELETED)
                .set(FeCrmTargetPO::getDelFlag, DELETED)
                .set(FeCrmTargetPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /** 查询条件拼装：查询条件为 null 时只保留未删除条件 */
    private LambdaQueryWrapper<FeCrmTargetPO> buildWrapper(TargetQuery query) {
        LambdaQueryWrapper<FeCrmTargetPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmTargetPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByDesc(FeCrmTargetPO::getCreateTime).orderByDesc(FeCrmTargetPO::getId);
        }
        wrapper.eq(query.getTargetScope() != null, FeCrmTargetPO::getScope, query.getTargetScope())
                .eq(query.getMetric() != null, FeCrmTargetPO::getMetric, query.getMetric())
                .eq(query.getPeriod() != null, FeCrmTargetPO::getPeriod, query.getPeriod())
                .eq(query.getYear() != null, FeCrmTargetPO::getYear, query.getYear())
                .eq(query.getMonth() != null, FeCrmTargetPO::getMonth, query.getMonth())
                .eq(query.getQuarter() != null, FeCrmTargetPO::getQuarter, query.getQuarter())
                .eq(query.getDeptId() != null, FeCrmTargetPO::getDeptId, query.getDeptId())
                .ge(query.getDateStart() != null, FeCrmTargetPO::getCreateTime,
                        query.getDateStart() == null ? null : query.getDateStart().atStartOfDay())
                .le(query.getDateEnd() != null, FeCrmTargetPO::getCreateTime,
                        query.getDateEnd() == null ? null : LocalDateTime.of(query.getDateEnd(), LocalTime.MAX))
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w.like(FeCrmTargetPO::getTargetNo, query.getKeyword())
                        .or().like(FeCrmTargetPO::getTargetName, query.getKeyword()));
        applyOwnerScope(wrapper, query);
        return wrapper.orderByDesc(FeCrmTargetPO::getCreateTime).orderByDesc(FeCrmTargetPO::getId);
    }

    /**
     * 归属人过滤。
     * 20261026-chenweihua：成员目标按人收敛，但部门/公司目标的归属人存的是该部门或公司的代表 id，
     * 一并按「归属人 = 当前用户」过滤会把所有部门/公司目标对所有人隐藏，
     * 所以带上「或范围为部门/公司」的分支，把这两类目标放出来（契约 §3 的口径）。
     */
    private void applyOwnerScope(LambdaQueryWrapper<FeCrmTargetPO> wrapper, TargetQuery query) {
        if (query.getOwnerId() == null) {
            return;
        }
        if (Boolean.TRUE.equals(query.getIncludeSharedScope())) {
            wrapper.and(w -> w.eq(FeCrmTargetPO::getOwnerId, query.getOwnerId())
                    .or().in(FeCrmTargetPO::getScope,
                            List.of(TargetScopeEnum.DEPT.getCode(), TargetScopeEnum.COMPANY.getCode())));
            return;
        }
        wrapper.eq(FeCrmTargetPO::getOwnerId, query.getOwnerId());
    }
}
