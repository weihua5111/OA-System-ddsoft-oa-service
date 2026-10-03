package org.flowengine.avue.application.formula;

import java.util.AbstractMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * 20261003-chenweihua：G4 公式字段级联计算器（纯静态工具、无状态）
 * <p>
 * 意图：一次计算一行数据上的一组公式字段（prop → 表达式），并处理三类场景——
 * 1. 级联：表达式可以引用其他公式字段（净额 = 金额 * 折扣，金额 = 单价 * 数量），
 *    依赖字段按需递归求解，与配置顺序无关；
 * 2. 循环引用与自引用：DFS 访问栈检测，命中即抛 FormulaException，
 *    防止计算死循环 / 栈溢出（配置层错误必须尽早暴露）；
 * 3. 只写配置了公式的字段，其余行数据原样保留，不动现有功能。
 * <p>
 * 结果语义：计算值统一写入行数据；缺失依赖 / 非数值由 FormulaEngine 空值传染为 null，
 * 该字段照样落 null（前端显示为空，不误算）。表达式为空视为配置错误，直接报错。
 */
public final class FormulaFieldCalculator {

    private FormulaFieldCalculator() {
    }

    /**
     * 计算整行：为每个公式字段求解并写回 row。
     *
     * @param row      单行数据（可变），非公式字段不会被触碰
     * @param formulas 公式配置：prop → 表达式；不允许 null（用空 Map 表示无配置）
     */
    public static void calculate(Map<String, Object> row, Map<String, String> formulas) {
        if (row == null || formulas == null || formulas.isEmpty()) {
            return;
        }
        // result 存本轮已求解的公式字段值：calculate 内既当缓存也当「已算」标记
        Map<String, Object> result = new java.util.HashMap<>(formulas.size());
        for (String prop : formulas.keySet()) {
            solve(prop, row, formulas, new LinkedHashSet<>(), result);
        }
        row.putAll(result);
    }

    /**
     * 深度优先求解单个公式字段；被依赖的公式字段（表达式里引用到）会递归触发。
     * visiting 是当前 DFS 访问栈，用于环检测；result 是已求解缓存。
     */
    private static void solve(String prop, Map<String, Object> row, Map<String, String> formulas,
                              LinkedHashSet<String> visiting, Map<String, Object> result) {
        if (result.containsKey(prop)) {
            return;
        }
        if (!formulas.containsKey(prop)) {
            return; // 普通字段：值由行数据提供，无需计算
        }
        if (!visiting.add(prop)) {
            throw new FormulaException("检测到循环引用：" + visiting + " -> " + prop);
        }
        String expression = formulas.get(prop);
        if (expression == null || expression.isBlank()) {
            throw new FormulaException("公式字段 '" + prop + "' 表达式为空");
        }
        Object value = FormulaEngine.evaluate(expression, dynamicContext(row, formulas, visiting, result));
        visiting.remove(prop);
        result.put(prop, value);
    }

    /**
     * 动态上下文：FormulaEngine 只认 Map，这里把它包装成「按需解析」——
     * get(name) 命中已求值公式字段 → 直接返回；命中未求解的公式字段 → 递归求解；
     * 其余字段从行数据取值。entrySet 无需实现（引擎只走 get）。
     */
    private static Map<String, Object> dynamicContext(Map<String, Object> row, Map<String, String> formulas,
                                                      LinkedHashSet<String> visiting, Map<String, Object> result) {
        return new AbstractMap<>() {
            @Override
            public Object get(Object key) {
                String name = (String) key;
                if (result.containsKey(name)) {
                    return result.get(name);
                }
                if (formulas.containsKey(name)) {
                    solve(name, row, formulas, visiting, result);
                    return result.get(name);
                }
                return row.get(name);
            }

            @Override
            public Set<Entry<String, Object>> entrySet() {
                return Set.of();
            }
        };
    }
}