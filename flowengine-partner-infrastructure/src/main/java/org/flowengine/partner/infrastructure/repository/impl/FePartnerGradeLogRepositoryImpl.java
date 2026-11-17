package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.entity.FePartnerGradeLog;
import org.flowengine.partner.domain.repository.FePartnerGradeLogRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerGradeLogPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerGradeLogConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerGradeLogMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 伙伴等级调整流水仓储实现。
 * 20261116-chenweihua：显式 del_flag 条件（不加 @TableLogic）。
 * <b>只写不改</b>：不提供 update / deleteByIds（契约 01 卷 §1.6，端口层已杜绝）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerGradeLogRepositoryImpl implements FePartnerGradeLogRepository {

    private final FePartnerGradeLogMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public Long insert(FePartnerGradeLog entity) {
        FePartnerGradeLogPO po = FePartnerGradeLogConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public List<FePartnerGradeLog> selectByPartnerId(Long partnerId) {
        if (partnerId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerGradeLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerGradeLogPO::getPartnerId, partnerId)
                .eq(FePartnerGradeLogPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerGradeLogPO::getCreateTime)
                .orderByAsc(FePartnerGradeLogPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerGradeLogConverter::toDomain).toList();
    }
}
