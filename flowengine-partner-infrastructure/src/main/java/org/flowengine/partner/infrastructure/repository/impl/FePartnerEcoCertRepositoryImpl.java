package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerEcoCert;
import org.flowengine.partner.domain.repository.FePartnerEcoCertRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerEcoCertPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerEcoCertConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerEcoCertMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 生态认证仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：子资源无归属列，归属借父伙伴主档在应用层守卫；契约未定义 list 端点。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerEcoCertRepositoryImpl implements FePartnerEcoCertRepository {

    private final FePartnerEcoCertMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerEcoCertPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("level", FePartnerEcoCertPO::getLevel),
            Map.entry("status", FePartnerEcoCertPO::getStatus),
            Map.entry("validFrom", FePartnerEcoCertPO::getValidFrom),
            Map.entry("validTo", FePartnerEcoCertPO::getValidTo),
            Map.entry("createTime", FePartnerEcoCertPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerEcoCert> selectPage(int pageNum, int pageSize) {
        LambdaQueryWrapper<FePartnerEcoCertPO> wrapper = new LambdaQueryWrapper<FePartnerEcoCertPO>()
                .eq(FePartnerEcoCertPO::getDelFlag, NOT_DELETED);
        PartnerSortSupport.apply(wrapper, null, null, SORT_WHITELIST,
                FePartnerEcoCertPO::getId, FePartnerEcoCertPO::getCreateTime);
        Page<FePartnerEcoCertPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerEcoCertConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerEcoCert selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerEcoCertPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerEcoCertPO::getId, id)
                .eq(FePartnerEcoCertPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerEcoCertConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerEcoCert> selectAlive() {
        LambdaQueryWrapper<FePartnerEcoCertPO> wrapper = new LambdaQueryWrapper<FePartnerEcoCertPO>()
                .eq(FePartnerEcoCertPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerEcoCertPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerEcoCertConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerEcoCert entity) {
        FePartnerEcoCertPO po = FePartnerEcoCertConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerEcoCert entity) {
        return mapper.updateById(FePartnerEcoCertConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerEcoCertPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerEcoCertPO::getId, ids)
                .eq(FePartnerEcoCertPO::getDelFlag, NOT_DELETED)
                .set(FePartnerEcoCertPO::getDelFlag, DELETED)
                .set(FePartnerEcoCertPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}