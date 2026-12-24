package org.flowengine.workai.application.service;

import java.net.InetAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.domain.service.AiRules;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 工作流扩展节点的纯函数工具：变量取值、列表归一化、字段抽取与 URL 安全校验。
 * 20261228-chenweihua
 */
final class AiWorkflowOps {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Pattern TEMPLATE = Pattern.compile("\\{\\{\\s*([\\w.$\\[\\]-]+)\\s*}}");
    private static final Pattern KV = Pattern.compile("(?m)^\\s*([\\w\\-\\u4e00-\\u9fa5]{1,40})\\s*[:：=]\\s*(.+?)\\s*$");

    private AiWorkflowOps() {
    }

    /** 取变量值：支持 {{var}} 模板、纯变量名与 a.b[0].c 路径；无效时返回空串。 */
    static String value(String expr, String input, Map<String, Object> vars) {
        String e = expr == null ? "" : expr.trim();
        if (e.isEmpty()) {
            return input == null ? "" : input;
        }
        if (e.startsWith("{{") && e.endsWith("}}") && e.indexOf("{{", 1) < 0) {
            e = e.substring(2, e.length() - 2).trim();
        }
        if (e.contains("{{")) {
            return AiRules.renderTemplate(e, input == null ? "" : input, vars);
        }
        if ("input".equals(e)) {
            return input == null ? "" : input;
        }
        Object v = resolve(e, input, vars);
        if (v == null) {
            return vars.containsKey(e) ? String.valueOf(vars.get(e)) : "";
        }
        return v instanceof String s ? s : AiJson.toJson(v);
    }

    /**
     * 条件操作数：模板、input 引用与已有变量按变量求值；普通文本按字面量处理，避免右侧常量被当成未知变量丢空。
     */
    static String operand(String expr, String input, Map<String, Object> vars, boolean blankAsInput) {
        String e = expr == null ? "" : expr.trim();
        if (e.isEmpty()) {
            return blankAsInput ? (input == null ? "" : input) : "";
        }
        if (e.contains("{{")) {
            return value(e, input, vars);
        }
        if ((e.startsWith("\"") && e.endsWith("\"") && e.length() >= 2)
                || (e.startsWith("'") && e.endsWith("'") && e.length() >= 2)) {
            return e.substring(1, e.length() - 1);
        }
        String root = e.split("[.\\[]", 2)[0];
        if ("input".equals(root) || vars.containsKey(root)) {
            return value(e, input, vars);
        }
        return e;
    }

    static Object raw(String expr, String input, Map<String, Object> vars) {
        String e = expr == null ? "" : expr.trim();
        if (e.isEmpty() || "input".equals(e)) {
            return input == null ? "" : input;
        }
        if (e.startsWith("{{") && e.endsWith("}}") && e.indexOf("{{", 1) < 0) {
            e = e.substring(2, e.length() - 2).trim();
        }
        Object v = resolve(e, input, vars);
        if (v == null && vars.containsKey(e)) {
            return vars.get(e);
        }
        return v == null ? "" : v;
    }

    private static Object resolve(String path, String input, Map<String, Object> vars) {
        String[] parts = path.replaceAll("\\[(\\d+)]", ".$1").split("\\.");
        Object cur = "input".equals(parts[0]) ? input : vars.get(parts[0]);
        if (cur == null && parts.length == 1) {
            return null;
        }
        for (int i = 1; i < parts.length; i++) {
            if (cur == null) {
                return null;
            }
            cur = step(cur, parts[i]);
        }
        if (cur instanceof String s) {
            String t = s.trim();
            if ((t.startsWith("{") && t.endsWith("}")) || (t.startsWith("[") && t.endsWith("]"))) {
                try {
                    return MAPPER.readTree(t);
                } catch (Exception ignore) {
                    // 普通字符串
                }
            }
        }
        return cur;
    }

