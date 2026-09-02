package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.business.service.SysDatabaseBackupService;
import org.flowengine.admin.domain.model.business.entity.SysDatabaseBackupRecord;
import org.flowengine.admin.domain.model.business.entity.SysDatabaseBackupSetting;
import org.flowengine.common.core.domain.R;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/fe/business/database-backup")
@RequiredArgsConstructor
public class SysDatabaseBackupController {

    private final SysDatabaseBackupService backupService;

    @SaCheckPermission("system:backup:query")
    @GetMapping("/overview")
    public R<Map<String, Object>> overview() {
        return R.ok(backupService.getOverview());
    }

    @SaCheckPermission("system:backup:query")
    @GetMapping("/records")
    public R<List<SysDatabaseBackupRecord>> records() {
        return R.ok(backupService.listRecords());
    }

    @SaCheckPermission("system:backup:query")
    @GetMapping("/setting")
    public R<SysDatabaseBackupSetting> setting() {
        return R.ok(backupService.getSetting());
    }

    @SaCheckPermission("system:backup:edit")
    @PutMapping("/setting")
    public R<SysDatabaseBackupSetting> saveSetting(@RequestBody SysDatabaseBackupSetting setting) {
        return R.ok(backupService.saveSetting(setting));
    }

    // 前端 database-backup.ts 使用 /config 读写定时备份配置，字段命名与 /setting 不同，
    // 这里补齐两个端点并做字段映射，避免前端改动。
    @SaCheckPermission("system:backup:query")
    @GetMapping("/config")
    public R<Map<String, Object>> config() {
        return R.ok(backupService.getConfig());
    }

    @SaCheckPermission("system:backup:edit")
    @PutMapping("/config")
    public R<Map<String, Object>> saveConfig(@RequestBody Map<String, Object> config) {
        return R.ok(backupService.saveConfig(config));
    }

    @SaCheckPermission("system:backup:create")
    @PostMapping("/full")
    public R<SysDatabaseBackupRecord> fullBackup(@RequestParam(required = false) String databaseName) {
        return R.ok(backupService.createFullBackup(databaseName, "MANUAL"));
    }

    @SaCheckPermission("system:backup:download")
    @GetMapping("/{id}/download")
    public ResponseEntity<InputStreamResource> download(@PathVariable Long id) throws IOException {
        Path path = backupService.getDownloadPath(id);
        String disposition = ContentDisposition.attachment().filename(path.getFileName().toString()).build().toString();
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
            .contentType(MediaType.APPLICATION_OCTET_STREAM)
            .contentLength(Files.size(path))
            .body(new InputStreamResource(Files.newInputStream(path)));
    }

    @SaCheckPermission("system:backup:delete")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        backupService.deleteRecord(id);
        return R.ok();
    }

    // 前端 database-backup.ts 的 restoreDatabaseBackup 调用此端点；恢复属高危操作，
    // 用独立的 edit 权限兜底，实际是否放行由 SaCheckPermission 注解值决定。
    @SaCheckPermission("system:backup:edit")
    @PostMapping("/{id}/restore")
    public R<Void> restore(@PathVariable Long id) {
        backupService.restore(id);
        return R.ok();
    }
}
