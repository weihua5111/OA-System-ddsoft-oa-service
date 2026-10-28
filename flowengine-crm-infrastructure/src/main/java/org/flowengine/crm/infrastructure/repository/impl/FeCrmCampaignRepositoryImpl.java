package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCampaign;
import org.flowengine.crm.domain.query.CampaignQuery;
import org.flowengine.crm.domain.repository.FeCrmCampaignRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmCampaignMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmCampaignPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmCampaignConverter;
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
 * 营销活动仓储实现。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 *
 * <p><b>显式 del_flag 条件 + 显式逻辑删除</b>：不加 @TableLogic，
 * 逻辑删除走一条带条件的 UPDATE，删错了还能按 del_flag 捞回来排查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmCampaignRepositoryImpl implements FeCrmCampaignRepository {

    private final FeCrmCampaignMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：/list 是给下拉框用的，不加上限会把整表拉进内存 */
    private static final int LIST_LIMIT = 1000;

    @Override
    public FeCrmCampaign selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmCampaignPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmCampaignPO::getId, id)
                .eq(FeCrmCampaignPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmCampaignConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmCampaign> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmCampaignPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmCampaignPO::getId, ids)
                .eq(FeCrmCampaignPO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmCampaign> byId = new LinkedHashMap<>();
        for (FeCrmCampaignPO po : mapper.selectList(wrapper)) {
            byId.put(po.getId(), FeCrmCampaignConverter.toDomain(po));
        }
        List<FeCrmCampaign> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmCampaign entity = byId.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmCampaign> selectPage(int pageNum, int pageSize, CampaignQuery query) {
        LambdaQueryWrapper<FeCrmCampaignPO> wrapper = buildWrapper(query);
        Page<FeCrmCampaignPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmCampaignConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmCampaign> selectList(CampaignQuery query) {
        LambdaQueryWrapper<FeCrmCampaignPO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmCampaignConverter::toDomain)
                .toList();
    }

    @Override
    public Long insert(FeCrmCampaign entity) {
        FeCrmCampaignPO po = FeCrmCampaignConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmCampaign entity) {
        return mapper.updateById(FeCrmCampaignConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmCampaign> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmCampaignPO> poList = entities.stream()
                .map(FeCrmCampaignConverter::toPO)
                .toList();
        return mapper.updateById(poList).stream()
                .mapToInt(result -> result.getUpdateCounts() == null ? 0 : Arrays.stream(result.getUpdateCounts()).sum())
                .sum();
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmCampaignPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmCampaignPO::getId, id)
                .eq(FeCrmCampaignPO::getDelFlag, NOT_DELETED)
                .set(FeCrmCampaignPO::getDelFlag, DELETED)
                .set(FeCrmCampaignPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /** 查询条件拼装：日期区间落在活动开始时间上 */
    private LambdaQueryWrapper<FeCrmCampaignPO> buildWrapper(CampaignQuery query) {
        LambdaQueryWrapper<FeCrmCampaignPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmCampaignPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByDesc(FeCrmCampaignPO::getStartTime).orderByDesc(FeCrmCampaignPO::getId);
        }
        wrapper.eq(query.getOwnerId() != null, FeCrmCampaignPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FeCrmCampaignPO::getDeptId, query.getDeptId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeCrmCampaignPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getCampaignType()),
                        FeCrmCampaignPO::getCampaignType, query.getCampaignType())
                .ge(query.getDateStart() != null, FeCrmCampaignPO::getStartTime,
                        query.getDateStart() == null ? null : query.getDateStart().atStartOfDay())
                .le(query.getDateEnd() != null, FeCrmCampaignPO::getStartTime,
                        query.getDateEnd() == null ? null : LocalDateTime.of(query.getDateEnd(), LocalTime.MAX))
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w.like(FeCrmCampaignPO::getCampaignNo, query.getKeyword())
                        .or().like(FeCrmCampaignPO::getCampaignName, query.getKeyword()));
        return wrapper.orderByDesc(FeCrmCampaignPO::getStartTime).orderByDesc(FeCrmCampaignPO::getId);
    }
}
