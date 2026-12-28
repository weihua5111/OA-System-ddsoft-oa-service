package org.flowengine.studio.application.ai.generation;

import org.flowengine.studio.domain.ai.AiGeneratedNode;

import java.util.List;

/**
 * 生成结果编译 + 校验窄端口：Compile（生成 UI Document v2）与 Validate（Catalog + UI Document）。
 * <p>
 * 默认实现 {@link DefaultGenerationValidatorAdapter} 复用 {@code StudioCatalogValidator} 与
 * {@code UiDocumentValidator}；STUDIO-AI-11 完整校验/修复器完成后可替换本端口实现
 * （新 Bean 标 {@code @Primary}，或把 {@code flowengine.studio.ai.generation.validator-adapter}
 * 设为非 default 值并注册新 Bean）。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
public interface GenerationValidatorPort {

    /**
     * 编译为 UI Document v2 并按 Catalog + UI Document 校验；业务失败以结构化 issues 返回，不抛异常。
     */
    GenerationValidationOutcome compileAndValidate(List<AiGeneratedNode> nodes);

    /**
     * 20261227-chenweihua STUDIO-AI-12：携带数据/事件协议扩展载荷的编译 + 校验。
     * 默认委托旧方法（不破坏既有实现/视觉复刻调用与旧测试）；生成适配器覆写后校验并编译
     * dataSources/variables/events/fieldValidation/condition/repeat。
     */
    default GenerationValidationOutcome compileAndValidate(List<AiGeneratedNode> nodes,
                                                           GenerationProtocolPayload payload) {
        return compileAndValidate(nodes);
    }
}
