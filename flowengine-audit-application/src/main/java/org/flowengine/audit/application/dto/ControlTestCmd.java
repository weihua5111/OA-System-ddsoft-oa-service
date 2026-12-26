package org.flowengine.audit.application.dto;

import java.time.LocalDate;

/**
 * 控制测试计划新增 / 修改入参。
 */
public record ControlTestCmd(
        String controlId,
        LocalDate periodStart,
        LocalDate periodEnd,
        String testType,
        String method,
        Integer populationSize,
        Integer sampleSize,
        String confidenceLevel,
        String seed,
        String testerId,
        String testerName,
        String remark
) {
}
