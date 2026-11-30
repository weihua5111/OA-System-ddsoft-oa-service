package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 工作台统计聚合出参。
 * 仪表盘首屏的概览/漏斗/排名/六条趋势共用同一权限与统计口径，
 * 拆成八个端点会让浏览器同域并发排队；一次返回后由前端按原字段消费，不下发列表类数据。
 */
@Data
@Schema(description = "工作台统计聚合")
public class CrmDashboardBundleVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "经营概览")
    private CrmDashboardVO dashboard;

    @Schema(description = "销售漏斗")
    private List<CrmFunnelVO> funnel;

    @Schema(description = "销售排名")
    private List<CrmRankVO> rank;

    /** key 为指标 code（newCustomer / newLead / newOpportunity / newOrder / dealAmount / received） */
    @Schema(description = "月度趋势，按指标 code 分组")
    private Map<String, List<CrmBizComprehensiveVO>> trends;
}
