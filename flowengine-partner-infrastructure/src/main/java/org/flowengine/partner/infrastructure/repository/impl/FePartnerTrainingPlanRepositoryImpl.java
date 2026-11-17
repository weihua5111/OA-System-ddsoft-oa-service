package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTrainingPlan;
import org.flowengine.partner.domain.enums.PartnerTrainingPlanStatusEnum;
import org.flowengine.partner.domain.query.FePartnerTrainingPlanQuery;
import org.flowengine.partner.domain.repository.FePartnerTrainingPlanRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerTrainingPlanPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerTrainingPlanConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerTrainingPlanMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 培训计划仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：治理视图跨伙伴（无归属列）；overdue=true 收敛「未完成未取消且目标日期已过」；
 * selectByPartnerAndCourse 供活跃计划重复校验；selectAlive 供指标统计。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerTrainingPlanRepositoryImpl implements FePartnerTrainingPlanRepository {

    private final FePartnerTrainingPlanMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerTrainingPlanPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("targetDate", FePartnerTrainingPlanPO::getTargetDate),
            Map.entry("status", FePartnerTrainingPlanPO::getStatus),
            Map.entry("createdAt", FePartnerTrainingPlanPO::getCreatedAt),
            Map.entry("createTime", FePartnerTrainingPlanPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerTrainingPlan> selectPage(int pageNum, int pageSize, FePartnerTrainingPlanQuery query) {
        LambdaQueryWrapper<FePartnerTrainingPlanPO> wrapper = new LambdaQueryWrapper<FePartnerTrainingPlanPO>()
                .eq(FePartnerTrainingPlanPO::getDelFlag, NOT_DELETED);
        if (query != null) {
            wrapper.eq(query.getPartnerId() != null, FePartnerTrainingPlanPO::getPartnerId, query.getPartnerId())
                    .eq(query.getCourseId() != null, FePartnerTrainingPlanPO::getCourseId, query.getCourseId());
            if (Boolean.TRUE.equals(query.getOverdue())) {
                wrapper.in(FePartnerTrainingPlanPO::getStatus,
                                PartnerTrainingPlanStatusEnum.PLANNED.getCode(),
                                PartnerTrainingPlanStatusEnum.IN_PROGRESS.getCode())
                        .lt(FePartnerTrainingPlanPO::getTargetDate, LocalDate.now());
            } else if (query.getStatus() != null && !query.getStatus().isBlank()) {
                wrapper.eq(FePartnerTrainingPlanPO::getStatus, query.getStatus());
            }
        }
        PartnerSortSupport.apply(wrapper, null, null, SORT_WHITELIST,
                FePartnerTrainingPlanPO::getId, FePartnerTrainingPlanPO::getCreateTime);
        Page<FePartnerTrainingPlanPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerTrainingPlanConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerTrainingPlan selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerTrainingPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerTrainingPlanPO::getId, id)
                .eq(FePartnerTrainingPlanPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerTrainingPlanConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerTrainingPlan> selectByPartnerAndCourse(Long partnerId, Long courseId) {
        LambdaQueryWrapper<FePartnerTrainingPlanPO> wrapper = new LambdaQueryWrapper<FePartnerTrainingPlanPO>()
                .eq(FePartnerTrainingPlanPO::getDelFlag, NOT_DELETED)
                .eq(FePartnerTrainingPlanPO::getPartnerId, partnerId)
                .eq(FePartnerTrainingPlanPO::getCourseId, courseId);
        return mapper.selectList(wrapper).stream().map(FePartnerTrainingPlanConverter::toDomain).toList();
    }

    @Override
    public List<FePartnerTrainingPlan> selectAlive() {
        LambdaQueryWrapper<FePartnerTrainingPlanPO> wrapper = new LambdaQueryWrapper<FePartnerTrainingPlanPO>()
                .eq(FePartnerTrainingPlanPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerTrainingPlanPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerTrainingPlanConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerTrainingPlan entity) {
        FePartnerTrainingPlanPO po = FePartnerTrainingPlanConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerTrainingPlan entity) {
        return mapper.updateById(FePartnerTrainingPlanConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerTrainingPlanPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerTrainingPlanPO::getId, ids)
                .eq(FePartnerTrainingPlanPO::getDelFlag, NOT_DELETED)
                .set(FePartnerTrainingPlanPO::getDelFlag, DELETED)
                .set(FePartnerTrainingPlanPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}