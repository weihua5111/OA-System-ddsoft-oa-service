package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerCertification;
import org.flowengine.partner.domain.query.FePartnerCertificationQuery;
import org.flowengine.partner.domain.repository.FePartnerCertificationRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerCertificationPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerCertificationConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerCertificationMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 认证快照仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerCertificationRepositoryImpl implements FePartnerCertificationRepository {

    private final FePartnerCertificationMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerCertificationPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("partner", FePartnerCertificationPO::getPartner),
            Map.entry("level", FePartnerCertificationPO::getLevel),
            Map.entry("validTo", FePartnerCertificationPO::getValidTo),
            Map.entry("status", FePartnerCertificationPO::getStatus),
            Map.entry("createTime", FePartnerCertificationPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerCertification> selectPage(int pageNum, int pageSize, FePartnerCertificationQuery query) {
        LambdaQueryWrapper<FePartnerCertificationPO> wrapper = new LambdaQueryWrapper<FePartnerCertificationPO>()
                .eq(FePartnerCertificationPO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerCertificationPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerCertificationPO::getDeptId, query.getDeptId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerCertificationPO::getStatus, query.getStatus())
                .like(StringUtils.isNotBlank(query.getKeyword()), FePartnerCertificationPO::getPartner, query.getKeyword());
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerCertificationPO::getId, FePartnerCertificationPO::getCreateTime);
        Page<FePartnerCertificationPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerCertificationConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerCertification selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerCertificationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerCertificationPO::getId, id)
                .eq(FePartnerCertificationPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerCertificationConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerCertification entity) {
        FePartnerCertificationPO po = FePartnerCertificationConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerCertification entity) {
        return mapper.updateById(FePartnerCertificationConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerCertificationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerCertificationPO::getId, ids)
                .eq(FePartnerCertificationPO::getDelFlag, NOT_DELETED)
                .set(FePartnerCertificationPO::getDelFlag, DELETED)
                .set(FePartnerCertificationPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}