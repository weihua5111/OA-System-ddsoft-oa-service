package org.flowengine.audit.application.dto;

import java.util.List;

/**
 * 控制测试执行提交入参：结论 + 样本结果 + 步骤结果。
 */
public record TestExecuteCmd(
        String conclusion,
        String conclusionNote,
        Integer deviationCount,
        List<SampleItem> samples,
        List<StepItem> steps
) {
}
