package org.flowengine.workflow.domain.service;

import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 表单宏计算服务：公式计算器
 *
 * 支持的公式类型：
 * - 算术运算: +, -, *, /, % (取模)
 * - 比较运算: =, <>, !=, <, >, <=, >=
 * - 逻辑运算: AND, OR, NOT, IF(cond, true_val, false_val)
 * - 聚合函数: SUM, AVG, MAX, MIN, COUNT
 * - 数学函数: ABS, ROUND, FLOOR, CEIL, SQRT, POW
 * - 文本函数: CONCAT, LEN, LEFT, RIGHT, MID, TRIM, IFEMPTY
 * - 日期函数: NOW, DATE, DATEDIFF, DATEADD
 * - 字段引用: {fieldId} 或 ${fieldId} 引用表单字段值
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
public class FormMacroComputeService {

    private static final Pattern FIELD_REF_PATTERN = Pattern.compile("\\$\\{([^}]+)}|\\{([^}]+)}");
    private static final Pattern FORMULA_PATTERN = Pattern.compile("^=(.+)");

    /**
     * 计算表单宏带公式的值
     *
     * @param formula     公式表达式(如:"={field1}+{field2}" 或"=IF({amount}>1000,{amount}*0.9,{amount})")
     * @param fieldValues 表单字段值map (key=fieldId, value=Object)
     * @return 计算结果
     */
    public Object compute(String formula, Map<String, Object> fieldValues) {
        if (formula == null || formula.trim().isEmpty()) {
            return null;
        }

        try {
            // 去除前导=号
            String expr = formula.trim();
            if (expr.startsWith("=")) {
                expr = expr.substring(1).trim();
            }

            // 替换字段引用
            String resolved = resolveFieldRefs(expr, fieldValues);

            // 解析并计算
            Object result = evaluate(resolved);

            log.debug("Formula compute: {} => {}", formula, result);
            return result;

        } catch (Exception e) {
            log.warn("Formula compute failed: formula={}, error={}", formula, e.getMessage());
            return null;
        }
    }

    /**
     * 批量计算多个公式
     *
     * @param formulas    公式Map (key=fieldId, value=公式)
     * @param fieldValues 初始字段值
     * @return 计算后的字段值(包含已计算的公式结果)
     */
    public Map<String, Object> computeAll(Map<String, String> formulas, Map<String, Object> fieldValues) {
        Map<String, Object> result = new HashMap<>(fieldValues);

        // 依赖排序计算，简单策略：迭代直到所有公式都计算完成或无变化)
        Set<String> computed = new HashSet<>();
        int maxIterations = 10;
        int iteration = 0;

        while (!computed.isEmpty() || iteration == 0) {
            boolean anyComputed = false;
            for (Map.Entry<String, String> entry : formulas.entrySet()) {
                String fieldId = entry.getKey();
                if (computed.contains(fieldId)) continue;

                String formula = entry.getValue();
                Object computedValue = compute(formula, result);
                if (computedValue != null) {
                    result.put(fieldId, computedValue);
                    computed.add(fieldId);
                    anyComputed = true;
                }
            }

            if (!anyComputed) break;
            if (++iteration >= maxIterations) {
                log.warn("Formula compute iteration limit reached, formulas={}", formulas.size());
                break;
            }
        }

        return result;
    }

    // ==================== 内部估值引用 ====================

