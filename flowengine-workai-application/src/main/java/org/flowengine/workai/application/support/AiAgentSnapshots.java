package org.flowengine.workai.application.support;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.flowengine.workai.domain.model.ai.AiModels.Agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** 智能体发布快照的序列化/反序列化（不可变版本与草稿解耦）。 */
public final class AiAgentSnapshots {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private AiAgentSnapshots() {
    }

    public static String toSnapshot(Agent a) {
        try {
            return MAPPER.writeValueAsString(a);
        } catch (Exception e) {
            throw new IllegalStateException("智能体快照序列化失败", e);
        }
    }

    public static Agent fromSnapshot(String json, Long agentId, Long versionId) {
        try {
            JsonNode n = MAPPER.readTree(json == null ? "{}" : json);
            return new Agent(agentId, text(n, "code"), text(n, "name"), text(n, "avatar"), text(n, "description"),
                    text(n, "category"), text(n, "welcome"), strList(n, "suggestions"), text(n, "systemPrompt"),
                    longVal(n, "modelId"), decimal(n, "temperature", new BigDecimal("0.70")),
                    n.path("maxTokens").asInt(2048), strListOrStar(n, "toolCodes"), longList(n, "knowledgeIds"),
                    longVal(n, "workflowId"), longList(n, "skillIds"), textOr(n, "scopeType", "ALL"),
                    strList(n, "scopeIds"), !n.has("outputSafety") || n.path("outputSafety").asBoolean(true),
                    "PUBLISHED", versionId, 0, n.path("sort").asInt(0));
        } catch (Exception e) {
            throw new IllegalStateException("智能体版本快照解析失败", e);
        }
    }

    private static String text(JsonNode n, String f) {
        JsonNode v = n.path(f);
        return v.isMissingNode() || v.isNull() ? "" : v.asText("");
    }

    private static String textOr(JsonNode n, String f, String def) {
        String v = text(n, f);
        return v.isBlank() ? def : v;
    }

    private static Long longVal(JsonNode n, String f) {
        JsonNode v = n.path(f);
        return v.isMissingNode() || v.isNull() ? null : v.asLong();
    }

    private static BigDecimal decimal(JsonNode n, String f, BigDecimal def) {
        JsonNode v = n.path(f);
        return v.isMissingNode() || v.isNull() ? def : v.decimalValue();
    }

    private static List<String> strList(JsonNode n, String f) {
        List<String> out = new ArrayList<>();
        JsonNode arr = n.path(f);
        if (arr.isArray()) {
            arr.forEach(x -> {
                if (!x.isNull()) {
                    out.add(x.asText());
                }
            });
        }
        return out;
    }

    private static List<String> strListOrStar(JsonNode n, String f) {
        List<String> out = strList(n, f);
        return out.isEmpty() ? List.of("*") : out;
    }

    private static List<Long> longList(JsonNode n, String f) {
        List<Long> out = new ArrayList<>();
        JsonNode arr = n.path(f);
        if (arr.isArray()) {
            arr.forEach(x -> {
                if (!x.isNull()) {
                    out.add(x.asLong());
                }
            });
        }
        return out;
    }
}