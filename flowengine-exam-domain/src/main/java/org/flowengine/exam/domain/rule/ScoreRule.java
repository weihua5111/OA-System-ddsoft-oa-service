package org.flowengine.exam.domain.rule;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 成绩流转规则（复刻前端 demo/logic/score.ts）。
 * <p>
 * 可见性：非 unpublished 即可见；申诉状态机 pending→reviewing→upheld/adjusted；
 * 重考取最高分（违纪记录不参与竞争，全违纪时保留违纪记录）。
 */
public final class ScoreRule {

    private ScoreRule() {
    }

    private static final Map<String, Set<String>> APPEAL_TRANSITIONS = Map.of(
            "pending", Set.of("reviewing"),
            "reviewing", Set.of("upheld", "adjusted"),
            "upheld", Set.of(),
            "adjusted", Set.of()
    );

    public static boolean canAppealTransition(String from, String to) {
        return APPEAL_TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    public static boolean isVisible(JsonNode score) {
        return !"unpublished".equals(score.path("status").asText("unpublished"));
    }

    /** 每考生取最优成绩（重考取最高，违纪不参与竞争） */
    public static List<JsonNode> bestOfAttempts(List<JsonNode> records) {
        Map<String, List<JsonNode>> byCandidate = new HashMap<>();
        for (JsonNode r : records) {
            byCandidate.computeIfAbsent(r.path("candidateId").asText(), k -> new ArrayList<>()).add(r);
        }
        List<JsonNode> out = new ArrayList<>();
        for (List<JsonNode> list : byCandidate.values()) {
            List<JsonNode> valid = new ArrayList<>();
            for (JsonNode r : list) {
                if (!r.path("disqualified").asBoolean(false)) {
                    valid.add(r);
                }
            }
            List<JsonNode> pool = valid.isEmpty() ? list : valid;
            JsonNode best = pool.get(0);
            for (JsonNode r : pool) {
                if (r.path("totalScore").asDouble(0) > best.path("totalScore").asDouble(0)) {
                    best = r;
                }
            }
            out.add(best);
        }
        return out;
    }
}