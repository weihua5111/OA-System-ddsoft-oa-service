package org.flowengine.reservation.application.job;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.reservation.application.service.StatSnapshotApplicationService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * 统计快照定时任务。
 * 20261007-chenweihua：P5。hourly 每小时刷当日（BI 近实时曲线），
 * daily 每天 01:10 补算昨日（跨日最终口径，留 10 分钟错峰避免与整点任务抢锁）。
 * upsert 幂等，任务重跑/补跑无副作用。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StatSnapshotJob {

    private final StatSnapshotApplicationService snapshotService;

    /** 每小时整点后 5 分钟：当日小时快照 */
    @Scheduled(cron = "0 5 * * * *")
    public void hourly() {
        int rows = snapshotService.generateHourly(LocalDate.now());
        log.debug("小时快照完成，落库 {} 行", rows);
    }

    /** 每天 01:10：昨日日快照（最终口径） */
    @Scheduled(cron = "0 10 1 * * *")
    public void daily() {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        int rows = snapshotService.generateDaily(yesterday, yesterday);
        log.info("日快照完成 {}，落库 {} 行", yesterday, rows);
    }

    /** 启动后 1 分钟补算昨日：服务重启跨过 01:10 窗口也能补上（幂等） */
    @Scheduled(initialDelay = 60 * 1000, fixedDelay = Long.MAX_VALUE)
    public void bootstrapDaily() {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        snapshotService.generateDaily(yesterday, yesterday);
    }
}
