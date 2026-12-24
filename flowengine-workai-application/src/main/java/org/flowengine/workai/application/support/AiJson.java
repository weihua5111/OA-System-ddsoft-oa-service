package org.flowengine.workai.application.support;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/** 应用层 JSON 与请求体取值工具：接口层用 Map 接收，这里集中做宽松转换。 */
public final class AiJson {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() { };
    private static final TypeReference<List<Object>> LIST = new TypeReference<>() { };

    private AiJson() {
    }

    public static String toJson(Object value) {
        if (value == null) {
            return "{}";
        }
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }

    public static Map<String, Object> map(String json) {
        if (json == null || json.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            return MAPPER.readValue(json, MAP);
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    public static List<Object> list(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return MAPPER.readValue(json, LIST);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public static List<String> strList(String json) {
        List<String> out = new ArrayList<>();
        for (Object o : list(json)) {
            if (o != null) {
                out.add(String.valueOf(o));
            }
        }
        return out;
    }

    public static List<Long> longList(String json) {
        List<Long> out = new ArrayList<>();
        for (Object o : list(json)) {
            Long v = toLong(o);
            if (v != null) {
                out.add(v);
            }
        }
        return out;
    }

    public static List<String> asStrList(Object raw) {
        List<String> out = new ArrayList<>();
        if (raw instanceof List<?> l) {
            for (Object o : l) {
                if (o != null && !String.valueOf(o).isBlank()) {
                    out.add(String.valueOf(o));
                }
            }
        }
        return out;
    }

    public static List<Long> asLongList(Object raw) {
        List<Long> out = new ArrayList<>();
        if (raw instanceof List<?> l) {
            for (Object o : l) {
                Long v = toLong(o);
                if (v != null) {
                    out.add(v);
                }
            }
        }
        return out;
    }

    public static String str(Map<String, Object> m, String key, String def) {
        Object v = m == null ? null : m.get(key);
        return v == null ? def : String.valueOf(v);
    }

    public static String trimStr(Map<String, Object> m, String key) {
        String s = str(m, key, "");
        return s.trim();
    }

    public static Long longVal(Map<String, Object> m, String key) {
        return m == null ? null : toLong(m.get(key));
    }

    public static long longVal(Map<String, Object> m, String key, long def) {
        Long v = longVal(m, key);
        return v == null ? def : v;
    }

    public static int intVal(Map<String, Object> m, String key, int def) {
        Long v = longVal(m, key);
        return v == null ? def : v.intValue();
    }

    public static boolean boolVal(Map<String, Object> m, String key, boolean def) {
        Object v = m == null ? null : m.get(key);
        if (v == null) {
            return def;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        String s = String.valueOf(v).trim();
        return "true".equalsIgnoreCase(s) || "1".equals(s);
    }

    public static BigDecimal decimal(Map<String, Object> m, String key, BigDecimal def) {
        Object v = m == null ? null : m.get(key);
        if (v == null || String.valueOf(v).isBlank()) {
            return def;
        }
        try {
            return new BigDecimal(String.valueOf(v).trim());
        } catch (Exception e) {
            return def;
        }
    }

    private static Long toLong(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        String s = String.valueOf(v).trim();
        if (s.isEmpty() || "null".equals(s)) {
            return null;
        }
        try {
            return Long.parseLong(s);
        } catch (Exception e) {
            return null;
        }
    }
}