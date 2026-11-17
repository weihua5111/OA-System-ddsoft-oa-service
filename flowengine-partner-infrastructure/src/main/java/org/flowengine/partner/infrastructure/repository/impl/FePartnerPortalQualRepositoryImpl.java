package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalQual;
import org.flowengine.partner.domain.repository.FePartnerPortalQualRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalQualPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPortalQualConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPortalQualMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 门户资质仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：门户身份裁剪——selectPage 按 partnerId 过滤（非空时）；
 * selectByPartner 供同名审核中重复判定。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerPortalQualRepositoryImpl implements FePartnerPortalQualRepository {

    private final FePartnerPortalQualMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerPortalQualPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("submittedAt", FePartnerPortalQualPO::getSubmittedAt),
            Map.entry("validTo", FePartnerPortalQualPO::getValidTo),
            Map.entry("status", FePartnerPortalQualPO::getStatus),
            Map.entry("name", FePartnerPortalQualPO::getName),
            Map.entry("createTime", FePartnerPortalQualPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerPortalQual> selectPage(int pageNum, int pageSize, Long partnerId) {
        LambdaQueryWrapper<FePartnerPortalQualPO> wrapper = new LambdaQueryWrapper<FePartnerPortalQualPO>()
                .eq(FePartnerPortalQualPO::getDelFlag, NOT_DELETED)
                .eq(partnerId != null, FePartnerPortalQualPO::getPartnerId, partnerId);
        PartnerSortSupport.apply(wrapper, null, null, SORT_WHITELIST,
                FePartnerPortalQualPO::getId, FePartnerPortalQualPO::getCreateTime);
        Page<FePartnerPortalQualPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerPortalQualConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerPortalQual selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPortalQualPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPortalQualPO::getId, id)
                .eq(FePartnerPortalQualPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPortalQualConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerPortalQual> selectByPartner(Long partnerId) {
        LambdaQueryWrapper<FePartnerPortalQualPO> wrapper = new LambdaQueryWrapper<FePartnerPortalQualPO>()
                .eq(FePartnerPortalQualPO::getDelFlag, NOT_DELETED)
                .eq(FePartnerPortalQualPO::getPartnerId, partnerId)
                .orderByAsc(FePartnerPortalQualPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerPortalQualConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerPortalQual entity) {
        FePartnerPortalQualPO po = FePartnerPortalQualConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerPortalQual entity) {
        return mapper.updateById(FePartnerPortalQualConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerPortalQualPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerPortalQualPO::getId, ids)
                .eq(FePartnerPortalQualPO::getDelFlag, NOT_DELETED)
                .set(FePartnerPortalQualPO::getDelFlag, DELETED)
                .set(FePartnerPortalQualPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}