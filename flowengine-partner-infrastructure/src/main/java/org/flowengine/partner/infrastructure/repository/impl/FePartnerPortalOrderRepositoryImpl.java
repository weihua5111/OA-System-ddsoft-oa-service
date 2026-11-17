package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalOrder;
import org.flowengine.partner.domain.repository.FePartnerPortalOrderRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalOrderPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPortalOrderConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPortalOrderMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 伙伴订单仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：门户身份裁剪——selectPage 按 partnerId 过滤（非空时）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerPortalOrderRepositoryImpl implements FePartnerPortalOrderRepository {

    private final FePartnerPortalOrderMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerPortalOrderPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("createdAt", FePartnerPortalOrderPO::getCreatedAt),
            Map.entry("submittedAt", FePartnerPortalOrderPO::getSubmittedAt),
            Map.entry("status", FePartnerPortalOrderPO::getStatus),
            Map.entry("createTime", FePartnerPortalOrderPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerPortalOrder> selectPage(int pageNum, int pageSize, Long partnerId) {
        LambdaQueryWrapper<FePartnerPortalOrderPO> wrapper = new LambdaQueryWrapper<FePartnerPortalOrderPO>()
                .eq(FePartnerPortalOrderPO::getDelFlag, NOT_DELETED)
                .eq(partnerId != null, FePartnerPortalOrderPO::getPartnerId, partnerId);
        PartnerSortSupport.apply(wrapper, null, null, SORT_WHITELIST,
                FePartnerPortalOrderPO::getId, FePartnerPortalOrderPO::getCreateTime);
        Page<FePartnerPortalOrderPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerPortalOrderConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerPortalOrder selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPortalOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPortalOrderPO::getId, id)
                .eq(FePartnerPortalOrderPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPortalOrderConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerPortalOrder entity) {
        FePartnerPortalOrderPO po = FePartnerPortalOrderConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerPortalOrder entity) {
        return mapper.updateById(FePartnerPortalOrderConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerPortalOrderPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerPortalOrderPO::getId, ids)
                .eq(FePartnerPortalOrderPO::getDelFlag, NOT_DELETED)
                .set(FePartnerPortalOrderPO::getDelFlag, DELETED)
                .set(FePartnerPortalOrderPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}