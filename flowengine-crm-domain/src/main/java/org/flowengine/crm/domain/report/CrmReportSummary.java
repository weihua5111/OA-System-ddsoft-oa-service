package org.flowengine.crm.domain.report;

import lombok.Data;

/**
 * 通用报表顶部统计条的一项。
 *
 * <p>20261030-chenweihua：前端按 <b>label</b> 从统计条里取值
 * （{@code summary[item.label] = item.value}），所以 label 必须与前端定义表的
 * {@code stats[].label} 逐字一致；value 必须是 JSON number ——
 * 前端拿到字符串会原样显示，不走金额 / 百分比格式化。
 */
@Data
public class CrmReportSummary {

    /** 统计项名称（与前端定义表逐字一致） */
    private String label;

    /** 统计项取值 */
    private Object value;

    /** 单位（¥ / % / 条…），后端给，前端只负责拼接 */
    private String unit;

    public CrmReportSummary() {
    }

    public CrmReportSummary(String label, Object value, String unit) {
        this.label = label;
        this.value = value;
        this.unit = unit;
    }
}
