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

    /** 以前端 DatabaseBackupConfig 结构返回定时备份配置（enabled/cycle/time/retention/lastRunTime/nextRunTime）。 */
    Map<String, Object> getConfig();

    /** 按前端 DatabaseBackupConfig 结构保存定时备份配置，返回保存后的配置。 */
    Map<String, Object> saveConfig(Map<String, Object> request);

    List<SysDatabaseBackupRecord> listRecords();

    SysDatabaseBackupRecord createFullBackup(String databaseName, String triggerType);

    Path getDownloadPath(Long id);

    void deleteRecord(Long id);

    /** 用备份文件恢复数据库（psql 导入，需 psql 在可执行路径上）。 */
    void restore(Long id);

    void runDueScheduledBackups();
}
