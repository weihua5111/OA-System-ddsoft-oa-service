package org.flowengine.avue.application.formula;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 20261003-chenweihua：G4 计算公式表达式引擎（纯函数、无状态、可单测）
 * <p>
 * 意图：以运行时计算为主实现「单价 x 数量 = 金额」这类公式字段。
 * 引擎只做一件事：给定表达式与字段上下文，返回计算结果（BigDecimal / Long / null），
 * 不依赖任何外部服务与可变状态，因此天然可并发、可单测。
 * <p>
 * 语义约定（与 FormulaEngineTest 一一对应）：
 * 1. 运算符：+ - * /（先乘除后加减、括号优先、支持一元负号），全程 BigDecimal，
 *    除法固定 8 位小数 HALF_UP，避免浮点误差与无限循环小数；
 * 2. 字段引用：上下文缺失 / 值为 null / 非数值（如文本）→ 空值传染，结果为 null，
 *    不抛异常，前端展示为空而不是误算；
 * 3. 除零、非法字符、括号不匹配、悬空运算符、未知函数、表达式为空 → 抛 FormulaException；
 * 4. 聚合函数 sum/avg/max/min/count（大小写不敏感）：参数可以是标量或多列；
 *    a. 标量参数只取数值，null / 文本忽略；count 计参数项的非 null 个数；
 *    b. 子表列引用「detail.amount」在聚合参数内按列求值：detail 是 JSONB 数组
 *       （List&lt;Map&gt;），依次取每行 amount 组成列，再逐行参与运算；
 *    c. sum(detail.price * detail.quantity) 先按行求小计再聚合（行内 zip 对齐）；
 *    d. 全部参数无效时 sum/avg/max/min 返回 null，count 返回 0。
 */
public final class FormulaEngine {

    /** 除法结果小数位数（10 / 3 = 3.33333333） */
    private static final int DIVISION_SCALE = 8;

    /** 表达式 → AST 缓存上限：热点公式列表按行重算时只解析一次；触顶清空重建，有界不膨胀。
     *  配置的公式表达式数量级远小于该上限，重建几近不触发（仅防御性设计） */
    private static final int EXPR_CACHE_MAX = 512;
    private static final Map<String, Node> AST_CACHE = new ConcurrentHashMap<>();

    private FormulaEngine() {
    }

    /**
     * 求值入口（纯函数）：表达式 + 字段上下文 → 结果。
     * 结果为 BigDecimal（算术/聚合数值）、Long（count）或 null（空值传染）。
     * 缓存竞态说明：get 未命中时两个线程可各自 parse（幂等，结果等价），
     * 触顶 clear 可能清掉并发放入的条目，下一轮重建即可——正确性不受影响。
     */
    public static Object evaluate(String expression, Map<String, Object> context) {
        if (expression == null || expression.isBlank()) {
            throw new FormulaException("表达式为空");
        }
        Map<String, Object> ctx = context == null ? Map.of() : context;
        Node ast = AST_CACHE.get(expression);
        if (ast == null) {
            ast = parse(expression);
            if (AST_CACHE.size() >= EXPR_CACHE_MAX) {
                AST_CACHE.clear();
            }
            AST_CACHE.put(expression, ast);
        }
        return new Evaluator(ctx).eval(ast);
    }

    /** 词法 + 语法解析为 AST（独立出来供缓存复用；解析失败即抛 FormulaException，不做缓存） */
    private static Node parse(String expression) {
        return new Parser(new Lexer(expression).tokenize()).parse();
    }

    // ===================== 词法 =====================

    private enum Kind { NUMBER, IDENT, PLUS, MINUS, STAR, SLASH, LPAREN, RPAREN, COMMA, EOF }

    private record Token(Kind kind, String text, int pos) {
        @Override
        public String toString() {
            return text;
        }
    }

    /**
     * 词法器：把表达式切成 token 流。
     * 数字按 BigDecimal 可解析的字面量整体读取（如 1.2.3 会在下一层被识破）；
     * 标识符允许点号（detail.amount 子表列引用作为一个 token）；其余字符一律报非法。
     */
    private static final class Lexer {
        private final String src;
        private int pos;

        Lexer(String src) {
            this.src = src;
        }

