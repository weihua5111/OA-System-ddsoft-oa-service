package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMonitorAlert;
import org.flowengine.partner.domain.query.FePartnerMonitorAlertQuery;
import org.flowengine.partner.domain.repository.FePartnerMonitorAlertRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerMonitorAlertPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerMonitorAlertConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerMonitorAlertMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 持续监控告警仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：告警系统/KYB 派生，无 insert；读面补充按 partnerId/status/level/source 过滤。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerMonitorAlertRepositoryImpl implements FePartnerMonitorAlertRepository {

    private final FePartnerMonitorAlertMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerMonitorAlertPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("triggeredAt", FePartnerMonitorAlertPO::getTriggeredAt),
            Map.entry("status", FePartnerMonitorAlertPO::getStatus),
            Map.entry("level", FePartnerMonitorAlertPO::getLevel),
            Map.entry("source", FePartnerMonitorAlertPO::getSource),
            Map.entry("createTime", FePartnerMonitorAlertPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerMonitorAlert> selectPage(int pageNum, int pageSize, FePartnerMonitorAlertQuery query) {
        LambdaQueryWrapper<FePartnerMonitorAlertPO> wrapper = new LambdaQueryWrapper<FePartnerMonitorAlertPO>()
                .eq(FePartnerMonitorAlertPO::getDelFlag, NOT_DELETED)
                .eq(query.getPartnerId() != null, FePartnerMonitorAlertPO::getPartnerId, query.getPartnerId())
                .eq(query.getStatus() != null && !query.getStatus().isBlank(), FePartnerMonitorAlertPO::getStatus, query.getStatus())
                .eq(query.getLevel() != null && !query.getLevel().isBlank(), FePartnerMonitorAlertPO::getLevel, query.getLevel())
                .eq(query.getSource() != null && !query.getSource().isBlank(), FePartnerMonitorAlertPO::getSource, query.getSource());
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerMonitorAlertPO::getId, FePartnerMonitorAlertPO::getCreateTime);
        Page<FePartnerMonitorAlertPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerMonitorAlertConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerMonitorAlert selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerMonitorAlertPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerMonitorAlertPO::getId, id)
                .eq(FePartnerMonitorAlertPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerMonitorAlertConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public int update(FePartnerMonitorAlert entity) {
        return mapper.updateById(FePartnerMonitorAlertConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerMonitorAlertPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerMonitorAlertPO::getId, ids)
                .eq(FePartnerMonitorAlertPO::getDelFlag, NOT_DELETED)
                .set(FePartnerMonitorAlertPO::getDelFlag, DELETED)
                .set(FePartnerMonitorAlertPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}