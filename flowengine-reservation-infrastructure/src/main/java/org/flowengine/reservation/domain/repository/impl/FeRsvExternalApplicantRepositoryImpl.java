package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvExternalApplicant;
import org.flowengine.reservation.domain.repository.FeRsvExternalApplicantRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvExternalApplicantMapper;
import org.springframework.stereotype.Repository;

/**
 * 外部申请人仓储实现。
 * 20261007-chenweihua：手机号一律 trim 后再匹配。
 * 前端输入框很容易带出首尾空格，不做归一会出现「同一个人的两条记录」，
 * 而他凭手机号查「我的预约」时只能看到其中一条，另一条永远找不回来。
 */
@Repository
@RequiredArgsConstructor
public class FeRsvExternalApplicantRepositoryImpl implements FeRsvExternalApplicantRepository {

    private final FeRsvExternalApplicantMapper applicantMapper;

    private static final String NOT_DELETED = "0";

    @Override
    public FeRsvExternalApplicant selectByMobile(String mobile) {
        if (StringUtils.isBlank(mobile)) {
            return null;
        }
        LambdaQueryWrapper<FeRsvExternalApplicant> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvExternalApplicant::getMobile, mobile.trim())
            .eq(FeRsvExternalApplicant::getDelFlag, NOT_DELETED)
            .last("LIMIT 1");
        return applicantMapper.selectOne(wrapper);
    }

    @Override
    public FeRsvExternalApplicant selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvExternalApplicant> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvExternalApplicant::getId, id)
            .eq(FeRsvExternalApplicant::getDelFlag, NOT_DELETED)
            .last("LIMIT 1");
        return applicantMapper.selectOne(wrapper);
    }

    @Override
    public int insert(FeRsvExternalApplicant applicant) {
        return applicantMapper.insert(applicant);
    }

    @Override
    public int update(FeRsvExternalApplicant applicant) {
        LambdaUpdateWrapper<FeRsvExternalApplicant> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvExternalApplicant::getId, applicant.getId())
            .eq(FeRsvExternalApplicant::getDelFlag, NOT_DELETED);
        return applicantMapper.update(applicant, wrapper);
    }
}
