package org.flowengine.partner.procurement.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderNotice;
import org.flowengine.partner.procurement.domain.query.FeTenderNoticeQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderNoticeRepository;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderNoticePO;
import org.flowengine.partner.procurement.infrastructure.persistence.converter.FeTenderNoticeConverter;
import org.flowengine.partner.procurement.infrastructure.persistence.mapper.FeTenderNoticeMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 招标公告仓储实现（06 卷）。20261117-chenweihua：公开公告经 query(status=published,scope=public) 裁剪；默认 publishAt 倒序。
 */
@RequiredArgsConstructor
@Repository
public class FeTenderNoticeRepositoryImpl implements FeTenderNoticeRepository {

    private final FeTenderNoticeMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FeTenderNoticePO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("title", FeTenderNoticePO::getTitle),
            Map.entry("type", FeTenderNoticePO::getType),
            Map.entry("publishAt", FeTenderNoticePO::getPublishAt),
            Map.entry("status", FeTenderNoticePO::getStatus),
            Map.entry("createTime", FeTenderNoticePO::getCreateTime)
    );

    @Override
    public FeTenderNotice selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderNoticePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderNoticePO::getId, id).eq(FeTenderNoticePO::getDelFlag, NOT_DELETED);
        return FeTenderNoticeConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeTenderNotice> selectPage(int pageNum, int pageSize, FeTenderNoticeQuery query) {
        LambdaQueryWrapper<FeTenderNoticePO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeTenderNoticePO::getId, FeTenderNoticePO::getPublishAt);
        Page<FeTenderNoticePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeTenderNoticeConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeTenderNotice> selectAll() {
        LambdaQueryWrapper<FeTenderNoticePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderNoticePO::getDelFlag, NOT_DELETED).orderByAsc(FeTenderNoticePO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderNoticeConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderNotice> selectByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderNoticePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderNoticePO::getDelFlag, NOT_DELETED).in(FeTenderNoticePO::getId, ids)
                .orderByAsc(FeTenderNoticePO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderNoticeConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderNotice> selectByLotId(Long lotId) {
        if (lotId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderNoticePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderNoticePO::getDelFlag, NOT_DELETED).eq(FeTenderNoticePO::getLotId, lotId)
                .orderByAsc(FeTenderNoticePO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderNoticeConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderNotice> selectByProjectId(Long projectId) {
        if (projectId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderNoticePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderNoticePO::getDelFlag, NOT_DELETED).eq(FeTenderNoticePO::getProjectId, projectId)
                .orderByAsc(FeTenderNoticePO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderNoticeConverter::toDomain).toList();
    }

    @Override
    public int insert(FeTenderNotice entity) {
        FeTenderNoticePO po = FeTenderNoticeConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int update(FeTenderNotice entity) {
        return mapper.updateById(FeTenderNoticeConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FeTenderNoticePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FeTenderNoticePO::getId, ids).eq(FeTenderNoticePO::getDelFlag, NOT_DELETED)
                .set(FeTenderNoticePO::getDelFlag, DELETED)
                .set(FeTenderNoticePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FeTenderNoticePO> buildWrapper(FeTenderNoticeQuery query) {
        LambdaQueryWrapper<FeTenderNoticePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderNoticePO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getProjectId() != null, FeTenderNoticePO::getProjectId, query.getProjectId())
                .eq(query.getLotId() != null, FeTenderNoticePO::getLotId, query.getLotId())
                .eq(StringUtils.isNotBlank(query.getType()), FeTenderNoticePO::getType, query.getType())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeTenderNoticePO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getScope()), FeTenderNoticePO::getScope, query.getScope())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FeTenderNoticePO::getTitle, query.getKeyword()));
        return wrapper;
    }
}