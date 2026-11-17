package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.procurement.application.view.CockpitSnapshot;
import org.flowengine.partner.procurement.application.view.LabelValue;
import org.flowengine.partner.procurement.application.view.MetricDef;

import java.util.List;

/**
 * 采购驾驶舱与指标服务（契约 06 卷 §6.7，内部看板 + 对外公开看板共用）。
 * 20261117-chenweihua：一次性快照后端一次算全 8 组；指标字典 28 项；阶段漏斗累计口径；五分类项目数。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
public interface TenderCockpitService {

    CockpitSnapshot snapshot();

    List<MetricDef> dictionary();

    List<LabelValue> stageFunnel();

    List<LabelValue> categoryDistribution();
}