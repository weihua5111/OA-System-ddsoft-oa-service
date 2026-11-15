package org.flowengine.exam.domain.rule;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 考试领域规则单测（与前端 demo/logic 单测同口径，证明后端复刻一致）。
 */
@Tag("dev")
class ExamRulesTest {

    private static final ObjectMapper M = new ObjectMapper();

    private ObjectNode question(String type, double score, String... answer) {
        ObjectNode q = M.createObjectNode();
        q.put("id", "q" + System.nanoTime());
        q.put("type", type);
        q.put("score", score);
        q.put("difficulty", 3);
        q.put("status", "approved");
        q.put("categoryId", "c1");
        ArrayNode ans = q.putArray("answer");
        for (String a : answer) {
            ans.add(a);
        }
        ArrayNode opts = q.putArray("options");
        for (String k : new String[]{"A", "B", "C", "D"}) {
            ObjectNode o = opts.addObject();
            o.put("key", k);
            o.put("text", "选项" + k);
        }
        q.putArray("children");
        return q;
    }

    private JsonNode ans(String... values) {
        ArrayNode a = M.createArrayNode();
        for (String v : values) {
            a.add(v);
        }
        return a;
    }

    // ===================== 判分 =====================

    @Test
    void gradeSingle() {
        ObjectNode q = question("single", 4, "B");
        assertEquals(4, GradingRule.gradeObjective(q, ans("B"), "partial", "ignoreCase", null).score());
        assertEquals(0, GradingRule.gradeObjective(q, ans("A"), "partial", "ignoreCase", null).score());
        assertEquals(0, GradingRule.gradeObjective(q, null, "partial", "ignoreCase", null).score());
    }

    @Test
    void gradeMultiplePartialAndWrong() {
        ObjectNode q = question("multiple", 6, "A", "B", "C");
        assertEquals(6, GradingRule.gradeObjective(q, ans("C", "A", "B"), "partial", "ignoreCase", null).score());
        assertEquals(3, GradingRule.gradeObjective(q, ans("A", "B"), "partial", "ignoreCase", null).score());
        assertEquals(0, GradingRule.gradeObjective(q, ans("A", "D"), "partial", "ignoreCase", null).score());
        assertEquals(0, GradingRule.gradeObjective(q, ans("A", "B"), "strict", "ignoreCase", null).score());
    }

    @Test
    void gradeBlankNormalizeAndMultiAnswer() {
        ObjectNode q = question("blank", 4, "Hello");
        assertEquals(4, GradingRule.gradeObjective(q, ans("  hello "), "partial", "ignoreCase", null).score());
        assertEquals(0, GradingRule.gradeObjective(q, ans("hello"), "partial", "exact", null).score());
        ObjectNode multi = question("blank", 3, "北京|北京市");
        assertEquals(3, GradingRule.gradeObjective(multi, ans("北京市"), "partial", "ignoreCase", null).score());
        ObjectNode two = question("blank", 4, "北京", "上海");
        assertEquals(2, GradingRule.gradeObjective(two, ans("北京", "广州"), "partial", "ignoreCase", null).score());
    }

    @Test
    void gradeEssayNeedsManual() {
        ObjectNode q = question("essay", 10);
        assertTrue(GradingRule.gradeObjective(q, ans("text"), "partial", "ignoreCase", null).needsManual());
    }

    @Test
    void gradeMaterialMixed() {
        ObjectNode material = question("material", 9);
        ArrayNode children = (ArrayNode) material.get("children");
        ObjectNode c1 = question("single", 4, "A");
        ObjectNode c2 = question("judge", 2, "false");
        ObjectNode c3 = question("essay", 3);
        children.add(c1);
        children.add(c2);
        children.add(c3);
        ObjectNode all = M.createObjectNode();
        all.set(c1.path("id").asText(), ans("A"));
        all.set(c2.path("id").asText(), ans("false"));
        all.set(c3.path("id").asText(), ans("主观"));
        GradingRule.GradeResult r = GradingRule.gradeObjective(material, null, "partial", "ignoreCase", all);
        assertEquals(6, r.score());
        assertTrue(r.needsManual());
    }

    // ===================== 组卷 =====================