    private static Object step(Object cur, String key) {
        if (cur instanceof JsonNode node) {
            return node.path(key).isMissingNode() ? null : node.path(key);
        }
        if (cur instanceof Map<?, ?> map) {
            return map.get(key);
        }
        if (cur instanceof List<?> list && key.matches("\\d+")) {
            int idx = Integer.parseInt(key);
            return idx >= 0 && idx < list.size() ? list.get(idx) : null;
        }
        if (cur instanceof String s) {
            try {
                return step(MAPPER.readTree(s), key);
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    /** 将表达式值转成列表：JSON 数组、Jackson 数组、逗号/换行分隔字符串或单值。 */
    static List<Object> asList(Object v) {
        List<Object> out = new ArrayList<>();
        if (v == null) {
            return out;
        }
        if (v instanceof JsonNode n) {
            if (n.isArray()) {
                n.forEach(item -> out.add(toJava(item)));
            } else if (!n.isNull() && !n.isMissingNode()) {
                out.add(toJava(n));
            }
            return out;
        }
        if (v instanceof List<?> list) {
            out.addAll(list);
            return out;
        }
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) {
            return out;
        }
        if (s.startsWith("[")) {
            try {
                return asList(MAPPER.readTree(s));
            } catch (Exception ignore) {
                // 按文本切分
            }
        }
        for (String part : s.split("[,\\n，]")) {
            String t = part.trim();
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return out;
    }

    static Object toJava(JsonNode n) {
        if (n == null || n.isNull() || n.isMissingNode()) {
            return null;
        }
        if (n.isTextual()) {
            return n.asText();
        }
        if (n.isIntegralNumber()) {
            return n.asLong();
        }
        if (n.isFloatingPointNumber()) {
            return n.asDouble();
        }
        if (n.isBoolean()) {
            return n.asBoolean();
        }
        try {
            return MAPPER.convertValue(n, Object.class);
        } catch (Exception e) {
            return n.asText();
        }
    }

    static String field(Object row, String field) {
        if (row == null || field == null || field.isBlank()) {
            return row == null ? "" : String.valueOf(row);
        }
        Object v = row;
        if (v instanceof String s) {
            try {
                v = MAPPER.readTree(s);
            } catch (Exception ignore) {
                return "";
            }
        }
        for (String key : field.split("\\.")) {
            v = step(v, key);
            if (v == null) {
                return "";
            }
        }
        return v instanceof JsonNode n ? n.asText("") : String.valueOf(v);
    }

    /** 从文本中抽取字段：JSON / key:value / 自定义正则（每行 name=regex）。 */
    static Map<String, Object> extract(String text, String mode, String fieldsText) {
        String src = text == null ? "" : text;
        Map<String, Object> out = new LinkedHashMap<>();
        String m = mode == null ? "" : mode.trim().toLowerCase();
        String fields = fieldsText == null ? "" : fieldsText.trim();
        if (("json".equals(m) || m.isEmpty()) && src.trim().startsWith("{")) {
            try {
                JsonNode node = MAPPER.readTree(src.trim());
                if (node.isObject()) {
                    node.properties().forEach(e -> out.put(e.getKey(), toJava(e.getValue())));
                }
            } catch (Exception ignore) {
                // 继续尝试 KV
            }
        }
        if (!"regex".equals(m) && out.isEmpty()) {
            Matcher kv = KV.matcher(src);
            while (kv.find()) {
                out.putIfAbsent(kv.group(1), kv.group(2).trim());
            }
        }
        if (!fields.isEmpty()) {
            for (String line : fields.split("\\n")) {
                int idx = line.indexOf('=');
                if (idx <= 0) {
                    continue;
                }
                String name = line.substring(0, idx).trim();
                String regex = line.substring(idx + 1).trim();
                if (name.isEmpty() || regex.isEmpty()) {
                    continue;
                }
                try {
                    Matcher matcher = Pattern.compile(regex).matcher(src);
                    if (matcher.find()) {
                        out.put(name, matcher.groupCount() >= 1 ? matcher.group(1) : matcher.group(0));
                    }
                } catch (Exception e) {
                    throw new IllegalArgumentException("字段 " + name + " 的正则无效：" + e.getMessage());
                }
            }
        }
        return out;
    }

    static String decodeDataUri(String s) {
        String v = s == null ? "" : s.trim();
        int comma = v.indexOf(',');
        if (v.startsWith("data:") && comma > 0 && v.substring(0, comma).contains(";base64")) {
            try {
                return new String(Base64.getDecoder().decode(v.substring(comma + 1)), StandardCharsets.UTF_8);
            } catch (Exception e) {
                throw new IllegalArgumentException("文件 Base64 内容解码失败");
            }
        }
        return v;
    }

    static String dataUri(String mime, String content) {
        return "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(
                (content == null ? "" : content).getBytes(StandardCharsets.UTF_8));
    }

    /** 拒绝访问内网/回环/链路本地/元数据地址，HTTP/MCP 节点仅允许公网 http(s)。 */
    static URI safeHttpUri(String url) {
        String u = url == null ? "" : url.trim();
        if (u.isEmpty()) {
            throw new IllegalArgumentException("请求地址不能为空");
        }
        URI uri;
        try {
            uri = URI.create(u);
        } catch (Exception e) {
            throw new IllegalArgumentException("请求地址格式不合法");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        String host = uri.getHost();
        if (!("http".equals(scheme) || "https".equals(scheme)) || host == null || host.isBlank()) {
            throw new IllegalArgumentException("仅支持 http/https 公网地址");
        }
        if (host.equalsIgnoreCase("localhost") || host.endsWith(".local") || host.contains("metadata")) {
            throw new IllegalArgumentException("禁止访问内网或元数据地址");
        }
        try {
            for (InetAddress addr : InetAddress.getAllByName(host)) {
                if (addr.isAnyLocalAddress() || addr.isLoopbackAddress() || addr.isLinkLocalAddress()
                        || addr.isSiteLocalAddress() || addr.isMulticastAddress()) {
                    throw new IllegalArgumentException("禁止访问内网或保留地址：" + host);
                }
                byte[] raw = addr.getAddress();
                int first = raw[0] & 0xff;
                int second = raw.length > 1 ? raw[1] & 0xff : 0;
                if (first == 100 && second >= 64 && second <= 127) {
                    throw new IllegalArgumentException("禁止访问运营商内网地址：" + host);
                }
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("无法解析请求主机：" + host);
        }
        return uri;
    }

    static String templateOrValue(String tpl, String input, Map<String, Object> vars) {
        String t = tpl == null ? "" : tpl;
        if (t.contains("{{")) {
            return AiRules.renderTemplate(t, input == null ? "" : input, vars);
        }
        return t;
    }

    static boolean hasTemplate(String s) {
        return s != null && TEMPLATE.matcher(s).find();
    }

    /** 解析每行 key=value 或 key:value 映射；值支持模板变量。 */
    static Map<String, Object> pairs(String raw, String input, Map<String, Object> vars) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) {
            return out;
        }
        for (String line : raw.split("\\n")) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#")) {
                continue;
            }
            int idx = t.indexOf('=');
            if (idx <= 0) {
                idx = t.indexOf(':');
            }
            if (idx <= 0) {
                continue;
            }
            String key = t.substring(0, idx).trim();
            String val = t.substring(idx + 1).trim();
            if (!key.isEmpty()) {
                out.put(key, val.contains("{{") ? AiRules.renderTemplate(val, input, vars) : val);
            }
        }
        return out;
    }

