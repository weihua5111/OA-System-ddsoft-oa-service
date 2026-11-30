package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

/**
 * 驾驶舱一次性快照（契约 06 卷 §6.7，附录 A CockpitSnapshot）。
 * 页面只消费这一份快照，后端一次算全 8 组（overview/categories/trend/efficiency/
 * process/supplier/risk/identity），禁止页面多处重复计算。
 *
 */
@Data
@Accessors(chain = true)
public class CockpitSnapshot {

    private OverviewMetrics overview = new OverviewMetrics();
    private List<CategoryMetric> categories = new ArrayList<>();
    private List<TrendPoint> trend = new ArrayList<>();
    private EfficiencyMetrics efficiency = new EfficiencyMetrics();
    private ProcessMetrics process = new ProcessMetrics();
    private SupplierMetric supplier = new SupplierMetric();
    private RiskMetric risk = new RiskMetric();
    private IdentityMetric identity = new IdentityMetric();
}