package org.flowengine.exam.domain.model.entity;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ExamSession 实体规则测试（截止时间取较早、乱序可复现且与 mulberry32 参考实现逐位一致）。
 */
@Tag("dev")
class ExamSessionTest {

    private static final ObjectMapper M = new ObjectMapper();

    private List<JsonNode> questions(int n) {
        List<JsonNode> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            ObjectNode q = M.createObjectNode();
            q.put("id", "q" + i);
            out.add(q);
        }
        return out;
    }

    /** 参考实现：JS mulberry32 + Fisher-Yates（独立重写，锁随机口径不随实现漂移） */
    private static List<Integer> referenceShuffle(int n, long seed) {
        long[] state = {seed & 0xFFFFFFFFL};
        java.util.function.Supplier<Double> rng = () -> {
            state[0] = (state[0] + 0x6D2B79F5L) & 0xFFFFFFFFL;
            long t = state[0];
            t = imul(t ^ (t >>> 15), 1 | t);
            t = (t + imul(t ^ (t >>> 7), 61 | t)) ^ t;
            return ((t ^ (t >>> 14)) & 0xFFFFFFFFL) / 4294967296.0;
        };
        List<Integer> arr = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            arr.add(i);
        }
        for (int i = arr.size() - 1; i > 0; i--) {
            int j = (int) Math.floor(rng.get() * (i + 1));
            int tmp = arr.get(i);
            arr.set(i, arr.get(j));
            arr.set(j, tmp);
        }
        return arr;
    }

    private static long imul(long a, long b) {
        return (a * b) & 0xFFFFFFFFL;
    }

    // ===================== 截止时间 =====================

    @Test
    void 截止_结束时间更早取结束() {
        assertEquals(2000, ExamSession.deadline(1000, 60, 2000));
    }

    @Test
    void 截止_时长更早取时长() {
        long now = 1_000_000;
        assertEquals(now + 60 * 60_000, ExamSession.deadline(now, 60, now + 3 * 3_600_000));
    }

    @Test
    void 截止_结束缺失只按时长() {
        long now = 1_000_000;
        assertEquals(now + 60 * 60_000, ExamSession.deadline(now, 60, 0));
        assertEquals(now + 60 * 60_000, ExamSession.deadline(now, 60, -1));
    }

    @Test
    void 截止_两者相等取同值() {
        long now = 1_000_000;
        long end = now + 30 * 60_000;
        assertEquals(end, ExamSession.deadline(now, 30, end));
    }

    // ===================== 题目乱序 =====================

    @Test
    void 乱序_同种子可复现() {
        List<JsonNode> qs = questions(10);
        assertEquals(ExamSession.shuffleQuestions(qs, 7), ExamSession.shuffleQuestions(qs, 7));
    }

    @Test
    void 乱序_保持元素集合且不改入参() {
        List<JsonNode> qs = questions(10);
        List<JsonNode> before = new ArrayList<>(qs);
        List<JsonNode> shuffled = ExamSession.shuffleQuestions(qs, 42);
        assertEquals(before, qs);
        Set<JsonNode> set = new HashSet<>(shuffled);
        assertEquals(10, set.size());
        assertTrue(set.containsAll(before));
    }

    @Test
    void 乱序_与mulberry32参考实现逐位一致() {
        for (long seed : new long[]{7, 1234567890123L, 0xFFFFFFFFL}) {
            List<JsonNode> qs = questions(12);
            List<JsonNode> shuffled = ExamSession.shuffleQuestions(qs, seed);
            List<Integer> expected = referenceShuffle(12, seed);
            for (int i = 0; i < expected.size(); i++) {
                assertEquals("q" + expected.get(i), shuffled.get(i).path("id").asText(), "seed=" + seed + " idx=" + i);
            }
        }
    }

    @Test
    void 乱序_空与单元素原样() {
        assertTrue(ExamSession.shuffleQuestions(List.of(), 7).isEmpty());
        List<JsonNode> one = questions(1);
        assertEquals(one, ExamSession.shuffleQuestions(one, 7));
    }
}