package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvRecurringTemplate;
import org.flowengine.reservation.domain.repository.FeRsvRecurringTemplateRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvRecurringTemplateMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.FeRsvRecurringTemplatePO;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvRecurringTemplateConverter;

/**
 * 周期性预约模板仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同维保计划仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvRecurringTemplateRepositoryImpl implements FeRsvRecurringTemplateRepository {

    private final FeRsvRecurringTemplateMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    /** 启用 */
    private static final String STATUS_ENABLED = "0";

    @Override
    public FeRsvRecurringTemplate selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvRecurringTemplatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvRecurringTemplatePO::getId, id)
                .eq(FeRsvRecurringTemplatePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvRecurringTemplateConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeRsvRecurringTemplate> listForDailyFill(LocalDate today, int limit) {
        if (today == null) {
            return List.of();
        }
        // 生效区间在SQL 里收敛而不是查出来再判：模板表会有历史沉淀，
        // 大量已过期模板全捞出来再逐个过滤，白白把IO 拉高一个量级
        LambdaQueryWrapper<FeRsvRecurringTemplatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvRecurringTemplatePO::getDelFlag, NOT_DELETED)
                .eq(FeRsvRecurringTemplatePO::getStatus, STATUS_ENABLED)
                .le(FeRsvRecurringTemplatePO::getStartDate, today.atStartOfDay())
                .and(w -> w.isNull(FeRsvRecurringTemplatePO::getEndDate)
                        .or().ge(FeRsvRecurringTemplatePO::getEndDate, today.atStartOfDay()))
                .orderByAsc(FeRsvRecurringTemplatePO::getCreateTime)
                .last("LIMIT " + normalizeLimit(limit));
        return mapper.selectList(wrapper).stream().map(FeRsvRecurringTemplateConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvRecurringTemplate> listByServiceId(Long serviceId) {
        LambdaQueryWrapper<FeRsvRecurringTemplatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvRecurringTemplatePO::getDelFlag, NOT_DELETED)
                .eq(serviceId != null, FeRsvRecurringTemplatePO::getServiceId, serviceId)
                .orderByDesc(FeRsvRecurringTemplatePO::getCreateTime);
        return mapper.selectList(wrapper).stream().map(FeRsvRecurringTemplateConverter::toDomain).toList();
    }

    @Override
    public Long insert(FeRsvRecurringTemplate template) {
        FeRsvRecurringTemplatePO _po = FeRsvRecurringTemplateConverter.toPO(template);
        mapper.insert(_po);
        template.setId(_po.getId());
        return template.getId();
    }

    @Override
    public int update(FeRsvRecurringTemplate template) {
        return mapper.updateById(FeRsvRecurringTemplateConverter.toPO(template));
    }

    @Override
    public int advanceLastGenerateDate(Long id, LocalDate today) {
        if (id == null || today == null) {
            return 0;
        }
        return mapper.advanceLastGenerateDate(id, today);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvRecurringTemplatePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvRecurringTemplatePO::getId, id)
                .eq(FeRsvRecurringTemplatePO::getDelFlag, NOT_DELETED)
                .set(FeRsvRecurringTemplatePO::getDelFlag, DELETED)
                .set(FeRsvRecurringTemplatePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvRecurringTemplateConverter.toPO(null), wrapper);
    }

    private static int normalizeLimit(int limit) {
        if (limit <= 0) {
            return 100;
        }
        // 上限 1000：定时任务每轮只处理一批，一次补齐上万条会把库和下游时段库存一起压垮
        return Math.min(limit, 1000);
    }
}
