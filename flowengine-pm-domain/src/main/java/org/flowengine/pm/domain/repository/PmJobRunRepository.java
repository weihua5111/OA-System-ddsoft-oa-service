package org.flowengine.pm.domain.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * PM 定时任务运行记录仓储（20261128-chenweihua）
 * <p>
 * 职责：抢占当日分片执行权、落执行结果、供运维重跑与观测。
 * 约束：唯一键 (job_name, run_date, shard_no) 由 pm_job_run 保证，抢占必须是原子的 upsert。
 */
public interface PmJobRunRepository {

    /** 抢占执行权；返回 true 表示本次可执行（首次或上次失败重试） */
    boolean claim(String jobName, LocalDate runDate);

    /** 落执行结果；status 取值 running/success/failed/partial */
    void finish(String jobName, LocalDate runDate, String status, String error);

    /** 重置为失败以便重跑；返回受影响行数 */
    int reset(String jobName, LocalDate runDate);

    /** 最近运行记录（运维看板） */
    List<Map<String, Object>> recent(LocalDate from, int limit);
}
