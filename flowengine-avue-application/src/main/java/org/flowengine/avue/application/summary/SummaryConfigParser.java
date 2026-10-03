package org.flowengine.avue.application.summary;

import org.flowengine.avue.application.formula.FormulaException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20261003-chenweihua：G4 汇总列配置解析器（纯函数、无状态）
 * <p>
 * 意图：从 avue option_json 的 column[] 里挑出带汇总扩展位的列，
 * 映射为 SummaryColumn。配置位约定：{@code { "prop": "amount", "summary": "sum" }}。
 * 聚合函数白名单 sum/avg/count/max/min；无 summary 扩展位的列忽略；
 * 白名单之外的值抛错（大小写敏感，防配置笔误造成汇总静默缺失）。
 */
public final class SummaryConfigParser {

    /** 支持的内存/SQL 聚合函数白名单 */
    public static final Set<String> SUPPORTED = Set.of("sum", "avg", "count", "max", "min");

    private SummaryConfigParser() {
    }

    /**
     * 解析列配置列表。
     *
     * @param columns avue option_json.column[] 的原始列表；null 视为无配置
     * @return 汇总列（保持声明顺序）
     */
    public static List<SummaryColumn> parse(List<Map<String, Object>> columns) {
        List<SummaryColumn> result = new ArrayList<>();
        if (columns == null) {
            return result;
        }
        for (Map<String, Object> column : columns) {
            Object summary = column.get("summary");
            if (summary == null) {
                continue; // 普通列：不属于汇总范围
            }
            String func = String.valueOf(summary);
            if (!SUPPORTED.contains(func)) {
                throw new FormulaException("列 '" + column.get("prop") + "' 的汇总函数不支持: " + func
                        + "（可选: " + SUPPORTED + "）");
            }
            result.add(new SummaryColumn(String.valueOf(column.get("prop")), func));
        }
        return result;
    }
}