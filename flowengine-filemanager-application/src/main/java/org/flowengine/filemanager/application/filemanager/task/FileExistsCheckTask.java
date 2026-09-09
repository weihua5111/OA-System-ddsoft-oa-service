package org.flowengine.filemanager.application.filemanager.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.File;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 文件存在状态检查定时任务
 * 
 * 功能：
 * 1. 每天凌晨1点自动检查所有文件的物理存在状态
 * 2. 更新数据库中的 file_exists 和 file_exists_check_time 字段
 * 3. 避免每次查询都进行IO检查，提高性能
 * 
 * @author 20260909
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FileExistsCheckTask {

    private final FileManagerRepository fileManagerRepository;

    /**
     * 每天凌晨1点执行文件存在状态检查
     * cron表达式: 0 0 1 * * ? = 每天凌晨1点0分0秒
     */
    @Scheduled(cron = "0 0 1 * * ?")
    public void checkFileExists() {
        log.info("[FileExistsCheck] 开始检查文件存在状态...");
        long startTime = System.currentTimeMillis();
        
        try {
            // 获取所有文件记录（不分页，全量检查）
            List<Map<String, Object>> allFiles = fileManagerRepository.selectAllFiles();
            
            if (allFiles == null || allFiles.isEmpty()) {
                log.info("[FileExistsCheck] 没有文件需要检查");
                return;
            }
            
            int totalFiles = allFiles.size();
            int checkedCount = 0;
            int existsCount = 0;
            int missingCount = 0;
            int errorCount = 0;
            
            for (Map<String, Object> file : allFiles) {
                try {
                    Long fileId = ((Number) file.get("id")).longValue();
                    String filePath = (String) file.get("file_path");
                    String fileHref = (String) file.get("file_href");
                    String fileType = (String) file.get("file_type");
                    
                    // 文件夹跳过检查
                    if (fileType != null && (fileType.equals("dir") || fileType.equals("folder"))) {
                        fileManagerRepository.updateFileExists(fileId, 1, LocalDateTime.now());
                        checkedCount++;
                        existsCount++;
                        continue;
                    }
                    
                    // 检查物理文件是否存在
                    boolean fileExists = false;
                    if (filePath != null && !filePath.isEmpty()) {
                        fileExists = new File(filePath).exists();
                    } else if (fileHref != null && !fileHref.isEmpty()) {
                        fileExists = new File(fileHref).exists();
                    }
                    
                    // 更新数据库
                    int existsValue = fileExists ? 1 : 0;
                    fileManagerRepository.updateFileExists(fileId, existsValue, LocalDateTime.now());
                    
                    checkedCount++;
                    if (fileExists) {
                        existsCount++;
                    } else {
                        missingCount++;
                        log.debug("[FileExistsCheck] 文件不存在: id={}, fileName={}, filePath={}", 
                            fileId, file.get("file_name"), filePath);
                    }
                    
                    // 每1000条记录打印一次进度
                    if (checkedCount % 1000 == 0) {
                        log.info("[FileExistsCheck] 进度: {}/{}", checkedCount, totalFiles);
                    }
                    
                } catch (Exception e) {
                    errorCount++;
                    log.error("[FileExistsCheck] 检查文件失败: id={}", file.get("id"), e);
                }
            }
            
            long duration = System.currentTimeMillis() - startTime;
            log.info("[FileExistsCheck] 检查完成 - 总数: {}, 已检查: {}, 存在: {}, 不存在: {}, 错误: {}, 耗时: {}ms",
                totalFiles, checkedCount, existsCount, missingCount, errorCount, duration);
            
        } catch (Exception e) {
            log.error("[FileExistsCheck] 文件存在状态检查失败", e);
        }
    }
}
