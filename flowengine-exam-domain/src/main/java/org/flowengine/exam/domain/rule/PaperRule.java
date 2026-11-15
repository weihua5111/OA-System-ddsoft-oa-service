package org.flowengine.exam.domain.rule;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntFunction;

/**
 * 组卷规则（复刻前端 demo/logic/paper.ts）。
 * <p>
 * 种子随机可复现（mulberry32）；难度配额最大余数法 + 相邻档补齐；存量不足抛错指明缺口；
 * 固定段按选题顺序、随机段抽题避开已选；选项乱序同步映射答案 key。
 */
public final class PaperRule {

    private PaperRule() {
    }

    /** mulberry32 确定性种子随机 */
    public static IntFunction<Double> seededRng(long seed) {
        long[] a = {seed & 0xFFFFFFFFL};
        return ignored -> {
            a[0] = (a[0] + 0x6D2B79F5L) & 0xFFFFFFFFL;
            long t = a[0];
            t = mul32(t ^ (t >>> 15), 1 | t);
            t = (t + mul32(t ^ (t >>> 7), 61 | t)) ^ t;
            return ((t ^ (t >>> 14)) & 0xFFFFFFFFL) / 4294967296.0;
        };
    }

    private static <T> List<T> shuffled(List<T> list, java.util.function.Supplier<Double> rng) {
        List<T> arr = new ArrayList<>(list);
        for (int i = arr.size() - 1; i > 0; i--) {
            int j = (int) Math.floor(rng.get() * (i + 1));
            T tmp = arr.get(i);
            arr.set(i, arr.get(j));
            arr.set(j, tmp);
        }
        return arr;
    }

    /** 分类自身 + 全部后代 */
    public static Set<String> categoryWithDescendants(ArrayNode categories, String rootId) {
        Set<String> out = new HashSet<>();
        out.add(rootId);
        List<String> queue = new ArrayList<>();
        queue.add(rootId);
        while (!queue.isEmpty()) {
            String parent = queue.remove(0);
            for (JsonNode c : categories) {
                String pid = c.path("parentId").asText("");
                String id = c.path("id").asText("");
                if (pid.equals(parent) && !out.contains(id)) {
                    out.add(id);
                    queue.add(id);
                }
            }
        }
        return out;
    }

    private static int bucket(JsonNode q) {
        int d = q.path("difficulty").asInt(3);
        if (d <= 2) {
            return 0;
        }
        return d == 3 ? 1 : 2;
    }

    private static int[] quotaOf(int[] mix, int count) {
        int total = mix[0] + mix[1] + mix[2];
        if (total <= 0) {
            return new int[]{count, 0, 0};
        }
        double[] raw = new double[3];
        int[] base = new int[3];
        int rest = count;
        for (int i = 0; i < 3; i++) {
            raw[i] = (double) mix[i] / total * count;
            base[i] = (int) Math.floor(raw[i]);
            rest -= base[i];
        }
        Integer[] idx = {0, 1, 2};
        java.util.Arrays.sort(idx, (x, y) -> Double.compare(raw[y] % 1, raw[x] % 1));
        for (int i : idx) {
            if (rest <= 0) {
                break;
            }
            base[i]++;
            rest--;
        }
        return base;
    }

