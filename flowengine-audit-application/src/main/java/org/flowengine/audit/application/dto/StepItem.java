package org.flowengine.audit.application.dto;

/**
 * 控制测试步骤执行项。
 */
public record StepItem(
        Integer stepNo,
        String procedure,
        String expectedResult,
        String actualResult,
        String result
) {
}
