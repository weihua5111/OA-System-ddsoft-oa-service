package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.business.service.SysDatabaseBackupService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Checks persisted backup settings once per minute and runs due full backups. */
@Component
@RequiredArgsConstructor
public class SysDatabaseBackupScheduler {

    private final SysDatabaseBackupService backupService;

    @Scheduled(cron = "0 * * * * *")
    public void runDueBackup() {
        backupService.runDueScheduledBackups();
    }
}