        List<Token> tokenize() {
            List<Token> tokens = new ArrayList<>();
            while (pos < src.length()) {
                char c = src.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                    pos++;
                } else if (c >= '0' && c <= '9') {
                    tokens.add(number());
                } else if (c == '.' || Character.isLetter(c) || c == '_') {
                    tokens.add(ident());
                } else {
                    Kind kind = switch (c) {
                        case '+' -> Kind.PLUS;
                        case '-' -> Kind.MINUS;
                        case '*' -> Kind.STAR;
                        case '/' -> Kind.SLASH;
                        case '(' -> Kind.LPAREN;
                        case ')' -> Kind.RPAREN;
                        case ',' -> Kind.COMMA;
                        default -> throw new FormulaException("非法字符 '" + c + "'（位置 " + pos + "）");
                    };
                    tokens.add(new Token(kind, String.valueOf(c), pos));
                    pos++;
                }
            }
            tokens.add(new Token(Kind.EOF, "", pos));
            return tokens;
        }

        /** 读取数字字面量：整数部分 + 可选小数部分；文本由 BigDecimal 校验其合法性 */
        private Token number() {
            int start = pos;
            while (pos < src.length() && src.charAt(pos) >= '0' && src.charAt(pos) <= '9') {
                pos++;
            }
            if (pos < src.length() && src.charAt(pos) == '.' && pos + 1 < src.length()
                    && src.charAt(pos + 1) >= '0' && src.charAt(pos + 1) <= '9') {
                pos++;
                while (pos < src.length() && src.charAt(pos) >= '0' && src.charAt(pos) <= '9') {
                    pos++;
                }
            }
            return new Token(Kind.NUMBER, src.substring(start, pos), start);
        }

