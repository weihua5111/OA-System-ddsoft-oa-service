package org.flowengine.audit.application.dto;

import org.flowengine.audit.domain.model.entity.ControlTest;
import org.flowengine.audit.domain.model.entity.TestSample;
import org.flowengine.audit.domain.model.entity.TestStep;

import java.util.List;

/**
 * 控制测试详情：计划 + 样本 + 步骤。
 */
public record ControlTestDetail(ControlTest test, List<TestSample> samples, List<TestStep> steps) {
}