    @Test
    void composeReproducibleAndInsufficient() {
        List<JsonNode> pool = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            pool.add(question("single", 5, "A"));
        }
        ArrayNode cats = M.createArrayNode();
        ObjectNode cat = cats.addObject();
        cat.put("id", "c1");
        cat.put("parentId", "");
        ArrayNode sections = M.createArrayNode();
        ObjectNode sec = sections.addObject();
        sec.put("questionType", "single");
        sec.put("scoreEach", 5);
        sec.putArray("questionIds");
        ObjectNode rule = sec.putObject("rule");
        rule.put("categoryId", "");
        rule.put("count", 5);
        ArrayNode mix = rule.putArray("difficultyMix");
        mix.add(1);
        mix.add(1);
        mix.add(1);

        List<JsonNode> a = PaperRule.compose(sections, pool, cats, 7);
        List<JsonNode> b = PaperRule.compose(sections, pool, cats, 7);
        assertEquals(5, a.size());
        for (int i = 0; i < 5; i++) {
            assertEquals(a.get(i).path("id").asText(), b.get(i).path("id").asText());
            assertEquals(5, a.get(i).path("paperScore").asDouble());
        }
        // 存量不足
        ObjectNode big = sec.deepCopy();
        ((ObjectNode) big.get("rule")).put("count", 50);
        ArrayNode sections2 = M.createArrayNode();
        sections2.add(big);
        assertThrows(IllegalArgumentException.class, () -> PaperRule.compose(sections2, pool, cats, 1));
    }

    @Test
    void validatePaperChecks() {
        ObjectNode paper = M.createObjectNode();
        paper.put("totalScore", 50);
        paper.put("passScore", 60);
        ArrayNode secs = paper.putArray("sections");
        ObjectNode s = secs.addObject();
        s.putArray("questionIds").add("q1");
        List<String> errors = PaperRule.validate(paper);
        assertTrue(errors.contains("及格分不能大于总分"));
    }

    // ===================== 状态机 =====================

    @Test
    void stateTransitions() {
        assertTrue(ExamStateRule.canTransition("draft", "published"));
        assertTrue(ExamStateRule.canTransition("published", "ongoing"));
        assertTrue(ExamStateRule.canTransition("ongoing", "ended"));
        assertTrue(ExamStateRule.canTransition("ended", "archived"));
        assertTrue(ExamStateRule.canTransition("published", "cancelled"));
        assertFalse(ExamStateRule.canTransition("draft", "ongoing"));
        assertFalse(ExamStateRule.canTransition("archived", "draft"));
        assertFalse(ExamStateRule.canTransition("ended", "cancelled"));
    }

    @Test
    void deriveStatusByTime() {
        ObjectNode exam = M.createObjectNode();
        exam.put("status", "published");
        exam.put("startTime", "2026-11-15T09:00:00");
        exam.put("endTime", "2026-11-15T11:00:00");
        long start = ExamStateRule.parseTimePublic("2026-11-15T09:00:00");
        long end = ExamStateRule.parseTimePublic("2026-11-15T11:00:00");
        assertEquals("published", ExamStateRule.deriveStatus(exam, start - 1000));
        assertEquals("ongoing", ExamStateRule.deriveStatus(exam, start));
        assertEquals("ended", ExamStateRule.deriveStatus(exam, end));
    }

    @Test
    void entryChecks() {
        ObjectNode exam = M.createObjectNode();
        exam.put("status", "ongoing");
        exam.put("startTime", "2026-11-15T09:00:00");
        exam.put("endTime", "2026-11-15T11:00:00");
        exam.put("maxAttempts", 1);
        exam.put("lateMinutes", 15);
        long start = ExamStateRule.parseTimePublic("2026-11-15T09:00:00");
        assertTrue(ExamStateRule.canEnter(exam, 0, "pending", start + 60_000).ok());
        assertFalse(ExamStateRule.canEnter(exam, 0, "pending", start + 16 * 60_000).ok());
        assertFalse(ExamStateRule.canEnter(exam, 1, "submitted", start + 1000).ok());
        assertFalse(ExamStateRule.canEnter(exam, 0, "disqualified", start + 1000).ok());
    }

    // ===================== 证书 =====================

    @Test
    void certNoGenerateValidate() {
        String no = CertificateRule.generateCertNo("AQ2026", 7);
        assertTrue(no.matches("^CERT-AQ2026-0007-[0-9A-Z]$"));
        assertTrue(CertificateRule.validateCertNo(no));
        String tampered = no.substring(0, no.length() - 1) + (no.endsWith("0") ? "1" : "0");
        assertFalse(CertificateRule.validateCertNo(tampered));
        assertFalse(CertificateRule.validateCertNo("CERT-XX-0001"));
    }

    @Test
    void certIssueCondition() {
        ObjectNode score = M.createObjectNode();
        score.put("passed", true);
        score.put("status", "published");
        score.put("disqualified", false);
        ObjectNode exam = M.createObjectNode();
        exam.put("certTemplateId", "t1");
        assertTrue(CertificateRule.shouldIssue(score, exam));
        score.put("passed", false);
        assertFalse(CertificateRule.shouldIssue(score, exam));
    }

    // ===================== 成绩 =====================

    @Test
    void appealTransitionsAndVisibility() {
        assertTrue(ScoreRule.canAppealTransition("pending", "reviewing"));
        assertTrue(ScoreRule.canAppealTransition("reviewing", "adjusted"));
        assertFalse(ScoreRule.canAppealTransition("pending", "adjusted"));
        assertFalse(ScoreRule.canAppealTransition("upheld", "reviewing"));
        ObjectNode s = M.createObjectNode();
        s.put("status", "unpublished");
        assertFalse(ScoreRule.isVisible(s));
        s.put("status", "published");
        assertTrue(ScoreRule.isVisible(s));
    }

    @Test
    void bestOfAttempts() {
        List<JsonNode> records = new ArrayList<>();
        ObjectNode a = M.createObjectNode();
        a.put("candidateId", "c1");
        a.put("totalScore", 60);
        a.put("disqualified", false);
        ObjectNode b = M.createObjectNode();
        b.put("candidateId", "c1");
        b.put("totalScore", 82);
        b.put("disqualified", false);
        records.add(a);
        records.add(b);
        List<JsonNode> best = ScoreRule.bestOfAttempts(records);
        assertEquals(1, best.size());
        assertEquals(82, best.get(0).path("totalScore").asDouble());
    }

    // ===================== 统计 =====================

    @Test
    void summaryAndBuckets() {
        List<Double> scores = List.of(55.0, 65.0, 75.0, 85.0, 95.0);
        StatsRule.Summary s = StatsRule.summary(scores, 60);
        assertEquals(5, s.count());
        assertEquals(75, s.avg());
        assertEquals(95, s.max());
        assertEquals(55, s.min());
        assertEquals(80, s.passRate());
        assertEquals(14.1, s.stdDev(), 0.1);
        int[] b = StatsRule.buckets(scores, 100);
        assertArrayEquals(new int[]{1, 1, 1, 1, 1}, b);
        assertEquals(0, StatsRule.summary(List.of(), 60).count());
    }

    @Test
    void rankCompetition() {
        List<JsonNode> records = new ArrayList<>();
        double[] scores = {90, 80, 80, 70};
        for (double sc : scores) {
            ObjectNode n = M.createObjectNode();
            n.put("totalScore", sc);
            n.put("disqualified", false);
            records.add(n);
        }
        StatsRule.rank(records);
        assertEquals(1, records.get(0).path("rank").asInt());
        assertEquals(2, records.get(1).path("rank").asInt());
        assertEquals(2, records.get(2).path("rank").asInt());
        assertEquals(4, records.get(3).path("rank").asInt());
    }

    // ===================== 防作弊 =====================

    @Test
    void antiCheatSwitchLimit() {
        ObjectNode policy = M.createObjectNode();
        policy.put("switchLimit", 3);
        policy.put("forceSubmit", true);
        policy.put("disableCopy", true);
        policy.put("monitorFullscreen", true);
        assertEquals("warn", AntiCheatRule.register(0, "switch_screen", policy, 1000, 1, M::createObjectNode).action());
        assertEquals("force_submit", AntiCheatRule.register(2, "switch_screen", policy, 1000, 3, M::createObjectNode).action());
        assertTrue(AntiCheatRule.register(0, "copy", policy, 1000, 1, M::createObjectNode).blocked());
        policy.put("switchLimit", 0);
        assertEquals("record", AntiCheatRule.register(9, "switch_screen", policy, 1000, 10, M::createObjectNode).action());
    }
}