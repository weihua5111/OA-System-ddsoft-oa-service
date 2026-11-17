package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.entity.FePartnerAuthRenewal;
import org.flowengine.partner.domain.repository.FePartnerAuthRenewalRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerAuthRenewalPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerAuthRenewalConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerAuthRenewalMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 授权续期申请仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：续期单只经动作产生与流转，无通用 CRUD、无逻辑删入口。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerAuthRenewalRepositoryImpl implements FePartnerAuthRenewalRepository {

    private final FePartnerAuthRenewalMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String PENDING = "pending";

    @Override
    public FePartnerAuthRenewal selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerAuthRenewalPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerAuthRenewalPO::getId, id)
                .eq(FePartnerAuthRenewalPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerAuthRenewalConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerAuthRenewal> selectByAuthId(Long authId) {
        if (authId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerAuthRenewalPO> wrapper = new LambdaQueryWrapper<FePartnerAuthRenewalPO>()
                .eq(FePartnerAuthRenewalPO::getAuthId, authId)
                .eq(FePartnerAuthRenewalPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FePartnerAuthRenewalPO::getAppliedAt)
                .orderByDesc(FePartnerAuthRenewalPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerAuthRenewalConverter::toDomain).toList();
    }

    @Override
    public long countPendingByAuthId(Long authId) {
        if (authId == null) {
            return 0L;
        }
        Long count = mapper.selectCount(new LambdaQueryWrapper<FePartnerAuthRenewalPO>()
                .eq(FePartnerAuthRenewalPO::getAuthId, authId)
                .eq(FePartnerAuthRenewalPO::getStatus, PENDING)
                .eq(FePartnerAuthRenewalPO::getDelFlag, NOT_DELETED));
        return count == null ? 0L : count;
    }

    @Override
    public Long insert(FePartnerAuthRenewal entity) {
        FePartnerAuthRenewalPO po = FePartnerAuthRenewalConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerAuthRenewal entity) {
        return mapper.updateById(FePartnerAuthRenewalConverter.toPO(entity));
    }
}