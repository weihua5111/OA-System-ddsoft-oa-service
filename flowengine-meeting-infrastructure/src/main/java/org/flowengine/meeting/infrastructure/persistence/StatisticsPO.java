package org.flowengine.meeting.infrastructure.persistence;

import lombok.Data;

/**
 * 统计看板聚合结果承接 PO。
 *
 * <p>列别名一律小写下划线（PG 把未加引号别名折叠成小写），依赖全局
 * mapUnderscoreToCamelCase=true 映射到驼峰字段；与 HrEmployeeProjectionMapper 同一套约定。</p>
 */
@Data
public class StatisticsPO {

    private Long total;
    private Long published;
    private Long ongoing;
    private Long completed;
    private Long today;
    private Long rooms;
    private Long roomsEnabled;
    private Long todayReservations;
    private Long pendingTasks;
    private Long overdueTasks;
    private Long signins;
    private Double closeRate;
}
