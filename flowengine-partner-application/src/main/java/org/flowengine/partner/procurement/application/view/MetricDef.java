package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 指标字典项（契约 06 卷 §6.7，附录 A MetricDef）。20261117-chenweihua：28 项静态硬编码（不建表），
 * 点指标名打开定义/计算式/来源/频率/责任人/分组。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class MetricDef {

    private String key;
    private String name;
    private String definition;
    private String formula;
    private String source;
    private String frequency;
    private String owner;
    private String group;
}