        /** 读取标识符/函数名/子表列引用：字母、数字、下划线、点号 */
        private Token ident() {
            int start = pos;
            while (pos < src.length()) {
                char c = src.charAt(pos);
                if (Character.isLetter(c) || Character.isDigit(c) || c == '_' || c == '.') {
                    pos++;
                } else {
                    break;
                }
            }
            return new Token(Kind.IDENT, src.substring(start, pos), start);
        }
    }

    // ===================== 语法 =====================

    private sealed interface Node permits NumNode, FieldNode, UnaryNode, BinaryNode, CallNode {
    }

    private record NumNode(BigDecimal value) implements Node {
    }

    private record FieldNode(String name) implements Node {
    }

    private record UnaryNode(Node operand) implements Node {
    }

    private record BinaryNode(String op, Node left, Node right) implements Node {
    }

    private record CallNode(String name, List<Node> args) implements Node {
    }

    /**
     * 递归下降解析器：expr = term (('+'|'-') term)*；term = unary (('*'|'/') unary)*；
     * unary = '-' unary | primary；primary = 数字 | 标识符 [参数列表] | '(' expr ')'。
     * 表达式必须被完整消费，否则（如「1 2」「1 (2)」）在 parse 末尾报意外 token。
     */
    private static final class Parser {
        private final List<Token> tokens;
        private int idx;

        Parser(List<Token> tokens) {
            this.tokens = tokens;
        }

        Node parse() {
            Node node = parseExpr();
            Token t = peek();
            if (t.kind != Kind.EOF) {
                throw new FormulaException("非法表达式：意外 token '" + t.text + "'（位置 " + t.pos + "）");
            }
            return node;
        }

        private Node parseExpr() {
            Node left = parseTerm();
            while (true) {
                Kind k = peek().kind;
                if (k == Kind.PLUS) {
                    consume();
                    left = new BinaryNode("+", left, parseTerm());
                } else if (k == Kind.MINUS) {
                    consume();
                    left = new BinaryNode("-", left, parseTerm());
                } else {
                    return left;
                }
            }
        }

        private Node parseTerm() {
            Node left = parseUnary();
            while (true) {
                Kind k = peek().kind;
                if (k == Kind.STAR) {
                    consume();
                    left = new BinaryNode("*", left, parseUnary());
                } else if (k == Kind.SLASH) {
                    consume();
                    left = new BinaryNode("/", left, parseUnary());
                } else {
                    return left;
                }
            }
        }

        private Node parseUnary() {
            if (peek().kind == Kind.MINUS) {
                consume();
                return new UnaryNode(parseUnary());
            }
            return parsePrimary();
        }

        private Node parsePrimary() {
            Token t = peek();
            switch (t.kind) {
                case NUMBER -> {
                    consume();
                    BigDecimal value;
                    try {
                        value = new BigDecimal(t.text);
                    } catch (NumberFormatException e) {
                        throw new FormulaException("非法数字 '" + t.text + "'（位置 " + t.pos + "）", e);
                    }
                    return new NumNode(value);
                }
                case IDENT -> {
                    consume();
                    if (peek().kind == Kind.LPAREN) {
                        consume();
                        List<Node> args = new ArrayList<>();
                        if (peek().kind != Kind.RPAREN) {
                            args.add(parseExpr());
                            while (peek().kind == Kind.COMMA) {
                                consume();
                                args.add(parseExpr());
                            }
                        }
                        expect(Kind.RPAREN, "缺少右括号 ')'");
                        return new CallNode(t.text, args);
                    }
                    return new FieldNode(t.text);
                }
                case LPAREN -> {
                    consume();
                    Node inner = parseExpr();
                    expect(Kind.RPAREN, "缺少右括号 ')'");
                    return inner;
                }
                default -> throw new FormulaException(
                        "非法表达式：非预期 token '" + t.text + "'（位置 " + t.pos + "）");
            }
        }

        private Token peek() {
            return tokens.get(idx);
        }

        private void consume() {
            idx++;
        }

        private void expect(Kind kind, String message) {
            if (peek().kind != kind) {
                throw new FormulaException(message + "（位置 " + peek().pos + "）");
            }
            consume();
        }
    }

    // ===================== 求值 =====================

    /**
     * 求值器：一棵 AST 一次遍历出结果。
     * 关键点：inAggregate 标志决定字段引用的解析方式——
     * 聚合参数内字段按「列」语义（detail.amount 逐行投影 / detail 整体数组），
     * 普通算术内字段按「标量」语义（缺失/非数值 → null 传染）。
     */
    private static final class Evaluator {
        private static final String[] AGGREGATE_FUNCTIONS = {"sum", "avg", "max", "min", "count"};

        private final Map<String, Object> context;
        private boolean inAggregate;

        Evaluator(Map<String, Object> context) {
            this.context = context;
        }

        Object eval(Node node) {
            if (node instanceof NumNode n) {
                return n.value;
            }
            if (node instanceof FieldNode f) {
                return inAggregate ? evalColumn(f.name) : scalar(f.name);
            }
            if (node instanceof UnaryNode u) {
                return negate(eval(u.operand));
            }
            if (node instanceof BinaryNode b) {
                Object left = eval(b.left);
                Object right = eval(b.right);
                if (left instanceof List<?> || right instanceof List<?>) {
                    // 聚合参数内的列运算：行内 zip，标量广播，长度必须对齐
                    List<Object> ls = asList(left);
                    List<Object> rs = asList(right);
                    if (ls.size() != rs.size()) {
                        throw new FormulaException("列长度不一致：" + ls.size() + " vs " + rs.size());
                    }
                    List<Object> out = new ArrayList<>(ls.size());
                    for (int i = 0; i < ls.size(); i++) {
                        out.add(applyOp(b.op, ls.get(i), rs.get(i)));
                    }
                    return out;
                }
                return applyOp(b.op, left, right);
            }
            if (node instanceof CallNode c) {
                return evalCall(c);
            }
            throw new FormulaException("未知表达式节点");
        }

        /** 标量字段：数值化，非数值/缺失 → null（空值传染） */
        private Object scalar(String name) {
            return toNumber(context.get(name));
        }

        /**
         * 聚合参数内的字段引用：
         * 1. 「table.col」投影子表列：detail 为 List&lt;Map&gt; 时逐行取 col（缺失行补 null）；
         *    子表缺失或不是数组 → null（空列）；
         * 2. 无点号标识符：值为 List 时整体作为列（count(detail)），否则标量。
         */
        private Object evalColumn(String name) {
            int dot = name.indexOf('.');
            if (dot > 0) {
                Object tableValue = context.get(name.substring(0, dot));
                if (tableValue instanceof List<?> rows) {
                    String col = name.substring(dot + 1);
                    List<Object> column = new ArrayList<>(rows.size());
                    for (Object row : rows) {
                        column.add(row instanceof Map<?, ?> m ? m.get(col) : null);
                    }
                    return column;
                }
                return null;
            }
            return context.get(name);
        }

        private Object evalCall(CallNode call) {
            String fn = call.name().toLowerCase();
            boolean known = false;
            for (String f : AGGREGATE_FUNCTIONS) {
                if (f.equals(fn)) {
                    known = true;
                    break;
                }
            }
            if (!known) {
                throw new FormulaException("未知函数 '" + call.name() + "'");
            }
            List<Object> args = new ArrayList<>(call.args().size());
            boolean prev = inAggregate;
            inAggregate = true;
            try {
                for (Node arg : call.args()) {
                    args.add(eval(arg));
                }
            } finally {
                inAggregate = prev;
            }
            return aggregate(fn, args);
        }

        /** 聚合：把列表参数摊平成项列表，count 计非 null 项数，其余取数值后聚合 */
        private static Object aggregate(String fn, List<Object> args) {
            List<Object> items = new ArrayList<>();
            for (Object arg : args) {
                if (arg instanceof List<?> list) {
                    items.addAll(list);
                } else {
                    items.add(arg);
                }
            }
            if ("count".equals(fn)) {
                long n = 0;
                for (Object item : items) {
                    if (item != null) {
                        n++;
                    }
                }
                return n;
            }
            List<BigDecimal> numbers = new ArrayList<>();
            for (Object item : items) {
                BigDecimal bd = toNumber(item);
                if (bd != null) {
                    numbers.add(bd);
                }
            }
            if (numbers.isEmpty()) {
                return null;
            }
            return switch (fn) {
                case "sum" -> {
                    BigDecimal total = BigDecimal.ZERO;
                    for (BigDecimal n : numbers) {
                        total = total.add(n);
                    }
                    yield norm(total);
                }
                case "avg" -> {
                    BigDecimal total = BigDecimal.ZERO;
                    for (BigDecimal n : numbers) {
                        total = total.add(n);
                    }
                    BigDecimal count = BigDecimal.valueOf(numbers.size());
                    try {
                        yield norm(total.divide(count));
                    } catch (ArithmeticException e) {
                        yield norm(total.divide(count, DIVISION_SCALE, RoundingMode.HALF_UP));
                    }
                }
                case "max", "min" -> {
                    BigDecimal best = numbers.get(0);
                    for (int i = 1; i < numbers.size(); i++) {
                        BigDecimal v = numbers.get(i);
                        boolean better = "max".equals(fn) ? v.compareTo(best) > 0 : v.compareTo(best) < 0;
                        if (better) {
                            best = v;
                        }
                    }
                    yield norm(best);
                }
                default -> throw new FormulaException("未知函数 '" + fn + "'");
            };
        }

        // ===================== 基本运算 =====================

        private static Object applyOp(String op, Object left, Object right) {
            BigDecimal a = toNumber(left);
            BigDecimal b = toNumber(right);
            if (a == null || b == null) {
                return null; // 空值传染：缺失 / null / 文本不参与计算
            }
            return switch (op) {
                case "+" -> norm(a.add(b));
                case "-" -> norm(a.subtract(b));
                case "*" -> norm(a.multiply(b));
                case "/" -> {
                    if (b.signum() == 0) {
                        throw new FormulaException("除零错误：" + a + " / 0");
                    }
                    yield norm(a.divide(b, DIVISION_SCALE, RoundingMode.HALF_UP));
                }
                default -> throw new FormulaException("未知运算符 '" + op + "'");
            };
        }

        private static Object negate(Object value) {
            if (value instanceof List<?> list) {
                List<Object> out = new ArrayList<>(list.size());
                for (Object item : list) {
                    out.add(negate(item));
                }
                return out;
            }
            BigDecimal bd = toNumber(value);
            return bd == null ? null : norm(bd.negate());
        }

        /** 列运算兼容：已经是列表的按原样参与 zip，标量作为单元素广播 */
        private static List<Object> asList(Object value) {
            if (value instanceof List<?> list) {
                return new ArrayList<>(list);
            }
            List<Object> single = new ArrayList<>(1);
            single.add(value);
            return single;
        }

        /**
         * 数值化：BigDecimal / Number / 可解析数字字符串 → BigDecimal；
         * null 或不可解析文本 → null（参与方视为无效值：算术传染，聚合忽略）。
         */
        private static BigDecimal toNumber(Object value) {
            if (value instanceof BigDecimal bd) {
                return bd;
            }
            if (value instanceof Number number) {
                return new BigDecimal(number.toString());
            }
            if (value instanceof String text && !text.isBlank()) {
                try {
                    return new BigDecimal(text.trim());
                } catch (NumberFormatException e) {
                    return null;
                }
            }
            return null;
        }

        /** 归一整型显示：去掉尾零，避免 5.0 != 5、4.50000000 这类等值歧义 */
        private static BigDecimal norm(BigDecimal value) {
            BigDecimal stripped = value.stripTrailingZeros();
            return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
        }
    }
}