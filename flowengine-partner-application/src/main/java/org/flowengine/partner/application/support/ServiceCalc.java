package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.FePartnerServiceTicket;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Map;

/**
 * 服务工单 SLA 纯计算（契约 05 卷 §5.4：SLA 时限由后端算，前端只展示 sla）。
 * 20261116-chenweihua：阈值与时限唯一来源 demo/service.ts（SLA_RESPONSE_HOURS /
 * SLA_RESOLVE_HOURS / LOW_SCORE_MAX / SATISFACTION_TARGET / KB_HOT_USAGE），逐字搬运。
 *
 * <p>口径（demo 派生函数逐字）：
 * <ul>
 *   <li>responseDue = createdAt + 响应时限；resolveDue = createdAt + 解决时限；</li>
 *   <li>响应超时 = 尚未受理且已过响应截止（历史已受理的不追溯）；</li>
 *   <li>解决超时 = 未解决/未关闭且已过解决截止（待伙伴反馈不豁免、不暂停计时）；</li>
 *   <li>历史解决超时 = 已解决但解决时刻晚于截止（留痕用于 SLA 达成率统计，不抹除）；</li>
 *   <li>剩余小时 = Math.round((截止 − 终点)/1h)，终点取动作时刻（已受理/已解决）或当前，
 *       负数=已超时，历史超时同样留痕。</li>
 * </ul>
 *
 * <p><b>sla 三态裁决（§5.13）</b>：契约/demo 只定义超时布尔，未定义 due 窗口。
 * 后端裁决：resolved/closed → normal；任一超时 → overdue；未超时且
 * 「未受理时响应剩余 ≤ 响应窗口 25%」或「解决剩余 ≤ 解决窗口 25%」→ due；否则 normal。
 * 比例窗口是对 workflow 域「临期=剩余不足 1 天」的小时制推广（固定天数无法覆盖 2h–336h 跨度）。
 *
 * <p>纯函数、无状态、不依赖 Spring；时间戳解析失败按 null 兜底（派生计算不抛错，
 * 入参形状校验在应用层 create/action）。
 */
public final class ServiceCalc {

    /** 响应时限（小时）：受理动作停止响应计时 */
    public static final Map<String, Integer> SLA_RESPONSE_HOURS = Map.of(
            "urgent", 2, "high", 8, "medium", 24, "low", 48);

    /** 解决时限（小时）：给出解决方案停止解决计时 */
    public static final Map<String, Integer> SLA_RESOLVE_HOURS = Map.of(
            "urgent", 24, "high", 72, "medium", 168, "low", 336);

    /** 低分阈值：≤ 该分必须填写回访原因 */
    public static final int LOW_SCORE_MAX = 3;

    /** 满意度目标（5 分制）：低于目标的回访进入改进清单 */
    public static final double SATISFACTION_TARGET = 4.5;

    /** 高频知识阈值：被引用 ≥ 该次数的条目应优先复核维护 */
    public static final int KB_HOT_USAGE = 3;

    /** 临期窗口比例：剩余 ≤ 对应时限窗口 × 该比例即 due（§5.13 裁决） */
    public static final double SLA_DUE_SOON_RATIO = 0.25;

    public static final String SLA_NORMAL = "normal";
    public static final String SLA_DUE = "due";
    public static final String SLA_OVERDUE = "overdue";

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final double MILLIS_PER_HOUR = 3600000.0;

    private ServiceCalc() {
    }

    /** 解析分钟精度时间戳；空/非法按 null 兜底（派生计算防御，不抛错） */
    public static LocalDateTime parseMinute(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim(), MINUTE);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** 格式化分钟精度时间戳；null → null */
    public static String formatMinute(LocalDateTime value) {
        return value == null ? null : value.format(MINUTE);
    }

    /** 响应截止时刻 = createdAt + 响应时限；createdAt/优先级非法 → null */
    public static LocalDateTime responseDue(FePartnerServiceTicket t) {
        return dueOf(t, SLA_RESPONSE_HOURS);
    }

    /** 解决截止时刻 = createdAt + 解决时限；createdAt/优先级非法 → null */
    public static LocalDateTime resolveDue(FePartnerServiceTicket t) {
        return dueOf(t, SLA_RESOLVE_HOURS);
    }

