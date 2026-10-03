package org.flowengine.avue.application.summary;

import org.flowengine.avue.application.formula.FormulaException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 20261003-chenweihua：G4 汇总聚合器（纯静态工具、无状态）
 * <p>
 * 意图：把「一列值」收敛为展示值，语义与 FormulaEngine 聚合保持同口径：
 * null 与非数值忽略；全部无效 sum/avg/max/min 返回 null、count 返回 0；
 * 除法优先精确整除，除不尽时固定 8 位小数 HALF_UP。
 * 物理列全量汇总走 SQL（AvueDataService 组装），公式列/当前页用本聚合器内存计算，
 * 两类来源共用同一语义，避免页内合计与全量合计口径漂移。
 */
public final class SummaryAggregator {

    /** 平均/求和中除法的小数位（与 FormulaEngine 保持一致） */
    private static final int DIVISION_SCALE = 8;

    private SummaryAggregator() {
    }

    /**
     * 聚合一列值。
     *
     * @param func   sum/avg/max/min/count（其它值抛错）
     * @param values 列值，元素可为数值 / 可解析数字字符串 / null / 文本
     * @return BigDecimal（sum/avg/max/min）或 Long（count）；无有效值时为 null（count 为 0L）
     */
    public static Object aggregate(String func, List<?> values) {
        long nonNullCount = 0;
        long numericCount = 0;
        BigDecimal sum = BigDecimal.ZERO;
        BigDecimal max = null;
        BigDecimal min = null;
        for (Object item : values) {
            if (item != null) {
                nonNullCount++; // count 语义：与 FormulaEngine 一致，非 null 项即计数
            }
            BigDecimal number = toNumber(item);
            if (number == null) {
                continue; // null 与文本不参与数值聚合
            }
            numericCount++;
            sum = sum.add(number);
            if (max == null || number.compareTo(max) > 0) {
                max = number;
            }
            if (min == null || number.compareTo(min) < 0) {
                min = number;
            }
        }
        return switch (func) {
            case "count" -> nonNullCount;
            case "sum" -> numericCount == 0 ? null : norm(sum);
            case "max" -> norm(max);
            case "min" -> norm(min);
            case "avg" -> {
                if (numericCount == 0) {
                    yield null;
                }
                BigDecimal denominator = BigDecimal.valueOf(numericCount);
                try {
                    yield norm(sum.divide(denominator));
                } catch (ArithmeticException e) {
                    yield norm(sum.divide(denominator, DIVISION_SCALE, RoundingMode.HALF_UP));
                }
            }
            default -> throw new FormulaException("汇总函数不支持: " + func);
        };
    }

    /** 数值化：BigDecimal / Number / 可解析数字字符串 → BigDecimal，其余 → null */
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

    /** 去尾零，避免 5.0 != 5 这类展示歧义 */
    private static BigDecimal norm(BigDecimal value) {
        BigDecimal stripped = value.stripTrailingZeros();
        return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
    }
}