package org.flowengine.audit.application.dto;

/**
 * 控制测试样本执行项。
 */
public record SampleItem(
        String sampleNo,
        String sampleDesc,
        String evidenceId,
        String result,
        String exceptionNote
) {
}
