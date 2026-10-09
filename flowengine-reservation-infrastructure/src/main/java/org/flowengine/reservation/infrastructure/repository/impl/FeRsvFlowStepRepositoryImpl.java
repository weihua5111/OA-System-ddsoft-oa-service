package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvFlowStep;
import org.flowengine.reservation.domain.repository.FeRsvFlowStepRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvFlowStepMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvFlowStepConverter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvFlowStepPO;

/**
 * 流程步骤仓储实现。
 * 20261007-chenweihua：步骤无 del_flag，按主键/模板物理删除。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvFlowStepRepositoryImpl implements FeRsvFlowStepRepository {

    private final FeRsvFlowStepMapper mapper;

    @Override
    public List<FeRsvFlowStep> listByTemplateId(Long templateId) {
        LambdaQueryWrapper<FeRsvFlowStepPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFlowStepPO::getTemplateId, templateId)
                .orderByAsc(FeRsvFlowStepPO::getSort)
                .orderByAsc(FeRsvFlowStepPO::getStepNo);
        return mapper.selectList(wrapper).stream().map(FeRsvFlowStepConverter::toDomain).toList();
    }

    @Override
    public int insert(FeRsvFlowStep step) {
        return mapper.insert(FeRsvFlowStepConverter.toPO(step));
    }

    @Override
    public int deleteByTemplateId(Long templateId) {
        LambdaUpdateWrapper<FeRsvFlowStepPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvFlowStepPO::getTemplateId, templateId);
        return mapper.delete(wrapper);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvFlowStepPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvFlowStepPO::getId, id);
        return mapper.delete(wrapper);
    }
}
