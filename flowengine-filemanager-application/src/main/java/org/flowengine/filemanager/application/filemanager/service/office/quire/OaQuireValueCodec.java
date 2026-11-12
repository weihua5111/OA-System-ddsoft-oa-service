package org.flowengine.filemanager.application.filemanager.service.office.quire;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;

/**
 * 20261111-chenweihua：OA 组件类型 ↔ 物理列类型/值口径（B 线 T0-11/T0-12，契约 §4.4.3）。
 *
 * <p>一张表管住三件事，避免解析、发布、写值三条链路各写一份映射后慢慢漂移：</p>
 * <ol>
 *   <li>业务类型 → 物理列类型（喂给 FormTableManagerService 建表）；</li>
 *   <li>业务类型 → 表单域组件类型（写进 fe_frm_field_meta，供表单模式渲染）；</li>
 *   <li>前端值 → JDBC 参数（转换失败返回 null 并 warn，<b>不</b>让整条保存失败）。</li>
 * </ol>
 *
 * <p>列名统一 {@code f_ + 组件ID}，与表单域的 {@code COLUMN_PREFIX} 完全一致 ——
 * 物理表同时被表单模式与报表使用，列命名不能有两套。</p>
 */
@Slf4j
final class OaQuireValueCodec {

    /** 与 FormTableManagerService.COLUMN_PREFIX 一致 */
    private static final String COLUMN_PREFIX = "f_";

    /** 日期：HTML date input 与 quire 的默认格式 */
    private static final DateTimeFormatter DATE_IN = DateTimeFormatter.ofPattern("yyyy-M-d", Locale.ROOT);
    private static final DateTimeFormatter DATE_TIME_SPACE = DateTimeFormatter.ofPattern("yyyy-M-d H:m[:s]", Locale.ROOT);
    private static final DateTimeFormatter DATE_TIME_T = DateTimeFormatter.ofPattern("yyyy-M-d'T'H:m[:s]", Locale.ROOT);
    private static final DateTimeFormatter TIME_HM = DateTimeFormatter.ofPattern("H:m", Locale.ROOT);
    private static final DateTimeFormatter TIME_HMS = DateTimeFormatter.ofPattern("H:m:s", Locale.ROOT);

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private OaQuireValueCodec() {
    }

    /** 物理列名：f_ + 组件 ID */
    static String columnName(String componentId) {
        return COLUMN_PREFIX + componentId;
    }

    /** 表单域组件类型（fe_frm_field_meta.widget_type），P1 的类型先映射到最接近的内置控件 */
    static String widgetType(String type) {
        return switch (type) {
            case "oaTextarea" -> "textarea";
            case "oaSelect" -> "select";
            case "oaRadio" -> "radio";
            case "oaSwitch" -> "switch";
            case "oaDate", "oaCurrentDate" -> "date";
            case "oaTime" -> "time";
            case "oaDateTime", "oaCurrentDateTime" -> "datetime";
            case "oaCheckboxGroup" -> "checkbox";
            case "oaImage", "oaSignature" -> "upload";
            // 自动取值的姓名/部门：只读文本展示
            case "oaUserName", "oaDeptName" -> "input";
            default -> "input";
        };
    }

    /** 物理列类型（PG） */
    static String dbType(String type) {
        return switch (type) {
            case "oaTextarea" -> "TEXT";
            case "oaSwitch" -> "SMALLINT";
            case "oaDate", "oaCurrentDate" -> "DATE";
            case "oaDateTime", "oaCurrentDateTime" -> "TIMESTAMP";
            default -> "VARCHAR";
        };
    }

    /** 物理列长度：TEXT/SMALLINT/DATE/TIMESTAMP 由 DDL 执行器忽略长度 */
    static Integer dbLength(String type) {
        return switch (type) {
            case "oaTime" -> 8;
            case "oaImage", "oaSignature" -> 1024;
            case "oaText", "oaSelect", "oaRadio", "oaCheckboxGroup", "oaTimeRange", "oaDateRange", "oaUserName", "oaDeptName" -> 512;
            default -> null;
        };
    }

    /**
     * 前端值 → 列值。
     *
     * <p>错误口径：类型不匹配只把该列写 NULL 并记 warn，不影响同批其它字段 ——
     * 表单里一个日期格式错，不该让用户已填的其它内容全部保存失败。</p>
     *
     * @param type   业务类型
     * @param raw    前端传的原始值（可能为 null）
     * @param field  组件中文名，仅用于日志
     * @return 可直接 setObject 的值；null 表示清空该列或转换失败
     */
    static Object toColumnValue(String type, Object raw, String field) {
        if (raw == null) {
            return null;
        }
        try {
            Object value = switch (type) {
                case "oaSwitch" -> toSwitch(raw);
                case "oaDate", "oaCurrentDate" -> toDate(raw);
                case "oaDateTime", "oaCurrentDateTime" -> toDateTime(raw);
                case "oaTime" -> toTime(raw);
                // 文本、下拉、多选、区间、图片/签名：统一按文本存；对象/数组值序列化成 JSON 字符串
                default -> toText(raw);
            };
            return enforceLength(type, value, field);
        } catch (RuntimeException e) {
            log.warn("[OaQuireCodec] 字段值转换失败，按 NULL 写入: field={}, type={}, raw={}, reason={}",
                    field, type, abbreviate(raw), e.getMessage());
            return null;
        }
    }

