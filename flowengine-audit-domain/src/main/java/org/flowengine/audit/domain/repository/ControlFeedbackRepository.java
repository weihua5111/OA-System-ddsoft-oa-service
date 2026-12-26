package org.flowengine.audit.domain.repository;

import java.time.LocalDate;

/**
 * 控制有效性回写端口：控制测试结论回写 audit_control 的有效性与下次测试日期。
 */
public interface ControlFeedbackRepository {

    void writeDesignEffectiveness(String controlId, String effectiveness);

    void writeOperatingEffectiveness(String controlId, String effectiveness);

    void setNextTestAt(String controlId, LocalDate nextTestAt);
}
