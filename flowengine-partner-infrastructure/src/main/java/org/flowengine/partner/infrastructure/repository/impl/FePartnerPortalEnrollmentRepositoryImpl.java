package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalEnrollment;
import org.flowengine.partner.domain.repository.FePartnerPortalEnrollmentRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalEnrollmentPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPortalEnrollmentConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPortalEnrollmentMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 课程报名仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：门户身份裁剪——selectPage 按 partnerId 过滤（非空时）；
 * selectAliveByPartner 供培训闸门有效结业统计。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerPortalEnrollmentRepositoryImpl implements FePartnerPortalEnrollmentRepository {

    private final FePartnerPortalEnrollmentMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerPortalEnrollmentPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("enrolledAt", FePartnerPortalEnrollmentPO::getEnrolledAt),
            Map.entry("status", FePartnerPortalEnrollmentPO::getStatus),
            Map.entry("progress", FePartnerPortalEnrollmentPO::getProgress),
            Map.entry("createTime", FePartnerPortalEnrollmentPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerPortalEnrollment> selectPage(int pageNum, int pageSize, Long partnerId) {
        LambdaQueryWrapper<FePartnerPortalEnrollmentPO> wrapper = new LambdaQueryWrapper<FePartnerPortalEnrollmentPO>()
                .eq(FePartnerPortalEnrollmentPO::getDelFlag, NOT_DELETED)
                .eq(partnerId != null, FePartnerPortalEnrollmentPO::getPartnerId, partnerId);
        PartnerSortSupport.apply(wrapper, null, null, SORT_WHITELIST,
                FePartnerPortalEnrollmentPO::getId, FePartnerPortalEnrollmentPO::getCreateTime);
        Page<FePartnerPortalEnrollmentPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerPortalEnrollmentConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerPortalEnrollment selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPortalEnrollmentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPortalEnrollmentPO::getId, id)
                .eq(FePartnerPortalEnrollmentPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPortalEnrollmentConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerPortalEnrollment> selectByPartnerAndCourse(Long partnerId, Long courseId) {
        LambdaQueryWrapper<FePartnerPortalEnrollmentPO> wrapper = new LambdaQueryWrapper<FePartnerPortalEnrollmentPO>()
                .eq(FePartnerPortalEnrollmentPO::getDelFlag, NOT_DELETED)
                .eq(FePartnerPortalEnrollmentPO::getPartnerId, partnerId)
                .eq(FePartnerPortalEnrollmentPO::getCourseId, courseId);
        return mapper.selectList(wrapper).stream().map(FePartnerPortalEnrollmentConverter::toDomain).toList();
    }

    @Override
    public List<FePartnerPortalEnrollment> selectAliveByPartner(Long partnerId) {
        LambdaQueryWrapper<FePartnerPortalEnrollmentPO> wrapper = new LambdaQueryWrapper<FePartnerPortalEnrollmentPO>()
                .eq(FePartnerPortalEnrollmentPO::getDelFlag, NOT_DELETED)
                .eq(FePartnerPortalEnrollmentPO::getPartnerId, partnerId)
                .orderByAsc(FePartnerPortalEnrollmentPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerPortalEnrollmentConverter::toDomain).toList();
    }

    @Override
    public List<FePartnerPortalEnrollment> selectAlive() {
        LambdaQueryWrapper<FePartnerPortalEnrollmentPO> wrapper = new LambdaQueryWrapper<FePartnerPortalEnrollmentPO>()
                .eq(FePartnerPortalEnrollmentPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerPortalEnrollmentPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerPortalEnrollmentConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerPortalEnrollment entity) {
        FePartnerPortalEnrollmentPO po = FePartnerPortalEnrollmentConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerPortalEnrollment entity) {
        return mapper.updateById(FePartnerPortalEnrollmentConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerPortalEnrollmentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerPortalEnrollmentPO::getId, ids)
                .eq(FePartnerPortalEnrollmentPO::getDelFlag, NOT_DELETED)
                .set(FePartnerPortalEnrollmentPO::getDelFlag, DELETED)
                .set(FePartnerPortalEnrollmentPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