    /**
     * 物理列是 VARCHAR(n) 时挡住超长值。
     *
     * <p>不做截断：截断后的文本/JSON 是「看起来有值但内容残缺」的脏数据，
     * 比 NULL 更难排查；而超长直接抛会让整批保存回滚（一个字段毁掉整张表单）。
     * 因此按契约「转换失败 → NULL + warn」处理，由前端 maxLength 与日志负责提示。</p>
     */
    private static Object enforceLength(String type, Object value, String field) {
        if (!(value instanceof String text)) {
            return value;
        }
        Integer max = dbLength(type);
        if (max == null || text.length() <= max) {
            return text;
        }
        log.warn("[OaQuireCodec] 字段值超出列长度，按 NULL 写入: field={}, type={}, length={}, max={}",
                field, type, text.length(), max);
        return null;
    }

    // ==================== 各类型转换 ====================

    private static Short toSwitch(Object raw) {
        if (raw instanceof Boolean b) {
            return (short) (b ? 1 : 0);
        }
        if (raw instanceof Number n) {
            return (short) (n.intValue() != 0 ? 1 : 0);
        }
        String s = String.valueOf(raw).trim();
        if ("1".equals(s) || "true".equalsIgnoreCase(s) || "yes".equalsIgnoreCase(s)
                || "on".equalsIgnoreCase(s) || "☑".equals(s)) {
            return (short) 1;
        }
        if (s.isEmpty() || "0".equals(s) || "false".equalsIgnoreCase(s) || "no".equalsIgnoreCase(s)
                || "off".equalsIgnoreCase(s) || "☐".equals(s)) {
            return (short) 0;
        }
        throw new IllegalArgumentException("不是布尔值: " + s);
    }

    private static LocalDate toDate(Object raw) {
        String s = text(raw).trim().replace('/', '-');
        // 兼容 "2026-11-11T00:00:00" / "2026-11-11 00:00:00" 这类带时间的日期值
        int space = s.indexOf(' ');
        if (space > 0) {
            s = s.substring(0, space);
        }
        if (s.length() > 10 && s.charAt(10) == 'T') {
            s = s.substring(0, 10);
        }
        return LocalDate.parse(s, DATE_IN);
    }

    private static LocalDateTime toDateTime(Object raw) {
        String s = text(raw).trim();
        if (s.isEmpty()) {
            return null;
        }
        // 带时区的先归一到本地时间，避免同一时刻在不同时区落成两个值
        if (s.endsWith("Z") || s.matches(".*[+-]\\d{2}:?\\d{2}$")) {
            try {
                return OffsetDateTime.parse(s).toLocalDateTime();
            } catch (DateTimeParseException ignored) {
                // 落到下面按本地时间格式再试
            }
        }
        // 只给日期时按当天 0 点存，前端 oaDateTime 允许只选日期
        try {
            return LocalDate.parse(s, DATE_IN).atStartOfDay();
        } catch (DateTimeParseException ignored) {
            // 继续按日期时间格式解析
        }
        for (DateTimeFormatter formatter : new DateTimeFormatter[]{DATE_TIME_T, DATE_TIME_SPACE}) {
            try {
                return LocalDateTime.parse(s, formatter);
            } catch (DateTimeParseException ignored) {
                // 换下一种格式
            }
        }
        throw new IllegalArgumentException("不是合法日期时间: " + s);
    }

    private static String toTime(Object raw) {
        String s = text(raw).trim();
        // 物理列是 VARCHAR(8)，"HH:mm" / "HH:mm:ss" 都放得下；更长的视为脏值
        try {
            return LocalTime.parse(s, s.length() > 5 ? TIME_HMS : TIME_HM).toString();
        } catch (DateTimeParseException e) {
            if (s.length() <= 8) {
                // 无法识别的短文本原样存（例如 "上午"），报表端自行解释
                return s;
            }
            throw new IllegalArgumentException("不是合法时间: " + s);
        }
    }

    private static String toText(Object raw) {
        if (raw instanceof String s) {
            return s;
        }
        if (raw instanceof Boolean || raw instanceof Number) {
            return String.valueOf(raw);
        }
        if (raw instanceof Map || raw instanceof Collection) {
            try {
                return MAPPER.writeValueAsString(raw);
            } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                // 上层 toColumnValue 会按「转换失败写 NULL」处理
                throw new IllegalArgumentException("集合值序列化失败: " + e.getOriginalMessage(), e);
            }
        }
        return String.valueOf(raw);
    }

    /** 取字符串形式（数字/布尔按字面值），供各类型转换入口复用 */
    private static String text(Object raw) {
        return raw instanceof String s ? s : String.valueOf(raw);
    }

    private static String abbreviate(Object raw) {
        String s = String.valueOf(raw);
        return s.length() <= 120 ? s : s.substring(0, 120) + "...";
    }
}
