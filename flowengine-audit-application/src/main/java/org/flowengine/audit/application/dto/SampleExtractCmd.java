package org.flowengine.audit.application.dto;

/**
 * 样本抽取入参：总体、方法、样本量、种子（同种子可复现）。
 */
public record SampleExtractCmd(
        Integer populationSize,
        String method,
        Integer sampleSize,
        String seed,
        String confidenceLevel,
        Integer isKeyControl
) {
}