    /** 将文本中的第一个 JSON 对象/数组解析出来；解析失败返回 null。 */
    static JsonNode firstJson(String text) {
        String s = text == null ? "" : text.trim();
        if (s.isEmpty()) {
            return null;
        }
        int obj = s.indexOf('{');
        int arr = s.indexOf('[');
        int start = obj < 0 ? arr : arr < 0 ? obj : Math.min(obj, arr);
        if (start < 0) {
            return null;
        }
        char open = s.charAt(start);
        char close = open == '{' ? '}' : ']';
        int end = s.lastIndexOf(close);
        if (end <= start) {
            return null;
        }
        try {
            return MAPPER.readTree(s.substring(start, end + 1));
        } catch (Exception e) {
            return null;
        }
    }

    /** 读取 JSON 数组中的对象字段；非对象返回 null。 */
    static JsonNode arrayObject(JsonNode arr, int index) {
        if (arr == null || !arr.isArray() || index < 0 || index >= arr.size()) {
            return null;
        }
        JsonNode item = arr.get(index);
        return item != null && item.isObject() ? item : null;
    }

    /** 安全解析 JSON 配置项：字符串先按 JSON 解析，非法返回 MissingNode。 */
    static JsonNode jsonNode(JsonNode parent, String field) {
        if (parent == null) {
            return MAPPER.missingNode();
        }
        JsonNode node = parent.path(field);
        if (node.isTextual()) {
            String s = node.asText("").trim();
            if (s.startsWith("{") || s.startsWith("[")) {
                try {
                    return MAPPER.readTree(s);
                } catch (Exception ignore) {
                    return MAPPER.missingNode();
                }
            }
        }
        return node;
    }
}