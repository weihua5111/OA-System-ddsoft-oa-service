package org.flowengine.workai.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.flowengine.workai.domain.model.ai.AiModels.AclRule;

/**
 * AI 平台纯规则：ACL、模板、条件、分块、脱敏、摘要、成本估算。
 * 零框架依赖，便于直接单测。
 */
public final class AiRules {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{\\s*([\\w.]+)\\s*}}");
    private static final Pattern PHONE = Pattern.compile("(?<!\\d)(1[3-9]\\d)\\d{4}(\\d{4})(?!\\d)");
    private static final Pattern EMAIL = Pattern.compile("([\\w.+-])[\\w.+-]*@([\\w.-]+\\.[a-zA-Z]{2,})");
    private static final Pattern ID_CARD = Pattern.compile("(?<!\\d)(\\d{4})\\d{10}(\\d{3}[\\dXx])(?!\\d)");
    private static final Pattern BANK_CARD = Pattern.compile("(?<!\\d)(\\d{4})\\d{8,11}(\\d{4})(?!\\d)");
    private static final Pattern CODE_PATTERN = Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_.-]{1,63}$");

    private AiRules() {
    }

    // ---------------- ACL ----------------

    /**
     * 默认拒绝：管理员放行；命中 DENY 拒绝；命中 ALLOW 放行；否则拒绝。
     * subject ALL/* 匹配全租户；ROLE 按角色集合；DEPT 按部门；USER 按用户。
     */
    public static boolean aclAllowed(boolean admin, List<AclRule> rules, String toolCode, Long userId, Long deptId,
                                     Set<Long> roleIds) {
        return aclAllowed(admin, rules, toolCode, userId, deptId, roleIds, Set.of());
    }

    /** 岗位主体与角色同样按主体 ID 集合匹配。 */
    public static boolean aclAllowed(boolean admin, List<AclRule> rules, String toolCode, Long userId, Long deptId,
                                     Set<Long> roleIds, Set<Long> postIds) {
        if (admin) {
            return true;
        }
        if (rules == null || rules.isEmpty()) {
            return false;
        }
        boolean allowed = false;
        for (AclRule rule : rules) {
            if (!toolMatches(rule.toolCode(), toolCode) || !subjectMatches(rule, userId, deptId, roleIds, postIds)) {
                continue;
            }
            if ("DENY".equalsIgnoreCase(rule.effect())) {
                return false;
            }
            if ("ALLOW".equalsIgnoreCase(rule.effect())) {
                allowed = true;
            }
        }
        return allowed;
    }

    private static boolean toolMatches(String ruleTool, String toolCode) {
        return "*".equals(ruleTool) || ruleTool == null || ruleTool.equalsIgnoreCase(toolCode);
    }

    private static boolean subjectMatches(AclRule rule, Long userId, Long deptId, Set<Long> roleIds, Set<Long> postIds) {
        String type = rule.subjectType() == null ? "" : rule.subjectType().toUpperCase(Locale.ROOT);
        String sid = rule.subjectId() == null ? "" : rule.subjectId();
        return switch (type) {
            case "ALL" -> true;
            case "USER" -> String.valueOf(userId).equals(sid);
            case "DEPT" -> deptId != null && String.valueOf(deptId).equals(sid);
            case "ROLE" -> roleIds != null && sid.matches("\\d+") && roleIds.contains(Long.parseLong(sid));
            case "POSITION" -> postIds != null && sid.matches("\\d+") && postIds.contains(Long.parseLong(sid));
            default -> false;
        };
    }

    // ---------------- 模板 / 条件 ----------------

    public static String renderTemplate(String template, String input, Map<String, Object> vars) {
        if (template == null) {
            return "";
        }
        Matcher m = PLACEHOLDER.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String key = m.group(1);
            Object value;
            if ("input".equals(key) || "query".equals(key)) {
                value = input;
            } else if (vars == null) {
                value = null;
            } else if (vars.containsKey(key)) {
                value = vars.get(key);
            } else if (key.startsWith("vars.") && vars.containsKey(key.substring(5))) {
                value = vars.get(key.substring(5));
            } else {
                value = null;
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(value == null ? "" : String.valueOf(value)));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /**
     * 极简条件表达式：{{a}} contains 'x' | not contains 'x' | == 'x' | != 'x' | 裸变量真值。
     * 空表达式默认 false；解析不了按 false 处理，不抛异常。
     */
    public static boolean evalCondition(String expr, String input, Map<String, Object> vars) {
        if (expr == null || expr.isBlank()) {
            return false;
        }
        String rendered = renderTemplate(expr.trim(), input, vars).trim();
        String lower = rendered.toLowerCase(Locale.ROOT);
        for (String op : new String[]{" not contains ", " contains ", " != ", " == "}) {
            int idx = lower.indexOf(op);
            if (idx < 0) {
                continue;
            }
            String left = rendered.substring(0, idx).trim();
            String right = stripQuotes(rendered.substring(idx + op.length()).trim());
            return switch (op.trim()) {
                case "contains" -> left.contains(right);
                case "not contains" -> !left.contains(right);
                case "==" -> left.equals(right);
                case "!=" -> !left.equals(right);
                default -> false;
            };
        }
        return !rendered.isEmpty() && !"false".equalsIgnoreCase(rendered) && !"0".equals(rendered)
                && !"null".equalsIgnoreCase(rendered);
    }

    private static String stripQuotes(String s) {
        if (s.length() >= 2 && ((s.startsWith("'") && s.endsWith("'")) || (s.startsWith("\"") && s.endsWith("\"")))) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    public static List<String> extractPlaceholders(String content) {
        Set<String> keys = new LinkedHashSet<>();
        if (content != null) {
            Matcher m = PLACEHOLDER.matcher(content);
            while (m.find()) {
                keys.add(m.group(1));
            }
        }
        return new ArrayList<>(keys);
    }

    // ---------------- 知识分块 / 检索 ----------------

    public static List<String> splitChunks(String raw, int size, int overlap) {
        List<String> out = new ArrayList<>();
        if (raw == null || raw.isBlank()) {
            return out;
        }
        String text = raw.replace('\r', '\n').replaceAll("[ \\t]+", " ").replaceAll("\\n{3,}", "\n\n").trim();
        int chunk = Math.max(100, Math.min(size <= 0 ? 500 : size, 2000));
        int stepOverlap = Math.max(0, Math.min(overlap, chunk / 2));
        int start = 0;
        while (start < text.length()) {
            int end = Math.min(text.length(), start + chunk);
            if (end < text.length()) {
                int cut = lastBreak(text, end, start + chunk / 2);
                if (cut > start) {
                    end = cut;
                }
            }
            String piece = text.substring(start, end).trim();
            if (!piece.isEmpty()) {
                out.add(piece);
            }
            if (end >= text.length()) {
                break;
            }
            start = Math.max(end - stepOverlap, start + 1);
        }
        return out;
    }

    private static int lastBreak(String text, int end, int floor) {
        for (int i = end; i > floor; i--) {
            char c = text.charAt(i - 1);
            if (c == '\n' || c == '。' || c == '！' || c == '？' || c == '.' || c == ';' || c == '；') {
                return i;
            }
        }
        return end;
    }

    /** 关键词相关度：中文二元组 + 英文/数字词，按命中次数加权，长词权重更高。 */
    public static double keywordScore(String query, String content) {
        if (query == null || content == null || query.isBlank()) {
            return 0;
        }
        String q = query.toLowerCase(Locale.ROOT);
        String c = content.toLowerCase(Locale.ROOT);
        double score = 0;
        for (String token : tokens(q)) {
            int from = 0;
            int hits = 0;
            while (true) {
                int idx = c.indexOf(token, from);
                if (idx < 0 || hits >= 20) {
                    break;
                }
                hits++;
                from = idx + token.length();
            }
            score += hits * Math.min(4, token.length());
        }
        return score;
    }

    private static Set<String> tokens(String q) {
        Set<String> out = new LinkedHashSet<>();
        Matcher word = Pattern.compile("[a-z0-9_]{2,}").matcher(q);
        while (word.find()) {
            out.add(word.group());
        }
        StringBuilder cjk = new StringBuilder();
        for (int i = 0; i < q.length(); i++) {
            char ch = q.charAt(i);
            if (Character.UnicodeScript.of(ch) == Character.UnicodeScript.HAN) {
                cjk.append(ch);
            } else {
                addBigrams(out, cjk);
            }
        }
        addBigrams(out, cjk);
        return out;
    }

    private static void addBigrams(Set<String> out, StringBuilder cjk) {
        for (int i = 0; i + 1 < cjk.length(); i++) {
            out.add(cjk.substring(i, i + 2));
        }
        if (cjk.length() == 1) {
            out.add(cjk.toString());
        }
        cjk.setLength(0);
    }

    public static double cosine(List<Float> a, List<Float> b) {
        if (a == null || b == null || a.isEmpty() || a.size() != b.size()) {
            return 0;
        }
        double dot = 0;
        double na = 0;
        double nb = 0;
        for (int i = 0; i < a.size(); i++) {
            double x = a.get(i);
            double y = b.get(i);
            dot += x * y;
            na += x * x;
            nb += y * y;
        }
        return na == 0 || nb == 0 ? 0 : dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    // ---------------- 脱敏 / 摘要 / 成本 ----------------

    public static String maskSensitive(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String out = PHONE.matcher(text).replaceAll("$1****$2");
        out = ID_CARD.matcher(out).replaceAll("$1**********$2");
        out = BANK_CARD.matcher(out).replaceAll("$1********$2");
        out = EMAIL.matcher(out).replaceAll("$1***@$2");
        return out;
    }

    public static String digest(String text) {
        if (text == null) {
            return "";
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            }
            return sb.substring(0, 32);
        } catch (Exception e) {
            return Integer.toHexString(text.hashCode());
        }
    }

    public static BigDecimal estimateCost(BigDecimal inputPrice, BigDecimal outputPrice, int promptTokens,
                                          int completionTokens) {
        BigDecimal in = inputPrice == null ? BigDecimal.ZERO : inputPrice;
        BigDecimal out = outputPrice == null ? BigDecimal.ZERO : outputPrice;
        BigDecimal thousand = BigDecimal.valueOf(1000);
        return in.multiply(BigDecimal.valueOf(promptTokens)).divide(thousand, 6, RoundingMode.HALF_UP)
                .add(out.multiply(BigDecimal.valueOf(completionTokens)).divide(thousand, 6, RoundingMode.HALF_UP));
    }

    public static String truncate(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() <= max ? text : text.substring(0, Math.max(0, max)) + "…(已截断)";
    }

    public static boolean isValidCapabilityCode(String code) {
        return code != null && CODE_PATTERN.matcher(code).matches();
    }

    public static Set<Long> toLongSet(List<Long> ids) {
        return ids == null ? Set.of() : new HashSet<>(ids);
    }
}