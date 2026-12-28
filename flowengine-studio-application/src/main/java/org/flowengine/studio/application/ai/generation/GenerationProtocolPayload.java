package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-12：解析阶段从模型输出提取的原始数据/事件扩展载荷
 * （dataSources / variables / 页面级 events / 节点级 fieldValidation / condition / repeat / events）。
 * <p>
 * 仅承载模型原始 JSON（未校验）；校验与编译由 {@link GenerationProtocolValidator} 完成。
 */
public record GenerationProtocolPayload(
        JsonNode dataSources,
        JsonNode variables,
        JsonNode events,
        Map<String, NodeExtras> nodeExtras
) {

    public static final GenerationProtocolPayload EMPTY =
            new GenerationProtocolPayload(null, null, null, Map.of());

    public GenerationProtocolPayload {
        nodeExtras = nodeExtras == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(nodeExtras));
    }

    /** 节点级扩展字段（均为模型原始 JSON）。 */
    public record NodeExtras(JsonNode fieldValidation, JsonNode condition, JsonNode repeat, JsonNode events) {
        public boolean hasAny() {
            return present(fieldValidation) || present(condition) || present(repeat) || present(events);
        }
    }

    public boolean hasAny() {
        return present(dataSources) || present(variables) || present(events) || !nodeExtras.isEmpty();
    }

    private static boolean present(JsonNode node) {
        return node != null && !node.isNull() && !node.isMissingNode();
    }
}
