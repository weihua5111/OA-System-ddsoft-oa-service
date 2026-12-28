package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.databind.JsonNode;
import org.flowengine.studio.domain.ai.AiGeneratedNode;

import java.util.List;

/**
 * STUDIO-AI-11：生成输出校验端口（供 AI-08 编排器注入；默认实现为 {@link StudioAiOutputValidator}）。
 * <p>
 * 输入为模型产出的不可信候选数据：完整 UI Document v2 草案（对象）或节点数组（自动包装为 nodes）；
 * 输出为结构化问题 + 归一化后的候选文档。端口实现不得抛业务异常（除编程错误外）以吞掉错误——
 * 所有非法输入都通过 [{@link StudioAiValidationResult#ok()} = false + issues] 表达。
 * 20261227-chenweihua
 */
public interface GenerationValidatorPort {

    /**
     * 校验候选生成输出。
     *
     * @param candidate UI Document v2 草案（JSON 对象）或节点数组（JSON 数组）
     * @return 校验结果（含结构化 issues、归一化记录与归一化后的文档）
     */
    StudioAiValidationResult validate(JsonNode candidate);

    /**
     * 校验 AI 生成节点（与既有 {@link AiGeneratedNode} 协议兼容的入口）。
     */
    StudioAiValidationResult validateNodes(List<AiGeneratedNode> nodes);
}
