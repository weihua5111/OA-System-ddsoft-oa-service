package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.SysDatabaseBackupRecord;
import org.flowengine.admin.domain.model.business.entity.SysDatabaseBackupSetting;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public interface SysDatabaseBackupService {

    Map<String, Object> getOverview();

    SysDatabaseBackupSetting getSetting();

    SysDatabaseBackupSetting saveSetting(SysDatabaseBackupSetting setting);

    List<SysDatabaseBackupRecord> listRecords();

    SysDatabaseBackupRecord createFullBackup(String databaseName, String triggerType);

    Path getDownloadPath(Long id);

    void deleteRecord(Long id);

    void runDueScheduledBackups();
}
