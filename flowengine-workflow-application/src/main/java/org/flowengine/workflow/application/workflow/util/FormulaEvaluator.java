package org.flowengine.workflow.application.workflow.util;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * 报表公式求值器：只认四则运算，不做脚本执行。
 * <p>
 * 表达式来自报表控件的 dataMethod，变量替换后可能混入用户或数据库内容，
 * 因此这里不引入任何脚本引擎，避免「表达式即代码」的远程执行面。
 * 支持：数字、{@code + - * / %}、括号、一元正负号、空白；其余字符一律视为非法。
 * 非法或无法计算时原样返回入参，调用方据此判断「没算出来」。
 */
public final class FormulaEvaluator {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormulaEvaluator.class);

    /** 除法保留位数，避免 1/3 无限小数 */
    private static final MathContext MC = new MathContext(16, RoundingMode.HALF_UP);

    private FormulaEvaluator() {
    }

    /**
     * 求值。空表达式返回 null；非法表达式或计算异常时原样返回表达式。
     */
    public static Object eval(String expression) {
        if (expression == null || expression.trim().isEmpty()) {
            return null;
        }
        try {
            BigDecimal value = new Parser(expression).parse();
            BigDecimal trimmed = value.stripTrailingZeros();
            // stripTrailingZeros 会把 100 变成 1E+2，转回普通表示
            return trimmed.scale() < 0 ? trimmed.setScale(0) : trimmed;
        } catch (IllegalExpressionException e) {
            log.warn("公式未通过语法校验，跳过求值: expression={}, reason={}", expression, e.getMessage());
            return expression;
        } catch (ArithmeticException e) {
            log.warn("公式计算失败: expression={}, reason={}", expression, e.getMessage());
            return expression;
        }
    }

    public static Object evalSafe(String expression, Object defaultValue) {
        Object result = eval(expression);
        if (result == null) {
            return defaultValue;
        }
        // eval 在非法/算不出时原样回传入参，这里按失败处理
        if (result instanceof String && result.equals(expression)) {
            return defaultValue;
        }
        return result;
    }

    /** 仅做语法层面的合法性判断，不执行计算；供参数预校验使用 */
    public static boolean isComputable(String expression) {
        if (expression == null || expression.trim().isEmpty()) {
            return false;
        }
        try {
            new Parser(expression).parse();
            return true;
        } catch (IllegalExpressionException | ArithmeticException e) {
            return false;
        }
    }

    private static final class IllegalExpressionException extends RuntimeException {
        IllegalExpressionException(String message) {
            super(message);
        }
    }

    /**
     * 递归下降解析：expr := term (('+'|'-') term)*；term := unary (('*'|'/'|'%') unary)*；
     * unary := ('+'|'-') unary | primary；primary := number | '(' expr ')'
     */
    private static final class Parser {

        private final String src;
        private int pos;

        Parser(String src) {
            this.src = src;
            this.pos = 0;
        }

        BigDecimal parse() {
            BigDecimal value = parseExpr();
            skipSpaces();
            if (pos < src.length()) {
                throw new IllegalExpressionException("位置 " + pos + " 存在多余字符: " + src.charAt(pos));
            }
            return value;
        }

        private BigDecimal parseExpr() {
            BigDecimal left = parseTerm();
            while (true) {
                skipSpaces();
                char c = peek();
                if (c == '+') {
                    pos++;
                    left = left.add(parseTerm(), MC);
                } else if (c == '-') {
                    pos++;
                    left = left.subtract(parseTerm(), MC);
                } else {
                    return left;
                }
            }
        }

        private BigDecimal parseTerm() {
            BigDecimal left = parseUnary();
            while (true) {
                skipSpaces();
                char c = peek();
                if (c == '*') {
                    pos++;
                    left = left.multiply(parseUnary(), MC);
                } else if (c == '/') {
                    pos++;
                    BigDecimal right = parseUnary();
                    if (right.signum() == 0) {
                        throw new ArithmeticException("除数为 0");
                    }
                    left = left.divide(right, MC);
                } else if (c == '%') {
                    pos++;
                    BigDecimal right = parseUnary();
                    if (right.signum() == 0) {
                        throw new ArithmeticException("取模的除数为 0");
                    }
                    left = left.remainder(right, MC);
                } else {
                    return left;
                }
            }
        }

        private BigDecimal parseUnary() {
            skipSpaces();
            char c = peek();
            if (c == '-') {
                pos++;
                return parseUnary().negate();
            }
            if (c == '+') {
                pos++;
                return parseUnary();
            }
            return parsePrimary();
        }

        private BigDecimal parsePrimary() {
            skipSpaces();
            char c = peek();
            if (c == '(') {
                pos++;
                BigDecimal inner = parseExpr();
                skipSpaces();
                if (peek() != ')') {
                    throw new IllegalExpressionException("括号未闭合");
                }
                pos++;
                return inner;
            }
            return parseNumber();
        }

        private BigDecimal parseNumber() {
            int start = pos;
            boolean dotSeen = false;
            while (pos < src.length()) {
                char c = src.charAt(pos);
                if (c >= '0' && c <= '9') {
                    pos++;
                } else if (c == '.') {
                    if (dotSeen) {
                        throw new IllegalExpressionException("小数点重复");
                    }
                    dotSeen = true;
                    pos++;
                } else {
                    break;
                }
            }
            if (start == pos) {
                throw new IllegalExpressionException(pos < src.length()
                        ? "非法字符 '" + src.charAt(pos) + "' (位置 " + pos + ")"
                        : "表达式意外结束");
            }
            String text = src.substring(start, pos);
            if (".".equals(text)) {
                throw new IllegalExpressionException("小数点后缺少数字");
            }
            return new BigDecimal(text);
        }

        private char peek() {
            return pos < src.length() ? src.charAt(pos) : '\0';
        }

        private void skipSpaces() {
            while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) {
                pos++;
            }
        }
    }
}
