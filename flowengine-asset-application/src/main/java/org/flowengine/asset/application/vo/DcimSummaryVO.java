package org.flowengine.asset.application.vo;

import lombok.Data;

/** 机房大屏汇总。为什么单独成类：多表聚合结果不属于任何单表 VO。 */
@Data
public class DcimSummaryVO {
    private long deviceCount;
    private long alertOpenCount;
    private long alertClosedCount;
    private long rackCount;
    private long monitorCount;
    private String pue;
}
