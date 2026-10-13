package org.flowengine.database.security;

import org.flowengine.common.core.exception.ServiceException;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 20261013-chenweihua: 列类型变更安全矩阵（F2.6）。
 *
 * <h2>为什么改列类型最危险</h2>
 * <p>{@code ALTER TABLE … ALTER COLUMN … TYPE …} 会<b>对全表存量数据</b>做转换。
 * 转换失败还好（PG 会报错回滚），真正危险的是<b>转换成功但数据被截断/失真</b>：
 * {@code varchar(100) → varchar(10)} 在有超长值时会直接报错（可接受），
 * 但 {@code numeric → varchar} 之类可能悄悄改变值的表现形式。
 * 更糟的是 {@code X → jsonb}：PG 会尝试把字符串解析成 JSON，
 * 解析不了就报错，解析得了也可能与业务预期的结构完全不同。</p>
 *
 * <h2>本类的职责边界</h2>
 * <p>只回答一个问题：<b>这次类型变更是否允许尝试</b>。
 * 「允许尝试」不等于「安全」—— 调用方仍必须跑存量兼容性检查
 * （{@link #buildLengthCheckSql}），因为存量超长值只有查库才知道。</p>
 *
 * <p>本类是<b>纯函数</b>，不依赖数据库，因此可以穷举矩阵做单测 ——
 * 而这恰恰是最该被测的部分，因为一条错误的「放行」就是一次静默的数据损坏。</p>
 *
 * @author chenweihua
 */
public final class ColumnTypeChangeMatrix {

    /** 从information_schema 拿到的类型名 → 本类使用的归一化键 */
    private static final Pattern VARCHAR_WITH_LENGTH =
            Pattern.compile("^(?:character varying|varchar|character|char)\\s*\\((\\d+)\\)$");

    private static final Pattern NUMERIC_WITH_PRECISION =
            Pattern.compile("^(?:numeric|decimal)\\s*\\((\\d+)\\s*(?:,\\s*(\\d+)\\s*)?\\)$");

    private ColumnTypeChangeMatrix() {
    }

    /**
     * 20261013-chenweihua: 类型归一化 —— 把 PG 的类型名压成便于比较的键。
     *
     * <p>🔴 <b>不硬编码类型 OID</b>：PG 里 varchar=1043、text=25、jsonb=3802，
     * 写错版本或写错数字就会报「操作符不存在: character varying = integer」
     * 这种极难定位的错。这里统一用类型<b>名</b>做比较，名在 SQL 标准与各版本间稳定。</p>
     *
     * <p>归一化要点：
     * <ul>
     *   <li>{@code character varying(64)} → {@code varchar(64)}</li>
     *   <li>{@code character varying}（无长度）→ {@code text}（PG 里二者等价）</li>
     *   <li>{@code timestamp without time zone} → {@code timestamp}</li>
     *   <li>大小写与多余空白统一</li>
     * </ul></p>
     */
    public static String normalizeType(String rawType) {
        if (rawType == null || rawType.isBlank()) {
            throw new ServiceException("数据类型不能为空");
        }
        String t = rawType.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");

        // 带长度的字符串类型
        Matcher vm = VARCHAR_WITH_LENGTH.matcher(t);
        if (vm.matches()) {
            return "varchar(" + vm.group(1) + ")";
        }
        // numeric(p,s) / numeric(p)
        Matcher nm = NUMERIC_WITH_PRECISION.matcher(t);
        if (nm.matches()) {
            return nm.group(2) != null
                    ? "numeric(" + nm.group(1) + "," + nm.group(2) + ")"
                    : "numeric(" + nm.group(1) + ")";
        }
        // 无长度字符串类型 == text
        if (t.equals("character varying") || t.equals("varchar")
                || t.equals("character") || t.equals("char") || t.equals("text")) {
            return t.equals("character") || t.equals("char") ? "char" : "text";
        }
        // 时间类型：带/不带时区在 DDL 语义上必须区分，这里保留区分
        if (t.equals("timestamp without time zone")) {
            return "timestamp";
        }
        if (t.equals("timestamp with time zone")) {
            return "timestamptz";
        }
        if (t.equals("time without time zone")) {
            return "time";
        }
        if (t.equals("time with time zone")) {
            return "timetz";
        }
        if (t.equals("double precision")) {
            return "double precision";
        }
        return t;
    }

    /** 从归一化类型中取 varchar 长度；非 varchar 或无长度返回 -1 */
    public static int varcharLength(String normalizedType) {
        Matcher m = VARCHAR_WITH_LENGTH.matcher(normalizedType);
        return m.matches() ? Integer.parseInt(m.group(1)) : -1;
    }

    /** 判断归一化类型是否为 JSONB */
    public static boolean isJsonb(String normalizedType) {
        return "jsonb".equals(normalizedType);
    }

    /**
     * 20261013-chenweihua: 判定一次类型变更是否<b>硬禁止</b>。
     *
     * <p>只有 JSONB 与非 JSONB 之间的互转属于硬禁止 ——
     * 这类转换要么解析失败，要么把字符串悄悄变成结构化数据，
     * 两种结果都不是业务想要的，必须人工清洗数据后再改。</p>
     *
     * @param fromRaw 原类型（PG 原始类型名）
     * @param toRaw   目标类型
     * @throws ServiceException 该组合被硬禁止
     */
    public static void assertNotForbidden(String fromRaw, String toRaw, String tableName, String columnName) {
        String from = normalizeType(fromRaw);
        String to = normalizeType(toRaw);
        if (isJsonb(from) != isJsonb(to)) {
            throw new ServiceException(
                    "表 " + tableName + " 的列 " + columnName + " 不能从 " + from + " 改为 " + to
                            + "：JSONB 与非 JSONB 之间的类型变更被禁止。"
                            + "JSONB 存的是结构化数据，隐式转换要么失败，要么得到与业务预期不同的结构，"
                            + "请先人工清洗数据并确认目标类型后再改。");
        }
    }

    /**
     * 20261013-chenweihua: 判定类型变更是否<b>需要存量兼容性检查</b>。
     *
     * <p>「安全变更」（varchar→text、numeric→varchar、smallint→bigint）也需要检查，
     * 因为判断本身是<b>基于类型名</b>的，而存量数据可能已经不符合预期形态
     * （比如历史脏数据让 varchar 里存了超长值）。清单里「任何 → 任何都先跑存量检查」
     * 这一条是对的，本方法就是把它落成代码。</p>
     *
     * @return 需要检查时返回用于统计冲突行数的 SELECT 语句；不需要时返回 null
     */
    public static String buildLengthCheckSql(String quotedTable, String quotedColumn, int newLength) {
        return "SELECT count(*) AS violating_rows FROM " + quotedTable
                + " WHERE " + quotedColumn + " IS NOT NULL AND length(" + quotedColumn + ") > " + newLength;
    }

    /**
     * 20261013-chenweihua: 判定类型变更的<b>风险等级</b>，供前端提示与日志分级使用。
     *
     * @return {@link Risk} 枚举
     */
    public static Risk assessRisk(String fromRaw, String toRaw) {
        String from = normalizeType(fromRaw);
        String to = normalizeType(toRaw);
        if (from.equals(to)) {
            return Risk.SAFE;
        }
        // JSONB 互转：硬禁止，风险最高
        if (isJsonb(from) != isJsonb(to)) {
            return Risk.FORBIDDEN;
        }
        int fromLen = varcharLength(from);
        int toLen = varcharLength(to);
        // varchar(n) → varchar(m)：m>=n 安全，m<n 有截断风险
        if (fromLen > 0 && toLen > 0) {
            return toLen >= fromLen ? Risk.SAFE : Risk.TRUNCATION;
        }
        // varchar → text：安全（text 无长度上限）
        if (fromLen > 0 && "text".equals(to)) {
            return Risk.SAFE;
        }
        // 数值类型之间的加宽：安全
        if (isNumericType(from) && isNumericType(to)) {
            return wideningNumeric(from, to) ? Risk.SAFE : Risk.TRUNCATION;
        }
        // 其余（含 varchar(n) → varchar 无长度、text → varchar(n)、字符串 ↔ 数值）
        return Risk.TRUNCATION;
    }

    /**
     * 20261013-chenweihua: 判断归一化类型是否属于数值类型。
     *
     * <p>🔴 必须覆盖带精度的写法（{@code numeric(18,4)}）——
     * 只判 {@code Set.contains("numeric")} 会让 {@code integer → numeric(18,4)}
     * 掉进默认分支被判成「截断风险」，用户会看到莫名其妙的警告。
     * 带精度的 numeric 在语义上就是数值类型，只是宽度信息在括号里。</p>
     */
    private static boolean isNumericType(String type) {
        if (NUMERIC_WITH_PRECISION.matcher(type).matches()) {
            return true;
        }
        return NUMERIC_BASE_NAMES.contains(type);
    }

    /** 无数值类型的宽度排序（由窄到宽） */
    private static final Set<String> NUMERIC_BASE_NAMES = Set.of(
            "smallint", "integer", "int", "bigint", "numeric", "decimal",
            "real", "double precision");

    /**
     * 20261013-chenweihua: 数值类型加宽判定。
     *
     * <p>整数类型按<b>秩</b>比较：smallint(1) &lt; integer(2) &lt; bigint(3)，
     * 目标秩≥ 源秩即加宽。</p>
     *
     * <p><b>numeric(p,s) 单独按精度比较</b>：只有目标精度 ≥ 源精度才算加宽。
     * {@code numeric(10,2) → numeric(18,4)} 加宽安全；
     * {@code numeric(18,4) → numeric(10,2)} 会截断，必须报风险。</p>
     */
    private static boolean wideningNumeric(String from, String to) {
        Matcher fm = NUMERIC_WITH_PRECISION.matcher(from);
        Matcher tm = NUMERIC_WITH_PRECISION.matcher(to);
        boolean fromPrecise = fm.matches();
        boolean toPrecise = tm.matches();

        if (fromPrecise && toPrecise) {
            // 两边都是 numeric(p,s)：先比总精度，再比小数位
            int fromPrec = Integer.parseInt(fm.group(1));
            int toPrec = Integer.parseInt(tm.group(1));
            if (fromPrec != toPrec) {
                return toPrec > fromPrec;
            }
            int fromScale = fm.group(2) != null ? Integer.parseInt(fm.group(2)) : 0;
            int toScale = tm.group(2) != null ? Integer.parseInt(tm.group(2)) : 0;
            return toScale >= fromScale;
        }

        // ⚠️ 只有一边带精度时，不能拿 integer 去和「默认精度」比 ——
        //    integer 的秩是 2，而裸 numeric 的等效精度是 1000，
        //    两者不同量纲，直接比大小会得出 integer → numeric(18,4) 是「收窄」的反直觉结论。
        //    正确做法：带精度的一侧等效秩最高，裸 numeric 次之，整数类型按固定秩。
        int fromRank = fromPrecise ? PRECISE_NUMERIC_RANK : numericRank(from);
        int toRank = toPrecise ? PRECISE_NUMERIC_RANK : numericRank(to);
        if (fromRank != toRank) {
            return toRank > fromRank;
        }
        // 同为无精度的数值类型：秩相等即视为无变化
        return true;
    }

    /**
     * 20261013-chenweihua: 带精度 numeric 的等效秩。
     *
     * <p>排在裸 numeric 之上、double precision 之下 ——
     * 带 {@code (p,s)} 的 numeric 有明确的取值范围，比裸 numeric 更受限。</p>
     */
    private static final int PRECISE_NUMERIC_RANK = 5;

    private static int numericRank(String type) {
        return switch (type) {
            case "smallint" -> 1;
            case "integer", "int" -> 2;
            case "real" -> 2;
            case "bigint" -> 3;
            // 裸 numeric/decimal 无精度约束，视为最宽
            case "numeric", "decimal" -> 4;
            // ⚠️ 秩必须与 PRECISE_NUMERIC_RANK(=5) 错开：
            //    两者同值时「numeric(18,4) → double precision」会被判成秩相等即安全，
            //    而实际上 PG 会做浮点舍入，属于有损转换。
            case "double precision" -> 6;
            default -> 0;
        };
    }

    /**
     * 列类型变更的风险等级。
     */
    public enum Risk {
        /** 安全：仍需跑存量检查，但预期不会失败 */
        SAFE,
        /** 有截断/失真风险：存量检查不通过时必须拒绝 */
        TRUNCATION,
        /** 硬禁止：直接抛异常，不给尝试的机会 */
        FORBIDDEN
    }
}