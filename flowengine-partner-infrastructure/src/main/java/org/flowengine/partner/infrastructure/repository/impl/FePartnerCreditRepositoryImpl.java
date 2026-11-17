package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerCredit;
import org.flowengine.partner.domain.repository.FePartnerCreditRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerCreditPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerCreditConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerCreditMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 授信台账仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入；
 * selectByPartnerId 供授权新建副作用 upsert。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerCreditRepositoryImpl implements FePartnerCreditRepository {

    private final FePartnerCreditMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerCreditPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("dealer", FePartnerCreditPO::getDealer),
            Map.entry("creditLimit", FePartnerCreditPO::getCreditLimit),
            Map.entry("used", FePartnerCreditPO::getUsed),
            Map.entry("createTime", FePartnerCreditPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerCredit> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                            String keyword, String status, Long partnerId,
                                            String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerCreditPO> wrapper = new LambdaQueryWrapper<FePartnerCreditPO>()
                .eq(FePartnerCreditPO::getDelFlag, NOT_DELETED)
                .eq(ownerId != null, FePartnerCreditPO::getOwnerId, ownerId)
                .eq(deptId != null, FePartnerCreditPO::getDeptId, deptId)
                .like(StringUtils.isNotBlank(keyword), FePartnerCreditPO::getDealer, keyword)
                .eq(StringUtils.isNotBlank(status), FePartnerCreditPO::getStatus, status)
                .eq(partnerId != null, FePartnerCreditPO::getPartnerId, partnerId);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
                FePartnerCreditPO::getId, FePartnerCreditPO::getCreateTime);
        Page<FePartnerCreditPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerCreditConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerCredit selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerCreditPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerCreditPO::getId, id)
                .eq(FePartnerCreditPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerCreditConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FePartnerCredit selectByPartnerId(Long partnerId) {
        if (partnerId == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerCreditPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerCreditPO::getPartnerId, partnerId)
                .eq(FePartnerCreditPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerCreditConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerCredit entity) {
        FePartnerCreditPO po = FePartnerCreditConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerCredit entity) {
        return mapper.updateById(FePartnerCreditConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerCreditPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerCreditPO::getId, ids)
                .eq(FePartnerCreditPO::getDelFlag, NOT_DELETED)
                .set(FePartnerCreditPO::getDelFlag, DELETED)
                .set(FePartnerCreditPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}