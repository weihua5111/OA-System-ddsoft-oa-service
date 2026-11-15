package org.flowengine.exam.domain.rule;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;

/**
 * 客观题判分规则（复刻前端 demo/logic/grading.ts，口径一致）。
 * <p>
 * 单选/判断：全对满分否则 0；多选：错选始终 0，漏选按策略（partial 半分向下取整 0.5 / strict 0）；
 * 填空：按空均分、归一化（ignoreCase 去空白 lowercase）、同空多答案 | 分隔任一匹配；
 * 简答 needsManual；材料题逐子题汇总，含主观子题 needsManual。
 */
public final class GradingRule {

    private GradingRule() {
    }

    /** 判分结果 */
    public record GradeResult(double score, double maxScore, String result, boolean needsManual) {
    }

    private static double scoreOf(JsonNode q) {
        if (q.has("paperScore")) {
            return q.get("paperScore").asDouble();
        }
        return q.path("score").asDouble(0);
    }

    private static String normBlank(String text, String blankMatch) {
        String t = text == null ? "" : text.trim();
        return "ignoreCase".equals(blankMatch) ? t.toLowerCase() : t;
    }

    private static boolean blankMatch(String expected, String actual, String blankMatch) {
        String a = normBlank(actual, blankMatch);
        for (String cand : expected.split("\\|")) {
            if (normBlank(cand, blankMatch).equals(a)) {
                return true;
            }
        }
        return false;
    }

    private static String classify(boolean full, boolean partial) {
        if (full) {
            return "full";
        }
        return partial ? "partial" : "wrong";
    }

    private static boolean isEmptyAnswer(JsonNode answer) {
        if (answer == null || !answer.isArray() || answer.isEmpty()) {
            return true;
        }
        for (JsonNode n : answer) {
            if (n.asText("") != null && !n.asText("").trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /**
     * 判一道题。
     *
     * @param q          题目节点（type/answer/options/children/score/paperScore）
     * @param answer     该题答案数组（可空）
     * @param strategy   多选策略 strict/partial
     * @param blankMatch 填空匹配 exact/ignoreCase
     * @param allAnswers 整卷答案对象（材料题子题按 id 取，可空）
     */
    public static GradeResult gradeObjective(JsonNode q, JsonNode answer, String strategy, String blankMatch, JsonNode allAnswers) {
        double max = scoreOf(q);
        String type = q.path("type").asText("");
        switch (type) {
            case "single":
            case "judge": {
                if (isEmptyAnswer(answer)) {
                    return new GradeResult(0, max, "empty", false);
                }
                String expected = q.path("answer").path(0).asText("");
                boolean ok = answer.size() == 1 && answer.path(0).asText("").equals(expected);
                return new GradeResult(ok ? max : 0, max, ok ? "full" : "wrong", false);
            }
            case "multiple": {
                if (isEmptyAnswer(answer)) {
                    return new GradeResult(0, max, "empty", false);
                }
                java.util.Set<String> expected = new java.util.HashSet<>();
                q.path("answer").forEach(n -> expected.add(n.asText()));
                java.util.Set<String> picked = new java.util.HashSet<>();
                answer.forEach(n -> picked.add(n.asText()));
                boolean hasWrong = picked.stream().anyMatch(p -> !expected.contains(p));
                if (hasWrong) {
                    return new GradeResult(0, max, "wrong", false);
                }
                if (picked.size() == expected.size()) {
                    return new GradeResult(max, max, "full", false);
                }
                if ("strict".equals(strategy)) {
                    return new GradeResult(0, max, "wrong", false);
                }
                double half = Math.floor(max) / 2;
                return new GradeResult(half, max, "partial", false);
            }
            case "blank": {
                if (isEmptyAnswer(answer)) {
                    return new GradeResult(0, max, "empty", false);
                }
                JsonNode expectedArr = q.path("answer");
                int blanks = expectedArr.size();
                if (blanks == 0) {
                    return new GradeResult(0, max, "wrong", false);
                }
                double per = max / blanks;
                double earned = 0;
                int hit = 0;
                for (int i = 0; i < blanks; i++) {
                    String actual = answer.path(i).asText("");
                    if (blankMatch(expectedArr.path(i).asText(""), actual, blankMatch)) {
                        earned += per;
                        hit++;
                    }
                }
                double score = Math.round(earned * 100) / 100.0;
                return new GradeResult(score, max, classify(hit == blanks, hit > 0), false);
            }
            case "material": {
                double score = 0;
                boolean needsManual = false;
                for (JsonNode child : q.path("children")) {
                    JsonNode childAns = allAnswers == null ? null : allAnswers.get(child.path("id").asText());
                    GradeResult r = gradeObjective(child, childAns, strategy, blankMatch, allAnswers);
                    score += r.score();
                    needsManual |= r.needsManual();
                }
                score = Math.round(score * 100) / 100.0;
                return new GradeResult(score, max, classify(score >= max, score > 0 || needsManual), needsManual);
            }
            default:
                return new GradeResult(0, max, "empty", true);
        }
    }

    /** 整卷客观判分：汇总客观分 + 收集需人工阅卷题目 id */
    public static TotalResult gradeTotal(ArrayNode questions, JsonNode answers, String strategy, String blankMatch) {
        double objective = 0;
        java.util.List<String> manual = new java.util.ArrayList<>();
        for (JsonNode q : questions) {
            JsonNode ans = answers == null ? null : answers.get(q.path("id").asText());
            GradeResult r = gradeObjective(q, ans, strategy, blankMatch, answers);
            objective += r.score();
            if (r.needsManual()) {
                manual.add(q.path("id").asText());
            }
        }
        return new TotalResult(Math.round(objective * 100) / 100.0, manual);
    }

    /** 整卷判分结果 */
    public record TotalResult(double objectiveScore, java.util.List<String> manualQuestionIds) {
    }
}