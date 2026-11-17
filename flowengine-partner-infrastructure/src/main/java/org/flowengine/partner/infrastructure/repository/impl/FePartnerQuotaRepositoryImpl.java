package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerQuota;
import org.flowengine.partner.domain.query.FePartnerQuotaQuery;
import org.flowengine.partner.domain.repository.FePartnerQuotaRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerQuotaPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerQuotaConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerQuotaMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 提货配额仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：company 档；查重计数与部分唯一索引同口径（只数未删除行）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerQuotaRepositoryImpl implements FePartnerQuotaRepository {

    private final FePartnerQuotaMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerQuotaPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("quotaNo", FePartnerQuotaPO::getQuotaNo),
            Map.entry("partnerId", FePartnerQuotaPO::getPartnerId),
            Map.entry("region", FePartnerQuotaPO::getRegion),
            Map.entry("line", FePartnerQuotaPO::getLine),
            Map.entry("period", FePartnerQuotaPO::getPeriod),
            Map.entry("limitAmount", FePartnerQuotaPO::getLimitAmount),
            Map.entry("usedAmount", FePartnerQuotaPO::getUsedAmount),
            Map.entry("status", FePartnerQuotaPO::getStatus),
            Map.entry("createTime", FePartnerQuotaPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerQuota> selectPage(int pageNum, int pageSize, FePartnerQuotaQuery query) {
        LambdaQueryWrapper<FePartnerQuotaPO> wrapper = new LambdaQueryWrapper<FePartnerQuotaPO>()
                .eq(FePartnerQuotaPO::getDelFlag, NOT_DELETED)
                .like(StringUtils.isNotBlank(query.getKeyword()), FePartnerQuotaPO::getQuotaNo, query.getKeyword())
                .eq(query.getPartnerId() != null, FePartnerQuotaPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getRegion()), FePartnerQuotaPO::getRegion, query.getRegion())
                .eq(StringUtils.isNotBlank(query.getLine()), FePartnerQuotaPO::getLine, query.getLine())
                .eq(StringUtils.isNotBlank(query.getPeriod()), FePartnerQuotaPO::getPeriod, query.getPeriod())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerQuotaPO::getStatus, query.getStatus());
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerQuotaPO::getId, FePartnerQuotaPO::getCreateTime);
        Page<FePartnerQuotaPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerQuotaConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerQuota selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerQuotaPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerQuotaPO::getId, id)
                .eq(FePartnerQuotaPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerQuotaConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerQuota> selectAll() {
        LambdaQueryWrapper<FePartnerQuotaPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerQuotaPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerQuotaPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerQuotaConverter::toDomain).toList();
    }

    @Override
    public List<FePartnerQuota> selectByPartnerId(Long partnerId) {
        LambdaQueryWrapper<FePartnerQuotaPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerQuotaPO::getDelFlag, NOT_DELETED)
                .eq(FePartnerQuotaPO::getPartnerId, partnerId)
                .orderByAsc(FePartnerQuotaPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerQuotaConverter::toDomain).toList();
    }

    @Override
    public long countAll() {
        LambdaQueryWrapper<FePartnerQuotaPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerQuotaPO::getDelFlag, NOT_DELETED);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    @Override
    public long countByQuotaNo(String quotaNo) {
        LambdaQueryWrapper<FePartnerQuotaPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerQuotaPO::getDelFlag, NOT_DELETED)
                .eq(FePartnerQuotaPO::getQuotaNo, quotaNo);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    @Override
    public long countByDim(Long partnerId, String region, String line, String period) {
        LambdaQueryWrapper<FePartnerQuotaPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerQuotaPO::getDelFlag, NOT_DELETED)
                .eq(FePartnerQuotaPO::getPartnerId, partnerId)
                .eq(FePartnerQuotaPO::getRegion, region)
                .eq(FePartnerQuotaPO::getLine, line)
                .eq(FePartnerQuotaPO::getPeriod, period);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    @Override
    public Long insert(FePartnerQuota entity) {
        FePartnerQuotaPO po = FePartnerQuotaConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerQuota entity) {
        return mapper.updateById(FePartnerQuotaConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerQuotaPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerQuotaPO::getId, ids)
                .eq(FePartnerQuotaPO::getDelFlag, NOT_DELETED)
                .set(FePartnerQuotaPO::getDelFlag, DELETED)
                .set(FePartnerQuotaPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
