package org.flowengine.workai.infrastructure.capability.handlers;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

/** OA 工具公共解析与输出辅助：统一做长度、数字、时间与条数校验。 */
final class OaCapabilitySupport {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter SPACE_SECONDS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter SPACE_MINUTES = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private OaCapabilitySupport() {
    }

    static String str(Map<String, Object> args, String key, boolean required, int max) {
        Object v = args == null ? null : args.get(key);
        String s = v == null ? "" : String.valueOf(v).trim();
        if (required && s.isEmpty()) {
            throw new IllegalArgumentException(key + " 不能为空");
        }
        if (s.length() > max) {
            throw new IllegalArgumentException(key + " 长度不能超过 " + max);
        }
        return s;
    }

    static Long longArg(Map<String, Object> args, String key, boolean required) {
        String s = str(args, key, required, 20);
        if (s.isEmpty()) {
            return null;
        }
        if (!s.matches("\\d{1,20}")) {
            throw new IllegalArgumentException(key + " 必须是数字 ID");
        }
        return Long.parseLong(s);
    }

    static int intArg(Map<String, Object> args, String key, int def, int min, int max) {
        Object v = args == null ? null : args.get(key);
        int n = def;
        if (v instanceof Number num) {
            n = num.intValue();
        } else if (v != null && String.valueOf(v).trim().matches("-?\\d+")) {
            n = Integer.parseInt(String.valueOf(v).trim());
        }
        return Math.max(min, Math.min(max, n));
    }

    static int limit(Map<String, Object> args, int def) {
        return intArg(args, "limit", def, 1, 30);
    }

    static double numArg(Map<String, Object> args, String key, double def) {
        Object v = args == null ? null : args.get(key);
        if (v == null || String.valueOf(v).trim().isEmpty()) {
            return def;
        }
        double n;
        try {
            n = v instanceof Number num ? num.doubleValue() : Double.parseDouble(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " 必须是数字");
        }
        if (n < 0 || n > 1_000_000_000_000d) {
            throw new IllegalArgumentException(key + " 超出合理范围");
        }
        return n;
    }

    static String cut(String s, int max) {
        if (s == null || s.length() <= max) {
            return s;
        }
        return s.substring(0, max) + "…";
    }

    static LocalDateTime dateTime(Map<String, Object> args, String key, boolean required) {
        String s = str(args, key, required, 32);
        if (s.isEmpty()) {
            return null;
        }
        for (DateTimeFormatter f : List.of(DateTimeFormatter.ISO_LOCAL_DATE_TIME, SPACE_SECONDS, SPACE_MINUTES)) {
            try {
                return LocalDateTime.parse(s, f);
            } catch (DateTimeParseException ignore) {
                // 尝试下一个格式
            }
        }
        throw new IllegalArgumentException(key + " 时间格式应为 yyyy-MM-dd HH:mm 或 yyyy-MM-dd HH:mm:ss");
    }

    static LocalDate date(Map<String, Object> args, String key, boolean required) {
        String s = str(args, key, required, 20);
        if (s.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(s);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(key + " 日期格式应为 yyyy-MM-dd");
        }
    }

    static LocalTime time(Map<String, Object> args, String key, boolean required) {
        String s = str(args, key, required, 8);
        if (s.isEmpty()) {
            return null;
        }
        try {
            return LocalTime.parse(s);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(key + " 时间格式应为 HH:mm 或 HH:mm:ss");
        }
    }

    static String fmt(LocalDateTime t) {
        return t == null ? null : FMT.format(t);
    }

    static String fmtTimestamp(Object v) {
        if (v instanceof LocalDateTime t) {
            return fmt(t);
        }
        if (v instanceof java.sql.Timestamp ts) {
            return fmt(ts.toLocalDateTime());
        }
        return v == null ? null : String.valueOf(v);
    }

    static Map<String, Object> result(String listKey, List<Map<String, Object>> items) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("count", items.size());
        out.put(listKey, new ArrayList<>(items));
        return out;
    }

    static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return m;
    }

    static MapSqlParameterSource params(CapabilityContext ctx) {
        return new MapSqlParameterSource("t", ctx.tenantId()).addValue("uid", ctx.userId())
                .addValue("uidText", ctx.userId() == null ? null : String.valueOf(ctx.userId()))
                .addValue("admin", ctx.admin());
    }

    static String objStr(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    /**
     * 协同任务领域 9 态编码 → 状态名。
     *
     * <p>与 {@code org.flowengine.oaproject.task.common.constant.OaTaskStatus} 保持一致；
     * 权威口径见 {@code spec/mapping/task-status.json}。workai 不依赖任务领域模块，故此处镜像一份，
     * 领域枚举变更时必须同步（并在门禁补一致性校验）。
     */
    static String taskStatusName(Object status) {
        if (status == null) {
            return null;
        }
        int code;
        if (status instanceof Number num) {
            code = num.intValue();
        } else {
            try {
                code = Integer.parseInt(String.valueOf(status).trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return switch (code) {
            case 1 -> "草稿";
            case 2 -> "待开始";
            case 3 -> "进行中";
            case 4 -> "待提交";
            case 5 -> "待验收";
            case 6 -> "已完成";
            case 7 -> "已暂停";
            case 8 -> "已取消";
            case 9 -> "已结束";
            default -> "未知";
        };
    }

    static String userId(CapabilityContext ctx) {
        if (ctx.userId() == null) {
            throw new IllegalArgumentException("缺少当前员工身份");
        }
        return String.valueOf(ctx.userId());
    }

    static String userName(org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate jdbc,
                           CapabilityContext ctx) {
        List<String> names = jdbc.query("SELECT COALESCE(NULLIF(nick_name, ''), user_name) AS name FROM sys_user "
                        + "WHERE user_id = :uid AND del_flag = '0' AND tenant_id = :t",
                params(ctx), (rs, i) -> rs.getString("name"));
        return names.isEmpty() ? userId(ctx) : names.get(0);
    }
}