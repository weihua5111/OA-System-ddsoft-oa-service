package org.flowengine.reservation.application.job;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.reservation.domain.repository.FeRsvCredentialRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 凭证过期任务。
 * 20261007-chenweihua：P5。过了 validTo 的在用凭证批量置 expired——
 * 不依赖核验时兜底判断（核验会拒，但状态不落库会让管理端筛选/BI 统计口径失真）。
 * 每 10 分钟一次：凭证过期是分钟级容忍的业务，没必要秒级扫表。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CredentialTokenJob {

    private final FeRsvCredentialRepository credentialRepository;

    /** 每 10 分钟：把过了 validTo 的 issued/active 凭证置 expired */
    @Scheduled(fixedDelay = 10 * 60 * 1000, initialDelay = 30 * 1000)
    public void expireOverdue() {
        int rows = credentialRepository.expireOverdue(java.time.LocalDateTime.now());
        if (rows > 0) {
            log.info("凭证过期任务：本批置 expired {} 张", rows);
        }
    }
}
