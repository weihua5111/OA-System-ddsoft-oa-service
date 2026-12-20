package org.flowengine.meeting.application.vo;

import lombok.Data;

/**
 * 统计看板。口径权威 = 前端 store.stats，字段逐项对齐。
 */
@Data
public class StatisticsVO {

    private long total;
    private long published;
    private long ongoing;
    private long completed;
    private long today;
    private long rooms;
    private long roomsEnabled;
    private long todayReservations;
    private long pendingTasks;
    private long overdueTasks;
    private long signins;
    private double closeRate;
}