    /** 按规则抽题（type/rule/categoryId/count/difficultyMix），exclude 避开固定题 */
    public static List<JsonNode> draw(List<JsonNode> pool, ArrayNode categories, String type, JsonNode rule,
                                      java.util.function.Supplier<Double> rng, Set<String> exclude) {
        String catId = rule.path("categoryId").asText("");
        int count = rule.path("count").asInt(0);
        Set<String> scope = catId.isEmpty() ? null : categoryWithDescendants(categories, catId);
        List<JsonNode> candidates = new ArrayList<>();
        for (JsonNode q : pool) {
            if (!type.equals(q.path("type").asText()) || !"approved".equals(q.path("status").asText())) {
                continue;
            }
            if (exclude.contains(q.path("id").asText())) {
                continue;
            }
            if (scope != null && !scope.contains(q.path("categoryId").asText())) {
                continue;
            }
            candidates.add(q);
        }
        String label = typeLabel(type);
        if (candidates.size() < count) {
            throw new IllegalArgumentException(label + "题库存量不足：需要 " + count + " 题，可用 " + candidates.size() + " 题，缺 " + (count - candidates.size()) + " 题");
        }
        List<List<JsonNode>> buckets = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            buckets.add(new ArrayList<>());
        }
        for (JsonNode q : candidates) {
            buckets.get(bucket(q)).add(q);
        }
        int[] mix = {rule.path("difficultyMix").path(0).asInt(1), rule.path("difficultyMix").path(1).asInt(1), rule.path("difficultyMix").path(2).asInt(1)};
        int[] quota = quotaOf(mix, count);
        List<JsonNode> picked = new ArrayList<>();
        Set<String> taken = new HashSet<>();
        for (int b = 0; b < 3; b++) {
            takeFrom(buckets.get(b), quota[b], rng, taken, picked);
        }
        if (picked.size() < count) {
            for (int b : new int[]{1, 0, 2}) {
                takeFrom(buckets.get(b), count - picked.size(), rng, taken, picked);
            }
        }
        if (picked.size() < count) {
            throw new IllegalArgumentException(label + "题库存量不足：难度配额无法满足，缺 " + (count - picked.size()) + " 题");
        }
        return picked;
    }

    private static void takeFrom(List<JsonNode> bucket, int n, java.util.function.Supplier<Double> rng, Set<String> taken, List<JsonNode> picked) {
        List<JsonNode> available = new ArrayList<>();
        for (JsonNode q : bucket) {
            if (!taken.contains(q.path("id").asText())) {
                available.add(q);
            }
        }
        List<JsonNode> sh = shuffled(available, rng);
        for (int i = 0; i < Math.min(n, sh.size()); i++) {
            JsonNode q = sh.get(i);
            picked.add(q);
            taken.add(q.path("id").asText());
        }
    }

    private static String typeLabel(String type) {
        return switch (type) {
            case "single" -> "单选题";
            case "multiple" -> "多选题";
            case "judge" -> "判断题";
            case "blank" -> "填空题";
            case "essay" -> "简答题";
            case "material" -> "材料题";
            default -> type;
        };
    }

    /**
     * 解析整卷为题目快照（含 paperScore）。
     *
     * @param sections   试卷大题数组
     * @param pool       题库（已审核）
     * @param categories 分类数组
     * @param seed       随机种子
     */
    public static List<JsonNode> compose(ArrayNode sections, List<JsonNode> pool, ArrayNode categories, long seed) {
        long[] state = {seed & 0xFFFFFFFFL};
        java.util.function.Supplier<Double> realRng = () -> {
            state[0] = (state[0] + 0x6D2B79F5L) & 0xFFFFFFFFL;
            long t = state[0];
            t = mul32(t ^ (t >>> 15), 1 | t);
            t = (t + mul32(t ^ (t >>> 7), 61 | t)) ^ t;
            return ((t ^ (t >>> 14)) & 0xFFFFFFFFL) / 4294967296.0;
        };
        java.util.Map<String, JsonNode> byId = new java.util.HashMap<>();
        for (JsonNode q : pool) {
            byId.put(q.path("id").asText(), q);
        }
        Set<String> used = new HashSet<>();
        List<JsonNode> out = new ArrayList<>();
        for (JsonNode sec : sections) {
            String type = sec.path("questionType").asText();
            double scoreEach = sec.path("scoreEach").asDouble(0);
            List<JsonNode> picked;
            if (sec.has("rule") && !sec.get("rule").isNull()) {
                picked = draw(pool, categories, type, sec.get("rule"), realRng, used);
            } else {
                picked = new ArrayList<>();
                for (JsonNode idNode : sec.path("questionIds")) {
                    JsonNode q = byId.get(idNode.asText());
                    if (q != null) {
                        picked.add(q);
                    }
                }
            }
            for (JsonNode q : picked) {
                used.add(q.path("id").asText());
                ObjectNode snap = q.deepCopy();
                snap.put("paperScore", scoreEach);
                out.add(snap);
            }
        }
        return out;
    }

    /** 选项乱序：重排选项 key 并同步映射答案 */
    public static ObjectNode shuffleOptions(JsonNode question, long seed) {
        ObjectNode q = question.deepCopy();
        JsonNode opts = q.path("options");
        if (!opts.isArray() || opts.isEmpty()) {
            return q;
        }
        long[] state = {seed & 0xFFFFFFFFL};
        java.util.function.Supplier<Double> rng = () -> {
            state[0] = (state[0] + 0x6D2B79F5L) & 0xFFFFFFFFL;
            long t = state[0];
            t = mul32(t ^ (t >>> 15), 1 | t);
            t = (t + mul32(t ^ (t >>> 7), 61 | t)) ^ t;
            return ((t ^ (t >>> 14)) & 0xFFFFFFFFL) / 4294967296.0;
        };
        List<JsonNode> order = shuffled(toList(opts), rng);
        List<String> keys = new ArrayList<>();
        opts.forEach(o -> keys.add(o.path("key").asText()));
        java.util.Map<String, String> remap = new java.util.HashMap<>();
        ArrayNode newOpts = q.putArray("options");
        for (int i = 0; i < order.size(); i++) {
            remap.put(order.get(i).path("key").asText(), keys.get(i));
            ObjectNode no = newOpts.addObject();
            no.put("key", keys.get(i));
            no.put("text", order.get(i).path("key").asText().isEmpty() ? "" : order.get(i).path("text").asText());
        }
        ArrayNode newAns = q.putArray("answer");
        for (JsonNode a : question.path("answer")) {
            newAns.add(remap.getOrDefault(a.asText(), a.asText()));
        }
        return q;
    }

    private static List<JsonNode> toList(JsonNode arr) {
        List<JsonNode> list = new ArrayList<>();
        arr.forEach(list::add);
        return list;
    }

    /** 试卷保存校验：返回错误清单（空 = 通过） */
    public static List<String> validate(JsonNode paper) {
        List<String> errors = new ArrayList<>();
        boolean hasQuestions = false;
        for (JsonNode sec : paper.path("sections")) {
            if (sec.path("questionIds").size() > 0 || sec.path("rule").path("count").asInt(0) > 0) {
                hasQuestions = true;
            }
        }
        if (!hasQuestions) {
            errors.add("试卷为空");
        }
        double total = paper.path("totalScore").asDouble(0);
        double pass = paper.path("passScore").asDouble(0);
        if (total <= 0) {
            errors.add("总分必须大于 0");
        }
        if (pass <= 0) {
            errors.add("及格分必须大于 0");
        }
        if (pass > total) {
            errors.add("及格分不能大于总分");
        }
        return errors;
    }

    /** 32 位乘法取低 32 位（替代 Math.imul，兼容编译 release） */
    private static long mul32(long a, long b) {
        return (a * b) & 0xFFFFFFFFL;
    }
}