    /** 响应超时：尚未受理且已过响应截止（历史已受理的不追溯） */
    public static boolean isResponseOverdue(FePartnerServiceTicket t, LocalDateTime now) {
        if (parseMinute(t.getRespondedAt()) != null) {
            return false;
        }
        LocalDateTime due = responseDue(t);
        return due != null && now.isAfter(due);
    }

    /** 解决超时：未解决/未关闭且已过解决截止（待伙伴反馈不豁免） */
    public static boolean isResolveOverdue(FePartnerServiceTicket t, LocalDateTime now) {
        if (isTerminal(t.getStatus())) {
            return false;
        }
        LocalDateTime due = resolveDue(t);
        return due != null && now.isAfter(due);
    }

    /** 历史解决超时：已解决但解决时刻晚于截止（留痕用于 SLA 达成率统计） */
    public static boolean wasResolveOverdue(FePartnerServiceTicket t) {
        LocalDateTime resolvedAt = parseMinute(t.getResolvedAt());
        LocalDateTime due = resolveDue(t);
        return resolvedAt != null && due != null && resolvedAt.isAfter(due);
    }

    /** 距响应截止剩余小时（负数=已超时）；已受理返回受理时点剩余，历史超时同样留痕 */
    public static long responseRemainHours(FePartnerServiceTicket t, LocalDateTime now) {
        LocalDateTime due = responseDue(t);
        if (due == null) {
            return 0L;
        }
        LocalDateTime respondedAt = parseMinute(t.getRespondedAt());
        LocalDateTime end = respondedAt != null ? respondedAt : now;
        return Math.round(Duration.between(end, due).toMillis() / MILLIS_PER_HOUR);
    }

    /** 距解决截止剩余小时（负数=已超时）；已解决返回解决时点剩余 */
    public static long resolveRemainHours(FePartnerServiceTicket t, LocalDateTime now) {
        LocalDateTime due = resolveDue(t);
        if (due == null) {
            return 0L;
        }
        LocalDateTime resolvedAt = parseMinute(t.getResolvedAt());
        LocalDateTime end = resolvedAt != null ? resolvedAt : now;
        return Math.round(Duration.between(end, due).toMillis() / MILLIS_PER_HOUR);
    }

    /**
     * SLA 三态（§5.13 裁决）：终态 normal；任一超时 overdue；
     * 未超时且响应/解决剩余 ≤ 对应窗口 25% → due；否则 normal。
     */
    public static String sla(FePartnerServiceTicket t, LocalDateTime now) {
        if (isTerminal(t.getStatus())) {
            return SLA_NORMAL;
        }
        if (isResponseOverdue(t, now) || isResolveOverdue(t, now)) {
            return SLA_OVERDUE;
        }
        if (parseMinute(t.getRespondedAt()) == null && dueSoon(now, responseDue(t), SLA_RESPONSE_HOURS.get(t.getPriority()))) {
            return SLA_DUE;
        }
        if (dueSoon(now, resolveDue(t), SLA_RESOLVE_HOURS.get(t.getPriority()))) {
            return SLA_DUE;
        }
        return SLA_NORMAL;
    }

    /** 是否终态（已解决/已关闭）：解决计时停止，sla 归 normal */
    public static boolean isTerminal(String status) {
        return "resolved".equals(status) || "closed".equals(status);
    }

    /** 是否活跃态（待受理/处理中/待伙伴反馈） */
    public static boolean isOpenStatus(String status) {
        return "open".equals(status) || "processing".equals(status) || "pending".equals(status);
    }

    private static LocalDateTime dueOf(FePartnerServiceTicket t, Map<String, Integer> hoursMap) {
        LocalDateTime createdAt = parseMinute(t.getCreatedAt());
        Integer hours = hoursMap.get(t.getPriority());
        if (createdAt == null || hours == null) {
            return null;
        }
        return createdAt.plusHours(hours);
    }

    /** 临期判定：剩余分钟 ≤ 窗口分钟 × 25%（截止非法或窗口未知 → false） */
    private static boolean dueSoon(LocalDateTime now, LocalDateTime due, Integer windowHours) {
        if (due == null || windowHours == null) {
            return false;
        }
        long remainMinutes = Duration.between(now, due).toMinutes();
        return remainMinutes <= windowHours * 60L * SLA_DUE_SOON_RATIO;
    }
}