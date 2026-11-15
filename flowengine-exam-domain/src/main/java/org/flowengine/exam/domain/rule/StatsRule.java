package org.flowengine.exam.domain.rule;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;

/**
 * 统计规则（复刻前端 demo/logic/stats.ts）。
 * <p>
 * 概览（平均/最高/最低/及格率/总体标准差）；分数段按总分百分比；竞赛排名（同分同名次，违纪排最后）。
 * 空集返回零值不抛异常；比率保留 1 位小数。
 */
public final class StatsRule {

    private StatsRule() {
    }

    private static double round1(double n) {
        return Math.round(n * 10) / 10.0;
    }

    /** 考试概览 */
    public record Summary(int count, double avg, double max, double min, double passRate, double stdDev) {
    }

    public static Summary summary(List<Double> scores, double passScore) {
        if (scores.isEmpty()) {
            return new Summary(0, 0, 0, 0, 0, 0);
        }
        int count = scores.size();
        double sum = 0;
        double max = Double.NEGATIVE_INFINITY;
        double min = Double.POSITIVE_INFINITY;
        int pass = 0;
        for (double s : scores) {
            sum += s;
            max = Math.max(max, s);
            min = Math.min(min, s);
            if (s >= passScore) {
                pass++;
            }
        }
        double avg = sum / count;
        double variance = 0;
        for (double s : scores) {
            variance += (s - avg) * (s - avg);
        }
        variance /= count;
        return new Summary(count, round1(avg), max, min, round1((double) pass / count * 100), round1(Math.sqrt(variance)));
    }

    /** 分数段（按总分百分比：<60/60-69/70-79/80-89/>=90） */
    public static int[] buckets(List<Double> scores, double totalScore) {
        int[] b = new int[5];
        if (totalScore <= 0) {
            return b;
        }
        double[] edges = {60, 70, 80, 90};
        for (double s : scores) {
            double pct = s / totalScore * 100;
            int below = 0;
            for (double e : edges) {
                if (pct < e) {
                    below++;
                }
            }
            b[4 - below]++;
        }
        return b;
    }

    /** 竞赛排名：同分同名次（1,2,2,4），违纪排最后；原地写入 rank 字段 */
    public static void rank(List<JsonNode> records) {
        List<JsonNode> sorted = new ArrayList<>(records);
        sorted.sort((a, b) -> {
            boolean da = a.path("disqualified").asBoolean(false);
            boolean db = b.path("disqualified").asBoolean(false);
            if (da != db) {
                return da ? 1 : -1;
            }
            return Double.compare(b.path("totalScore").asDouble(0), a.path("totalScore").asDouble(0));
        });
        String lastKey = "";
        int lastRank = 0;
        for (int i = 0; i < sorted.size(); i++) {
            JsonNode r = sorted.get(i);
            String key = (r.path("disqualified").asBoolean(false) ? 1 : 0) + "|" + r.path("totalScore").asDouble(0);
            if (!key.equals(lastKey)) {
                lastRank = i + 1;
                lastKey = key;
            }
            if (r instanceof com.fasterxml.jackson.databind.node.ObjectNode on) {
                on.put("rank", lastRank);
            }
        }
    }
}