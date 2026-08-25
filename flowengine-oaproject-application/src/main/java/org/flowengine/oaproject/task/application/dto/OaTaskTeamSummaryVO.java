package org.flowengine.oaproject.task.application.dto;

import java.util.List;

/**
 * 团队周报汇总 VO（B-P1-05）
 *
 * @param userId       汇报人ID(createBy)
 * @param userName     汇报人姓名（当前不解析，由前端映射）
 * @param workDate     汇报归属周期(YYYY-MM-DD 或 YYYY-Www)
 * @param reportCount  该周期汇报条数
 * @param reviewedCount 已批阅条数
 * @param reports      该周期汇报明细
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskTeamSummaryVO(
        Long userId,
        String userName,
        String workDate,
        long reportCount,
        long reviewedCount,
        List<OaTaskReportVO> reports
) {
}