    private String resolveFieldRefs(String expr, Map<String, Object> fieldValues) {
        Matcher m = FIELD_REF_PATTERN.matcher(expr);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String fieldId = m.group(1) != null ? m.group(1) : m.group(2);
            Object value = fieldValues.get(fieldId);
            String replacement = value != null ? wrapValue(value) : "0";
            m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private String wrapValue(Object value) {
        if (value instanceof String) {
            String s = ((String) value).trim();
            // 字符串字数量用引号包裹:如果包含非数字
            if (!s.matches("-?\\d+(\\.\\d+)?")) {
                return "\"" + s.replace("\"", "\\\"") + "\"";
            }
            return s;
        } else if (value instanceof Number) {
            return value.toString();
        } else if (value instanceof Boolean) {
            return value.toString();
        } else if (value == null) {
            return "null";
        }
        return "\"" + value.toString().replace("\"", "\\\"") + "\"";
    }

    private Object evaluate(String expr) {
        expr = expr.trim();

        // 逻辑OR
        if (expr.contains(" OR ") || expr.contains(" or ")) {
            return evalOr(expr);
        }

        // 逻辑AND
        if (expr.contains(" AND ") || expr.contains(" and ")) {
            return evalAnd(expr);
        }

        // IF函数
        if (expr.toUpperCase().startsWith("IF(")) {
            return evalIf(expr);
        }

        // 比较运算
        if (expr.contains(">=") || expr.contains("<=") || expr.contains("<>") || expr.contains("!=")) {
            return evalCompare(expr);
        }

        // 关系运算
        if (expr.contains("=") && !expr.startsWith("\"") && !expr.startsWith("IF")) {
            String[] parts = expr.split("=");
            if (parts.length == 2) {
                Object left = evaluate(parts[0]);
                Object right = evaluate(parts[1]);
                return equals(left, right);
            }
        }

        // 加减运算
        if (expr.contains("+") || expr.contains("-")) {
            return evalAddSub(expr);
        }

        // 乘除取模运算
        if (expr.contains("*") || expr.contains("/") || expr.contains("%")) {
            return evalMulDiv(expr);
        }

        // 函数调用
        if (expr.contains("(") && expr.contains(")")) {
            return evalFunction(expr);
        }

        // 字符串字数量
        if (expr.startsWith("\"") && expr.endsWith("\"")) {
            return unescapeString(expr.substring(1, expr.length() - 1));
        }

        // null
        if (expr.equalsIgnoreCase("null")) {
            return null;
        }

        // 布尔值
        if (expr.equalsIgnoreCase("true")) return true;
        if (expr.equalsIgnoreCase("false")) return false;

        // 数字
        try {
            if (expr.contains(".")) {
                return new BigDecimal(expr);
            } else {
                return Long.parseLong(expr);
            }
        } catch (NumberFormatException ignored) {
        }

        // 替换字符串(字段引用被替换后的情况)
        return expr;
    }

    private Object evalOr(String expr) {
        String[] parts = splitLogical(expr, " OR ", " or ");
        for (String p : parts) {
            Boolean result = toBool(evaluate(p.trim()));
            if (Boolean.TRUE.equals(result)) return true;
        }
        return false;
    }

    private Object evalAnd(String expr) {
        String[] parts = splitLogical(expr, " AND ", " and ");
        for (String p : parts) {
            Boolean result = toBool(evaluate(p.trim()));
            if (Boolean.FALSE.equals(result)) return false;
        }
        return true;
    }

    private Object evalIf(String expr) {
        // IF(cond, true_val, false_val)
        int open = expr.indexOf('(');
        int close = findMatchingClose(expr, open);
        if (open == -1 || close == -1) return null;

        String inner = expr.substring(open + 1, close);
        String rest = expr.substring(close + 1).trim();

        String[] args = splitArgs(inner);
        if (args.length < 2) return null;

        boolean cond = toBool(evaluate(args[0].trim()));
        Object trueVal = evaluate(args[1].trim());
        Object falseVal = args.length > 2 ? evaluate(args[2].trim()) : null;

        return cond ? trueVal : falseVal;
    }

    private Object evalCompare(String expr) {
        // >=, <=, <>, !=, >, <
        String[][] ops = {{">=", ">="}, {"<=", "<="}, {"<>", "<>"}, {"!=", "!="}, {">", ">"}, {"<", "<"}};
        for (String[] op : ops) {
            int idx = expr.indexOf(op[0]);
            if (idx > 0) {
                String left = expr.substring(0, idx).trim();
                String right = expr.substring(idx + op[0].length()).trim();
                Object lv = evaluate(left);
                Object rv = evaluate(right);
                return compare(lv, rv, op[1]);
            }
        }
        return null;
    }

    private Object evalAddSub(String expr) {
        // 从右到左处理,先处理乘法
        int lastPlus = expr.lastIndexOf('+');
        int lastMinus = expr.lastIndexOf('-');

        // 找到最后一个+/-号
        int split = -1;
        boolean isPlus = true;
        if (lastPlus > lastMinus && lastPlus > 0) {
            split = lastPlus;
            isPlus = true;
        } else if (lastMinus > 0) {
            split = lastMinus;
            isPlus = false;
        }

        if (split > 0) {
            String left = expr.substring(0, split).trim();
            String right = expr.substring(split + 1).trim();
            Object lv = evaluate(left);
            Object rv = evaluate(right);
            return isPlus ? add(lv, rv) : subtract(lv, rv);
        }
        return null;
    }

    private Object evalMulDiv(String expr) {
        int lastMul = expr.lastIndexOf('*');
        int lastDiv = expr.lastIndexOf('/');
        int lastMod = expr.lastIndexOf('%');

        int split = -1;
        char op = ' ';
        int maxIdx = Math.max(lastMul, Math.max(lastDiv, lastMod));

        if (maxIdx > 0) {
            split = maxIdx;
            op = expr.charAt(split);
        }

        if (split > 0) {
            String left = expr.substring(0, split).trim();
            String right = expr.substring(split + 1).trim();
            Object lv = evaluate(left);
            Object rv = evaluate(right);
            return switch (op) {
                case '*' -> multiply(lv, rv);
                case '/' -> divide(lv, rv);
                case '%' -> modulo(lv, rv);
                default -> null;
            };
        }
        return null;
    }

    private Object evalFunction(String expr) {
        int open = expr.indexOf('(');
        int close = findMatchingClose(expr, open);
        if (open == -1 || close == -1) return null;

        String funcName = expr.substring(0, open).trim().toUpperCase();
        String inner = expr.substring(open + 1, close);
        String[] args = splitArgs(inner);

        return switch (funcName) {
            // 聚合函数
            case "SUM" -> sum(args);
            case "AVG" -> avg(args);
            case "MAX" -> max(args);
            case "MIN" -> min(args);
            case "COUNT" -> count(args);
            // 数学函数
            case "ABS" -> abs(toNum(evaluate(args[0].trim())));
            case "ROUND" -> args.length > 1
                    ? round(toNum(evaluate(args[0].trim())), (int) toInt(evaluate(args[1].trim())))
                    : round(toNum(evaluate(args[0].trim())), 2);
            case "FLOOR" -> floor(toNum(evaluate(args[0].trim())));
            case "CEIL", "CEILING" -> ceil(toNum(evaluate(args[0].trim())));
            case "SQRT" -> sqrt(toNum(evaluate(args[0].trim())));
            case "POW" -> args.length > 1
                    ? pow(toNum(evaluate(args[0].trim())), toNum(evaluate(args[1].trim())))
                    : toNum(evaluate(args[0].trim()));
            // 文本函数
            case "CONCAT" -> concat(args);
            case "LEN", "LENGTH" -> length(evaluate(args[0].trim()));
            case "LEFT" -> left(evaluate(args[0].trim()), args.length > 1 ? (int) toInt(evaluate(args[1].trim())) : 1);
            case "RIGHT" -> right(evaluate(args[0].trim()), args.length > 1 ? (int) toInt(evaluate(args[1].trim())) : 1);
            case "MID", "SUBSTR", "SUBSTRING" -> {
                if (args.length < 3) yield "";
                int start = (int) toInt(evaluate(args[1].trim()));
                int len = (int) toInt(evaluate(args[2].trim()));
                yield mid(evaluate(args[0].trim()), start, len);
            }
            case "TRIM" -> trim(evaluate(args[0].trim()));
            case "IFEMPTY", "IFNULL" -> {
                Object v = evaluate(args[0].trim());
                Object defaultVal = args.length > 1 ? evaluate(args[1].trim()) : "";
                yield (v == null || (v instanceof String && ((String) v).trim().isEmpty()))
                        ? defaultVal : v;
            }
            // 日期函数
            case "NOW" -> System.currentTimeMillis();
            case "DATE" -> {
                java.time.LocalDate ld = args.length > 0
                        ? java.time.LocalDate.parse(evaluate(args[0].trim()).toString())
                        : java.time.LocalDate.now();
                yield ld;
            }
            case "DATEDIFF" -> {
                if (args.length < 2) yield 0;
                Object d1 = evaluate(args[0].trim());
                Object d2 = evaluate(args[1].trim());
                yield dateDiff(d1, d2);
            }
            default -> {
                log.warn("Unknown function: {}", funcName);
                yield null;
            }
        };
    }

    // ==================== 工具方法 ====================

    private boolean toBool(Object v) {
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof Number) return ((Number) v).doubleValue() != 0;
        if (v instanceof String) return !((String) v).isEmpty();
        return v != null;
    }

