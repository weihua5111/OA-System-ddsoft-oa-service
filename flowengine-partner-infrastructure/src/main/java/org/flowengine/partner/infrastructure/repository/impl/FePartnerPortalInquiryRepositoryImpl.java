package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalInquiry;
import org.flowengine.partner.domain.repository.FePartnerPortalInquiryRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalInquiryPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPortalInquiryConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPortalInquiryMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 门户询价仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：门户身份裁剪——selectPage 按 partnerId 过滤（非空时）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerPortalInquiryRepositoryImpl implements FePartnerPortalInquiryRepository {

    private final FePartnerPortalInquiryMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerPortalInquiryPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("createdAt", FePartnerPortalInquiryPO::getCreatedAt),
            Map.entry("status", FePartnerPortalInquiryPO::getStatus),
            Map.entry("qty", FePartnerPortalInquiryPO::getQty),
            Map.entry("createTime", FePartnerPortalInquiryPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerPortalInquiry> selectPage(int pageNum, int pageSize, Long partnerId) {
        LambdaQueryWrapper<FePartnerPortalInquiryPO> wrapper = new LambdaQueryWrapper<FePartnerPortalInquiryPO>()
                .eq(FePartnerPortalInquiryPO::getDelFlag, NOT_DELETED)
                .eq(partnerId != null, FePartnerPortalInquiryPO::getPartnerId, partnerId);
        PartnerSortSupport.apply(wrapper, null, null, SORT_WHITELIST,
                FePartnerPortalInquiryPO::getId, FePartnerPortalInquiryPO::getCreateTime);
        Page<FePartnerPortalInquiryPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerPortalInquiryConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerPortalInquiry selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPortalInquiryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPortalInquiryPO::getId, id)
                .eq(FePartnerPortalInquiryPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPortalInquiryConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerPortalInquiry entity) {
        FePartnerPortalInquiryPO po = FePartnerPortalInquiryConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerPortalInquiry entity) {
        return mapper.updateById(FePartnerPortalInquiryConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerPortalInquiryPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerPortalInquiryPO::getId, ids)
                .eq(FePartnerPortalInquiryPO::getDelFlag, NOT_DELETED)
                .set(FePartnerPortalInquiryPO::getDelFlag, DELETED)
                .set(FePartnerPortalInquiryPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}