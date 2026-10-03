package org.flowengine.avue.application.formula;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 20261003-chenweihua：G4 公式字段配置解析器（纯函数、无状态）
 * <p>
 * 意图：从 avue option_json 的 column[]（List&lt;Map&gt;）里挑出带公式扩展位的列，
 * 映射为 FormulaColumn 列表。配置位约定（与表格列平级）：
 * <pre>{ "prop": "amount", "label": "金额", "formula": { "expression": "price * quantity", "materialized": true } }</pre>
 * 无 formula 扩展位的列直接忽略，不与现有列配置体系冲突；
 * 有扩展位但结构非法（prop 缺失 / expression 缺失或为空 / formula 不是对象）
 * 抛 FormulaException，让配置错误在上线前暴露。
 */
public final class FormulaColumnParser {

    private FormulaColumnParser() {
    }

    /**
     * 解析列配置列表。
     *
     * @param columns avue option_json.column[] 的原始列表；null 视为无配置
     * @return 公式列（保持声明顺序）
     */
    public static List<FormulaColumn> parse(List<Map<String, Object>> columns) {
        List<FormulaColumn> result = new ArrayList<>();
        if (columns == null) {
            return result;
        }
        for (Map<String, Object> column : columns) {
            Object formulaValue = column.get("formula");
            if (formulaValue == null) {
                continue; // 普通列：不属于 G4 范围，原样放行
            }
            if (!(formulaValue instanceof Map<?, ?> formula)) {
                throw new FormulaException("列 '" + column.get("prop") + "' 的 formula 配置必须是对象");
            }
            Object prop = column.get("prop");
            Object expression = formula.get("expression");
            if (prop == null || String.valueOf(prop).isBlank()) {
                throw new FormulaException("公式列缺少 prop");
            }
            if (expression == null || String.valueOf(expression).isBlank()) {
                throw new FormulaException("公式列 '" + prop + "' 缺少表达式 expression");
            }
            Object materialized = formula.get("materialized");
            result.add(new FormulaColumn(String.valueOf(prop),
                    String.valueOf(expression),
                    Boolean.TRUE.equals(materialized)));
        }
        return result;
    }
}