package org.flowengine.audit.application.dto.dashboard;

import lombok.Data;
import org.flowengine.audit.domain.model.stat.TrendPoint;

import java.util.List;

/**
 * 看板趋势（近 N 个月，无数据月份补 0）。
 */
@Data
public class DashboardTrendDto {

    /** 返回的月份个数（参数 months，默认 12） */
    private int months;

    private List<TrendPoint> points;
}