    private BigDecimal toNum(Object v) {
        if (v == null) return BigDecimal.ZERO;
        if (v instanceof BigDecimal) return (BigDecimal) v;
        if (v instanceof Number) return BigDecimal.valueOf(((Number) v).doubleValue());
        try {
            return new BigDecimal(v.toString().trim());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private long toInt(Object v) {
        return toNum(v).longValue();
    }

    private boolean equals(Object a, Object b) {
        if (a == null && b == null) return true;
        if (a == null || b == null) return false;
        if (a instanceof Number && b instanceof Number) {
            return toNum(a).compareTo(toNum(b)) == 0;
        }
        return a.toString().trim().equals(b.toString().trim());
    }

    private boolean compare(Object a, Object b, String op) {
        BigDecimal av = toNum(a);
        BigDecimal bv = toNum(b);
        int cmp = av.compareTo(bv);
        return switch (op) {
            case ">=" -> cmp >= 0;
            case "<=" -> cmp <= 0;
            case ">" -> cmp > 0;
            case "<" -> cmp < 0;
            case "<>", "!=" -> cmp != 0;
            default -> false;
        };
    }

    private BigDecimal add(Object a, Object b) {
        return toNum(a).add(toNum(b));
    }

    private BigDecimal subtract(Object a, Object b) {
        return toNum(a).subtract(toNum(b));
    }

    private BigDecimal multiply(Object a, Object b) {
        return toNum(a).multiply(toNum(b));
    }

    private BigDecimal divide(Object a, Object b) {
        BigDecimal divisor = toNum(b);
        if (divisor.compareTo(BigDecimal.ZERO) == 0) return BigDecimal.ZERO;
        return toNum(a).divide(divisor, 10, RoundingMode.HALF_UP);
    }

    private BigDecimal modulo(Object a, Object b) {
        BigDecimal divisor = toNum(b);
        if (divisor.compareTo(BigDecimal.ZERO) == 0) return BigDecimal.ZERO;
        return toNum(a).remainder(divisor);
    }

    // 聚合函数
    private BigDecimal sum(String[] args) {
        BigDecimal total = BigDecimal.ZERO;
        for (String arg : args) {
            total = total.add(toNum(evaluate(arg.trim())));
        }
        return total;
    }

    private BigDecimal avg(String[] args) {
        if (args.length == 0) return BigDecimal.ZERO;
        return sum(args).divide(BigDecimal.valueOf(args.length), 10, RoundingMode.HALF_UP);
    }

    private BigDecimal max(String[] args) {
        BigDecimal max = null;
        for (String arg : args) {
            BigDecimal v = toNum(evaluate(arg.trim()));
            if (max == null || v.compareTo(max) > 0) max = v;
        }
        return max != null ? max : BigDecimal.ZERO;
    }

    private BigDecimal min(String[] args) {
        BigDecimal min = null;
        for (String arg : args) {
            BigDecimal v = toNum(evaluate(arg.trim()));
            if (min == null || v.compareTo(min) < 0) min = v;
        }
        return min != null ? min : BigDecimal.ZERO;
    }

    private long count(String[] args) {
        return args.length;
    }

    // 数学函数
    private BigDecimal abs(BigDecimal v) {
        return v.abs();
    }

    private BigDecimal round(BigDecimal v, int scale) {
        return v.setScale(scale, RoundingMode.HALF_UP);
    }

    private BigDecimal floor(BigDecimal v) {
        return v.setScale(0, RoundingMode.FLOOR);
    }

    private BigDecimal ceil(BigDecimal v) {
        return v.setScale(0, RoundingMode.CEILING);
    }

    private BigDecimal sqrt(BigDecimal v) {
        if (v.compareTo(BigDecimal.ZERO) < 0) return BigDecimal.ZERO;
        return BigDecimal.valueOf(Math.sqrt(v.doubleValue()));
    }

    private BigDecimal pow(BigDecimal v, BigDecimal exp) {
        return BigDecimal.valueOf(Math.pow(v.doubleValue(), exp.doubleValue()));
    }

    // 文本函数
    private String concat(String[] args) {
        StringBuilder sb = new StringBuilder();
        for (String arg : args) {
            Object v = evaluate(arg.trim());
            sb.append(v != null ? v.toString() : "");
        }
        return sb.toString();
    }

    private BigDecimal length(Object v) {
        return BigDecimal.valueOf(v != null ? v.toString().length() : 0);
    }

    private String left(Object v, int n) {
        String s = v != null ? v.toString() : "";
        return s.substring(0, Math.min(n, s.length()));
    }

    private String right(Object v, int n) {
        String s = v != null ? v.toString() : "";
        int start = Math.max(0, s.length() - n);
        return s.substring(start);
    }

    private String mid(Object v, int start, int len) {
        String s = v != null ? v.toString() : "";
        start = Math.max(0, start - 1); // 1-based to 0-based
        if (start >= s.length()) return "";
        return s.substring(start, Math.min(start + len, s.length()));
    }

    private String trim(Object v) {
        return v != null ? v.toString().trim() : "";
    }

    private String unescapeString(String s) {
        return s.replace("\\\"", "\"").replace("\\\\", "\\");
    }

    // 日期函数
    private long dateDiff(Object d1, Object d2) {
        try {
            java.time.LocalDate date1, date2;
            if (d1 instanceof java.time.LocalDate ld) date1 = ld;
            else date1 = java.time.LocalDate.parse(d1.toString());
            if (d2 instanceof java.time.LocalDate ld) date2 = ld;
            else date2 = java.time.LocalDate.parse(d2.toString());
            return java.time.temporal.ChronoUnit.DAYS.between(date2, date1);
        } catch (Exception e) {
            return 0;
        }
    }

    // 解析辅助
    private String[] splitLogical(String expr, String op1, String op2) {
        int idx1 = expr.indexOf(op1);
        int idx2 = expr.indexOf(op2);
        int split;
        if (idx1 != -1 && (idx2 == -1 || idx1 < idx2)) {
            split = idx1;
        } else if (idx2 != -1) {
            split = idx2;
        } else {
            return new String[]{expr};
        }
        return new String[]{expr.substring(0, split), expr.substring(split + (idx1 != -1 && idx1 < idx2 ? op1.length() : op2.length()))};
    }

    private String[] splitArgs(String inner) {
        List<String> args = new ArrayList<>();
        int depth = 0;
        int start = 0;
        boolean inStr = false;
        char strChar = 0;
        for (int i = 0; i < inner.length(); i++) {
            char c = inner.charAt(i);
            if ((c == '"' || c == '\'') && (i == 0 || inner.charAt(i - 1) != '\\')) {
                inStr = !inStr;
                strChar = inStr ? c : 0;
            }
            if (!inStr) {
                if (c == '(') depth++;
                else if (c == ')') depth--;
                else if (c == ',' && depth == 0) {
                    args.add(inner.substring(start, i).trim());
                    start = i + 1;
                }
            }
        }
        String last = inner.substring(start).trim();
        if (!last.isEmpty()) args.add(last);
        return args.toArray(new String[0]);
    }

    private int findMatchingClose(String s, int open) {
        int depth = 1;
        boolean inStr = false;
        char strChar = 0;
        for (int i = open + 1; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c == '"' || c == '\'') && (i == 0 || s.charAt(i - 1) != '\\')) {
                if (!inStr) {
                    inStr = true;
                    strChar = c;
                } else if (c == strChar) {
                    inStr = false;
                    strChar = 0;
                }
            }
            if (!inStr) {
                if (c == '(') depth++;
                else if (c == ')') {
                    depth--;
                    if (depth == 0) return i;
                }
            }
        }
        return -1;
    }
}
