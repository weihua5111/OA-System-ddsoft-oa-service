package org.flowengine.exam.domain.rule;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 考试生命周期规则（复刻前端 demo/logic/exam-state.ts）。
 * <p>
 * 状态机：draft→published→ongoing→ended→archived；published/ongoing 可 cancelled。
 * 时间推导只作用于 published/ongoing/ended；入场判定状态/时间窗/迟到/次数/资格。
 */
public final class ExamStateRule {

    private ExamStateRule() {
    }

    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            "draft", Set.of("published"),
            "published", Set.of("ongoing", "cancelled"),
            "ongoing", Set.of("ended", "cancelled"),
            "ended", Set.of("archived"),
            "archived", Set.of(),
            "cancelled", Set.of()
    );

    public static boolean canTransition(String from, String to) {
        return TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    private static long parseTime(String iso) {
        if (iso == null || iso.isBlank()) {
            return 0;
        }
        try {
            String s = iso.trim();
            // 带 Z 或时区偏移的 ISO 串按瞬时解析（前端 toISOString 产出 UTC），不能剥掉 Z 当本地时间
            if (s.endsWith("Z") || s.matches(".*[+-]\\d{2}:?\\d{2}$")) {
                return java.time.OffsetDateTime.parse(s).toInstant().toEpochMilli();
            }
            LocalDateTime ldt = LocalDateTime.parse(s, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            return ldt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (Exception e) {
            return 0;
        }
    }

    /** 公开的时间解析（供应用层计算 deadline） */
    public static long parseTimePublic(String iso) {
        return parseTime(iso);
    }

    /** 按当前时间推导展示状态（只自动推进 published/ongoing，ended/archived/cancelled/draft 保持不回退） */
    public static String deriveStatus(JsonNode exam, long now) {
        String status = exam.path("status").asText("draft");
        if (!status.equals("published") && !status.equals("ongoing")) {
            return status;
        }
        long start = parseTime(exam.path("startTime").asText(""));
        long end = parseTime(exam.path("endTime").asText(""));
        if (end > 0 && now >= end) {
            return "ended";
        }
        if (start > 0 && now >= start) {
            return "ongoing";
        }
        // ongoing 不因时间回退到 published
        return status.equals("ongoing") ? "ongoing" : "published";
    }

    /** 发布前校验：返回字段级错误清单 */
    public static List<String> validatePublish(JsonNode exam) {
        java.util.List<String> errors = new java.util.ArrayList<>();
        if (exam.path("paperId").asText("").isEmpty()) {
            errors.add("请选择试卷");
        }
        long start = parseTime(exam.path("startTime").asText(""));
        long end = parseTime(exam.path("endTime").asText(""));
        if (start == 0 || end == 0 || end <= start) {
            errors.add("结束时间必须晚于开始时间");
        }
        if (exam.path("duration").asDouble(0) <= 0) {
            errors.add("作答时长必须大于 0");
        }
        JsonNode scope = exam.path("scope");
        String type = scope.path("type").asText("all");
        if ("candidates".equals(type) && scope.path("candidateIds").isEmpty()) {
            errors.add("参考范围不能为空");
        }
        if ("dept".equals(type) && scope.path("depts").isEmpty()) {
            errors.add("参考范围不能为空");
        }
        return errors;
    }

    /** 入场判定结果 */
    public record EnterCheck(boolean ok, String reason) {
    }

    /**
     * 入场判定。
     *
     * @param exam     考试节点
     * @param attempts 已考次数
     * @param relStatus 参考名单状态
     * @param now      当前时间戳
     */
    public static EnterCheck canEnter(JsonNode exam, int attempts, String relStatus, long now) {
        if ("disqualified".equals(relStatus)) {
            return new EnterCheck(false, "已被取消考试资格");
        }
        if (!"ongoing".equals(deriveStatus(exam, now))) {
            return new EnterCheck(false, "考试不在进行中");
        }
        long start = parseTime(exam.path("startTime").asText(""));
        long end = parseTime(exam.path("endTime").asText(""));
        if (end > 0 && now >= end) {
            return new EnterCheck(false, "考试已结束");
        }
        int maxAttempts = exam.path("maxAttempts").asInt(1);
        if (attempts >= maxAttempts) {
            return new EnterCheck(false, "重考次数已用完");
        }
        int late = exam.path("lateMinutes").asInt(0);
        if (attempts == 0 && start > 0 && now > start + (long) late * 60_000) {
            return new EnterCheck(false, "迟到超过 " + late + " 分钟，禁止入场");
        }
        return new EnterCheck(true, null);
    }
}