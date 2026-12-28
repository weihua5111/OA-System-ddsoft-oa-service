package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.common.web.utils.ServletUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Studio REST 兼容入口委派 Action Gateway 的公共支持。
 * <p>
 * 20261227-chenweihua：不改变任何既有 Controller 方法签名，幂等键与 HITL 确认码统一从请求头
 * {@code X-Request-Key} / {@code X-Confirm-Code}（或同名查询参数）读取；结果按第一批切片
 * （StudioAiController）口径投影：未确认/拒绝一律如实返回失败并带回确认回执，绝不伪造成功。
 */
final class StudioRestActionSupport {

    static final String REQUEST_KEY_HEADER = "X-Request-Key";
    static final String CONFIRM_CODE_HEADER = "X-Confirm-Code";

    private StudioRestActionSupport() {
    }

    /** REST 幂等键：请求头 X-Request-Key 优先，其次查询参数 requestKey；都无则返回 null 由适配器生成。 */
    static String requestKey() {
        return resolve(REQUEST_KEY_HEADER, "requestKey");
    }

    /** REST HITL 确认码：请求头 X-Confirm-Code 优先，其次查询参数 confirmCode。 */
    static String confirmCode() {
        return resolve(CONFIRM_CODE_HEADER, "confirmCode");
    }

    private static String resolve(String header, String parameter) {
        String value = ServletUtils.getHeader(header);
        if (value == null || value.isBlank()) {
            value = ServletUtils.getParameter(parameter);
        }
        return value == null || value.isBlank() ? null : value.trim();
    }

    static boolean isSuccess(Map<String, Object> outcome) {
        return outcome != null && "SUCCESS".equals(String.valueOf(outcome.get("status")));
    }

    /** 失败响应：未确认（PENDING_CONFIRMATION）/拒绝/异常一律 R.fail，并把网关回执放在 data 供确认流程使用。 */
    @SuppressWarnings("unchecked")
    static <T> R<T> fail(Map<String, Object> outcome) {
        R<T> result = R.fail(failureMessage(outcome));
        if (outcome != null) {
            result.setData((T) outcome);
        }
        return result;
    }

    static String failureMessage(Map<String, Object> outcome) {
        if (outcome == null) {
            return "Action 网关无返回结果";
        }
        String status = outcome.get("status") == null ? "" : String.valueOf(outcome.get("status"));
        if ("PENDING_CONFIRMATION".equals(status)) {
            return "需要人工确认后执行（确认单 " + outcome.get("hitlId") + "）";
        }
        Object message = outcome.get("message");
        return message == null ? "操作未完成：" + status : String.valueOf(message);
    }

    /** 网关 result 字段的浅拷贝（不回写原回执）。 */
    static Map<String, Object> result(Map<String, Object> outcome) {
        Map<String, Object> copy = new LinkedHashMap<>();
        if (outcome != null && outcome.get("result") instanceof Map<?, ?> raw) {
            raw.forEach((k, v) -> copy.put(String.valueOf(k), v));
        }
        return copy;
    }

    static void putIfNotNull(Map<String, Object> args, String key, Object value) {
        if (value != null) {
            args.put(key, value);
        }
    }

    static String text(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    static String text(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value == null ? null : String.valueOf(value);
    }

    static Long longValue(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number number) {
            return number.longValue();
        }
        String text = String.valueOf(raw).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Integer integerValue(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number number) {
            return number.intValue();
        }
        String text = String.valueOf(raw).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> mapList(Object raw) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    Map<String, Object> copy = new LinkedHashMap<>();
                    map.forEach((k, v) -> copy.put(String.valueOf(k), v));
                    out.add(copy);
                }
            }
        }
        return out;
    }

    static List<String> stringList(List<Long> ids) {
        List<String> out = new ArrayList<>(ids.size());
        for (Long id : ids) {
            out.add(String.valueOf(id));
        }
        return out;
    }

    /** 网关回执时间格式为 yyyy-MM-dd HH:mm（分钟精度），解析失败返回 null。 */
    private static final DateTimeFormatter GATEWAY_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    static LocalDateTime dateTime(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(raw.trim(), GATEWAY_TIME);
        } catch (Exception e) {
            return null;
        }
    }
}
