package org.flowengine.filemanager.application.filemanager.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.service.FileExistsUtils;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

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
 * ✅ 20261002-陈伟华：修复字段名/物理存在性判断与统计口径，
 * 统一走 FileExistsUtils（map 兼容 camelCase/snake_case + basePath 拼接），
 * 消除“SQL 别名 camelCase、任务读取 snake_case”导致的全库 file_exists=0 误判。
 * 
 * @author 20260909
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FileExistsCheckTask {

    private final FileManagerRepository fileManagerRepository;

    /**
     * 每天凌晨1点执行文件存在状态检查（高性能版本）
     * 优化：分批处理、批量更新、减少IO操作
     * cron表达式: 0 0 1 * * ? = 每天凌晨1点0分0秒
     */
    @Scheduled(cron = "0 0 1 * * ?")
    public void checkFileExists() {
        log.info("[FileExistsCheck] 开始检查文件存在状态...");
        long startTime = System.currentTimeMillis();
        
        try {
            int totalFiles = 0;
            int checkedCount = 0;
            int existsCount = 0;
            int missingCount = 0;
            int errorCount = 0;
            
            // 分批处理，每批500个文件
            int batchSize = 500;
            int offset = 0;
            boolean hasMore = true;
            
            while (hasMore) {
                // 分批查询文件
                List<Map<String, Object>> batchFiles = fileManagerRepository.selectFilesBatch(offset, batchSize);
                
                if (batchFiles == null || batchFiles.isEmpty()) {
                    hasMore = false;
                    break;
                }
                
                totalFiles += batchFiles.size();
                log.info("[FileExistsCheck] 处理批次: offset={}, size={}", offset, batchFiles.size());
                
                // 批量检查物理文件存在性
                List<Map<String, Object>> fileExistsUpdates = new java.util.ArrayList<>();
                
                for (Map<String, Object> file : batchFiles) {
                    try {
                        Long fileId = ((Number) file.get("id")).longValue();
                        // ✅ 20261002-陈伟华：SQL 返回 camelCase 别名（fileType/filePath/fileHref），
                        // 用 fieldValue 兼容两种命名，避免取值为 null 导致全部文件被误判为不存在。
                        String filePath = FileExistsUtils.fieldValue(file, "filePath", "file_path");
                        String fileHref = FileExistsUtils.fieldValue(file, "fileHref", "file_href");
                        String fileType = FileExistsUtils.fieldValue(file, "fileType", "file_type");
                        
                        // 文件夹跳过检查，直接标记为存在
                        if (fileType != null && (fileType.equals("dir") || fileType.equals("folder"))) {
                            Map<String, Object> updateData = new java.util.HashMap<>();
                            updateData.put("fileId", fileId);
                            updateData.put("fileExists", 1);
                            updateData.put("checkTime", LocalDateTime.now());
                            fileExistsUpdates.add(updateData);
                            checkedCount++;
                            existsCount++;
                            continue;
                        }
                        
                        // ✅ 20261002-陈伟华：物理存在性统一走公共工具（含下载URL/相对路径按存储根目录反推），
                        // 与列表查询口径一致，不再依赖进程工作目录的相对解析。
                        boolean fileExists = FileExistsUtils.physicalFileExists(filePath, fileHref);
                        
                        // 收集更新数据
                        Map<String, Object> updateData = new java.util.HashMap<>();
                        updateData.put("fileId", fileId);
                        updateData.put("fileExists", fileExists ? 1 : 0);
                        updateData.put("checkTime", LocalDateTime.now());
                        fileExistsUpdates.add(updateData);
                        
                        checkedCount++;
                        if (fileExists) {
                            existsCount++;
                        } else {
                            missingCount++;
                            log.debug("[FileExistsCheck] 文件不存在: id={}, fileName={}, filePath={}", 
                                fileId, file.get("file_name"), filePath);
                        }
                        
                    } catch (Exception e) {
                        errorCount++;
                        log.error("[FileExistsCheck] 检查文件失败: id={}", file.get("id"), e);
                    }
                }
                
                // 批量更新数据库
                if (!fileExistsUpdates.isEmpty()) {
                    fileManagerRepository.batchUpdateFileExists(fileExistsUpdates);
                }
                
                offset += batchSize;
                
                // 每5000条记录打印一次进度
                if (checkedCount % 5000 == 0) {
                    log.info("[FileExistsCheck] 进度: {}/{}", checkedCount, totalFiles);
                }
                
                // 如果获取的文件数少于批次大小，说明是最后一批
                if (batchFiles.size() < batchSize) {
                    hasMore = false;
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
