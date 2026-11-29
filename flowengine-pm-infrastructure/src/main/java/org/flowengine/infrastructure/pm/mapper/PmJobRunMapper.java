package org.flowengine.infrastructure.pm.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * pm_job_run Mapper（20261128-chenweihua）
 * <p>
 * 抢占用 INSERT ... ON CONFLICT DO UPDATE ... WHERE status <> 'success'：
 * 已成功的当日任务不会被重跑，失败任务可被下一次调度或人工重跑接管。
 */
@Mapper
public interface PmJobRunMapper {

    @Insert("""
            INSERT INTO pm_job_run (id, job_name, run_date, shard_no, status, started_at)
            VALUES (#{id}, #{jobName}, #{runDate}, 0, 'running', now())
            ON CONFLICT (job_name, run_date, shard_no) DO UPDATE
               SET status = 'running',
                   attempt = pm_job_run.attempt + 1,
                   started_at = now(),
                   finished_at = null,
                   error = null
             WHERE pm_job_run.status <> 'success'
            """)
    int claim(@Param("id") Long id, @Param("jobName") String jobName, @Param("runDate") LocalDate runDate);

    @Update("""
            UPDATE pm_job_run
               SET status = #{status}, error = #{error}, finished_at = now()
             WHERE job_name = #{jobName} AND run_date = #{runDate} AND shard_no = 0
            """)
    int finish(@Param("jobName") String jobName, @Param("runDate") LocalDate runDate,
               @Param("status") String status, @Param("error") String error);

    @Update("UPDATE pm_job_run SET status = 'failed' WHERE job_name = #{jobName} AND run_date = #{runDate}")
    int reset(@Param("jobName") String jobName, @Param("runDate") LocalDate runDate);

    @Select("""
            SELECT job_name AS "jobName", run_date AS "runDate", status, attempt,
                   started_at AS "startedAt", finished_at AS "finishedAt", error
              FROM pm_job_run
             WHERE run_date >= #{from}
             ORDER BY started_at DESC
             LIMIT #{limit}
            """)
    List<Map<String, Object>> recent(@Param("from") LocalDate from, @Param("limit") int limit);
}
