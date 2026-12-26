package org.flowengine.audit.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.repository.ControlFeedbackRepository;
import org.flowengine.audit.infrastructure.mapper.AuditControlFeedbackMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;

/** 控制有效性回写端口实现：仅更新 audit_control 有效性相关列。 */
@Repository("controlFeedbackRepositoryImpl")
@RequiredArgsConstructor
public class ControlFeedbackRepositoryImpl implements ControlFeedbackRepository {

    private final AuditControlFeedbackMapper feedbackMapper;

    @Override
    public void writeDesignEffectiveness(String controlId, String effectiveness) {
        feedbackMapper.updateDesignEffectiveness(controlId, effectiveness);
    }

    @Override
    public void writeOperatingEffectiveness(String controlId, String effectiveness) {
        feedbackMapper.updateOperatingEffectiveness(controlId, effectiveness);
    }

    @Override
    public void setNextTestAt(String controlId, LocalDate nextTestAt) {
        if (nextTestAt != null) {
            feedbackMapper.updateNextTestAt(controlId, nextTestAt);
        }
    }
}
