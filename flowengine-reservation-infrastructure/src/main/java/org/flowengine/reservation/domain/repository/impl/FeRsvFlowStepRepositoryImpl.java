package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvFlowStep;
import org.flowengine.reservation.domain.repository.FeRsvFlowStepRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvFlowStepMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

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
        LambdaQueryWrapper<FeRsvFlowStep> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFlowStep::getTemplateId, templateId)
                .orderByAsc(FeRsvFlowStep::getSort)
                .orderByAsc(FeRsvFlowStep::getStepNo);
        return mapper.selectList(wrapper);
    }

    @Override
    public int insert(FeRsvFlowStep step) {
        return mapper.insert(step);
    }

    @Override
    public int deleteByTemplateId(Long templateId) {
        LambdaUpdateWrapper<FeRsvFlowStep> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvFlowStep::getTemplateId, templateId);
        return mapper.delete(wrapper);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvFlowStep> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvFlowStep::getId, id);
        return mapper.delete(wrapper);
    }
}