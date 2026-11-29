package org.flowengine.pm.application.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.pm.domain.repository.PmJobRunRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 定时任务运行守卫（20261128-chenweihua）
 * <p>
 * 依赖：StringRedisTemplate（跨实例互斥）+ PmJobRunRepository（幂等与可观测）。
 * 被依赖：PmSnapshotJob 的 5 个 @Scheduled 方法。
 * 约束：每次执行必须 begin/finish 成对；finish 必须放在 finally 语义上，否则锁不释放、当日无法重跑。
 * <p>
 * 原实现只用 SETNX 拿 2 小时日锁且从不释放：进程崩溃或任务失败后当日无法重跑，
 * 大租户执行超 2 小时还会被第二个实例并发进入。本类补三件事：
 * 1) 幂等抢占（成功后不再重跑，失败可重试）；2) 结束即释放锁（失败可当日重跑）；
 * 3) 运行记录落库（状态/耗时/错误可查，配合 PmAdminController 人工重跑）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PmJobRunner {

    /** 锁 TTL 只作兜底：正常路径由 finish 主动释放；超过 TTL 说明进程已失联，允许其他实例接管 */
    private static final Duration LOCK_TTL = Duration.ofHours(2);
    private static final int ERROR_MAX = 1_000;

    private final StringRedisTemplate stringRedisTemplate;
    private final PmJobRunRepository jobRunRepository;

    /** 抢占当日执行权；返回 false 表示今日已成功执行或已被其他实例持有 */
    public boolean begin(String jobName) {
        LocalDate today = LocalDate.now();
        String key = lockKey(jobName, today);
        Boolean locked = stringRedisTemplate.opsForValue().setIfAbsent(key, "1", LOCK_TTL);
        if (!Boolean.TRUE.equals(locked)) {
            log.info("[PmJob] {} 已被其他实例持有，跳过（key={}）", jobName, key);
            return false;
        }
        boolean claimed;
        try {
            claimed = jobRunRepository.claim(jobName, today);
        } catch (RuntimeException e) {
            release(key);
            throw e;
        }
        if (!claimed) {
            release(key);
            log.info("[PmJob] {} 今日已成功执行，跳过", jobName);
            return false;
        }
        return true;
    }

    /** 落执行结果并释放锁；error 为 null 记 success，否则记 failed（下次调度自动重试） */
    public void finish(String jobName, Throwable error) {
        LocalDate today = LocalDate.now();
        try {
            jobRunRepository.finish(jobName, today, error == null ? "success" : "failed", describe(error));
        } catch (RuntimeException e) {
            log.error("[PmJob] {} 运行记录写入失败（不影响业务数据）", jobName, e);
        } finally {
            release(lockKey(jobName, today));
        }
    }

    /** 人工重跑：把当日记录置为 failed，下一次调度（或立即调用）即可重新执行 */
    public int rerun(String jobName, LocalDate date) {
        LocalDate target = date == null ? LocalDate.now() : date;
        int rows = jobRunRepository.reset(jobName, target);
        release(lockKey(jobName, target));
        return rows;
    }

    public List<Map<String, Object>> recent(int days) {
        int span = days <= 0 ? 7 : Math.min(days, 90);
        return jobRunRepository.recent(LocalDate.now().minusDays(span), 200);
    }

    private void release(String key) {
        try {
            stringRedisTemplate.delete(key);
        } catch (RuntimeException e) {
            log.warn("[PmJob] 释放锁失败，等待 TTL 过期 key={}", key, e);
        }
    }

    private String describe(Throwable error) {
        if (error == null) {
            return null;
        }
        String msg = error.getClass().getSimpleName() + ": " + (error.getMessage() == null ? "" : error.getMessage());
        return msg.length() > ERROR_MAX ? msg.substring(0, ERROR_MAX) : msg;
    }

    private String lockKey(String jobName, LocalDate date) {
        return "pm:job:" + jobName + ":" + date;
    }
}
