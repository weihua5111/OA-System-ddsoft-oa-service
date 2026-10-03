package org.flowengine.avue.application.formula;

/**
 * 20261003-chenweihua：G4 公式字段配置模型
 * <p>
 * 意图：一个公式字段的完整配置。来源是 avue option_json 的列扩展位
 * （见 FormulaColumnParser）：列上挂 {@code formula: { expression, materialized }}，
 * expression 是表达式，materialized 表示是否把计算结果物化落库（可选物化列）。
 */
public record FormulaColumn(String prop, String expression, boolean materialized) {
}