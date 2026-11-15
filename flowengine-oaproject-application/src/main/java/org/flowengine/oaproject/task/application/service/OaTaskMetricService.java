package org.flowengine.oaproject.task.application.service;

import java.util.List;
import java.util.Map;

/**
 * 任务度量服务（P2-10：燃尽/累积流/周期时间/逾期分布）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskMetricService {

    /** 生成当日快照（全局 project_id=0 + 各项目），定时 job 调用 */
    int snapshotDaily();

    /** 燃尽：近 N 天每日剩余任务数与剩余工时 */
    List<Map<String, Object>> burndown(Long projectId, int days);

    /** 累积流：近 N 天每日各状态存量 */
    List<Map<String, Object>> cumulativeFlow(Long projectId, int days);

    /** 周期时间：已完成任务的平均/最长完成周期（天） */
    Map<String, Object> cycleTime(Long projectId);

    /** 逾期分布：按负责人/按项目聚合逾期任务数 */
    Map<String, Object> overdueDistribution(Long projectId);
}