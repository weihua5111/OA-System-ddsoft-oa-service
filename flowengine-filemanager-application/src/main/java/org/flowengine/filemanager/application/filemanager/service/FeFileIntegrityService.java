package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileRecord;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecordRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.HexFormat;

/**
 * 20260401-文件完整性检查服务
 * 实现：检查文件是否存在、MD5校验、重建历史文件
 * 对应oa-jees…系统：FileIntegrityService
 * 
 * 20260604-新增flowsvc集成：
 * - 支持从文件名提取流程名
 * - 调用flowsvc重建历史数据
 * - 避免重复重建相同流程
 * 
 * 2026-09-04-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 * 20260909-chenweihua-统一异常处理：使用ServiceException替代RuntimeException
 */
@Slf4j
@Service
public class FeFileIntegrityService {
    
    private final FileRecordRepository fileRecordRepository;
    private final FileManagerRepository fileManagerRepository;
    
    // flowsvc 地址
    @Value("${flowsvc.url:http://localhost:8080}")
    private String flowsvcUrl;

    /** 已重建流程名缓存前缀（Redis，避免进程重启丢状态） */
    private static final String FLOW_REBUILT_KEY_PREFIX = "filemanager:integrity:rebuilt:";

    /** 分批扫描大小，与 scanPhysicalFiles 对齐 */
    private static final int SCAN_BATCH_SIZE = 500;

    private final RestTemplate restTemplate;

    public FeFileIntegrityService(FileRecordRepository fileRecordRepository,
                                  FileManagerRepository fileManagerRepository,
                                  RestTemplate restTemplate) {
        this.fileRecordRepository = fileRecordRepository;
        this.fileManagerRepository = fileManagerRepository;
        this.restTemplate = restTemplate;
    }

    /**
     * ✅ 20260604-兼容：检查文件完整性（返回Map格式）
     */
    public Map<String, Object> checkIntegrity(String parentPath) {
        return checkFileIntegrityFull(parentPath, null);
    }

    private static final int BATCH_SIZE = 100;

    /**
     * 20260401-检查文件完整性
     * @param fileIds 文件ID列表
     * @return 检查结果
     */
    public IntegrityCheckResult checkFileIntegrity(List<Long> fileIds) {
        var result = new IntegrityCheckResult();
        
        if (fileIds == null || fileIds.isEmpty()) {
            result.success = true;
            result.message = "没有要检查的文件";
            return result;
        }

        List<Long> missingFiles = new ArrayList<>();
        List<Long> corruptedFiles = new ArrayList<>();
        List<Long> normalFiles = new ArrayList<>();

        for (Long fileId : fileIds) {
            var file = fileManagerRepository.findById(fileId);
            if (file.isEmpty()) {
                continue;
            }

            var fileLibrary = file.get();
            String filePath = fileLibrary.getFilePath();
            if (filePath == null || filePath.isEmpty()) {
                missingFiles.add(fileId);
                continue;
            }

            File physicalFile = new File(filePath);
            if (!physicalFile.exists() || !physicalFile.isFile()) {
                missingFiles.add(fileId);
            } else if (physicalFile.length() == 0 && fileLibrary.getFileSize() != null && fileLibrary.getFileSize() > 0) {
                corruptedFiles.add(fileId);
            } else {
                normalFiles.add(fileId);
            }
        }

        result.success = missingFiles.isEmpty() && corruptedFiles.isEmpty();
        result.totalCount = fileIds.size();
        result.missingCount = missingFiles.size();
        result.corruptedCount = corruptedFiles.size();
        result.normalCount = normalFiles.size();
        result.missingFileIds = missingFiles;
        result.corruptedFileIds = corruptedFiles;
        result.normalFileIds = normalFiles;
        result.message = result.success ? "所有文件完整" : "发现" + missingFiles.size() + "个缺失文件，" + corruptedFiles.size() + "个损坏文件";

        log.info("文件完整性检查完成: total={}, missing={}, corrupted={}, normal={}", 
            result.totalCount, result.missingCount, result.corruptedCount, result.normalCount);

        return result;
    }

    /**
     * 20260401-检查所有文件（分批拉取，无 10000 上限）
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    public IntegrityCheckResult checkAllFiles(String userId) {
        List<Long> fileIds = new ArrayList<>();
        forEachFileBatch(batch -> {
            for (Map<String, Object> file : batch) {
                Object id = file.get("id");
                if (id != null) {
                    fileIds.add(((Number) id).longValue());
                }
            }
        });
        if (fileIds.isEmpty()) {
            var result = new IntegrityCheckResult();
            result.success = true;
            result.message = "没有文件";
            return result;
        }
        return checkFileIntegrity(fileIds);
    }

    /**
     * 检查文件完整性（返回完整结果，分批扫描无 10000 上限）
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    public Map<String, Object> checkFileIntegrityFull(String parentPath, String userId) {
        Map<String, Object> result = new HashMap<>();
        List<Map<String, Object>> existingFiles = new ArrayList<>();
        List<Map<String, Object>> missingFiles = new ArrayList<>();

        forEachFileBatch(batch -> {
            for (Map<String, Object> file : batch) {
                Object id = file.get("id");
                if (id == null) {
                    continue;
                }
                String fileHref = firstString(file, "fileHref", "file_href");
                if (parentPath != null && !parentPath.isEmpty()) {
                    if (fileHref == null || !fileHref.startsWith(parentPath)) {
                        continue;
                    }
                }
                String filePath = firstString(file, "filePath", "file_path");
                String fileName = firstString(file, "fileName", "file_show_name", "file_name");
                Object fileSizeObj = file.get("fileSize") != null ? file.get("fileSize") : file.get("file_size");
                Long fileSize = fileSizeObj != null ? ((Number) fileSizeObj).longValue() : null;
                Object createTimeObj = file.get("createTime") != null ? file.get("createTime") : file.get("create_time");
                Object updateTimeObj = file.get("updateTime") != null ? file.get("updateTime") : file.get("update_time");

                Map<String, Object> fileItem = new HashMap<>();
                fileItem.put("id", ((Number) id).longValue());
                fileItem.put("fileName", fileName);
                fileItem.put("parentPath", fileHref != null && fileHref.contains("/")
                        ? fileHref.substring(0, fileHref.lastIndexOf('/') + 1) : "");
                fileItem.put("fileSize", fileSize);
                fileItem.put("createDate", createTimeObj != null ? createTimeObj.toString() : null);
                fileItem.put("lastModified", updateTimeObj != null ? updateTimeObj.toString() : null);
                fileItem.put("canRegenerate", isSystemFile(fileName));
                fileItem.put("fileHref", fileHref);

                boolean exists = false;
                if (filePath != null && !filePath.isEmpty()) {
                    exists = new File(filePath).exists();
                } else if (fileHref != null && !fileHref.isEmpty()) {
                    exists = new File(fileHref).exists();
                }
                if (exists) {
                    existingFiles.add(fileItem);
                } else {
                    missingFiles.add(fileItem);
                }
            }
        });

        result.put("totalCount", existingFiles.size() + missingFiles.size());
        result.put("existingCount", existingFiles.size());
        result.put("missingCount", missingFiles.size());
        result.put("checkPath", parentPath != null ? parentPath : "/");
        result.put("existingFiles", existingFiles);
        result.put("missingFiles", missingFiles);
        log.info("文件完整性检查完成: total={}, existing={}, missing={}, path={}",
                existingFiles.size() + missingFiles.size(), existingFiles.size(), missingFiles.size(), parentPath);
        return result;
    }
    
    /**
     * ✅ 20260604-100%对齐：判断是否是系统文件（可重新生成）
     */
    private boolean isSystemFile(String fileName) {
        if (fileName == null) return false;
        // 系统文件通常是模板文件或配置生成的Excel
        return fileName.startsWith("第") && fileName.contains("版") && 
               (fileName.endsWith(".xlsx") || fileName.endsWith(".xls"));
    }
    
    /**
     * ✅ 20260604-100%对齐：批量删除缺失文件记录（返回successCount）
     */
    public Map<String, Object> batchDeleteMissingFilesResult(List<Long> fileIds, String userId) {
        Map<String, Object> result = new HashMap<>();
        int count = batchDeleteMissingFiles(fileIds, userId);
        result.put("successCount", count);
        return result;
    }
    
    /**
     * ✅ 20260604-兼容：重新生成文件（简化实现）
     */
    public boolean regenerateFile(Long fileId) {
        return regenerateSystemFile(fileId, null);
    }
    
    /**
     * ✅ 20260604-兼容：重建历史数据
     */
    public Map<String, Object> rebuildHistoricalData(Long fileId) {
        return rebuildHistoricalDataResult(fileId, null);
    }
    
    /**
     * 重新生成系统文件：创建空白 Excel 后调用 flowsvc 重建
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    public boolean regenerateSystemFile(Long fileId, String userId) {
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return false;
        }
        var fileLibrary = file.get();
        String fileName = fileLibrary.getFileName();
        if (!isSystemFile(fileName)) {
            log.warn("不是系统文件，无法重新生成: fileId={}", fileId);
            return false;
        }
        String filePath = fileLibrary.getFilePath();
        if (filePath == null || filePath.isBlank()) {
            log.warn("系统文件路径为空: fileId={}", fileId);
            return false;
        }
        try {
            ensureBlankExcel(filePath, fileName);
            rebuildHistoricalDataFromFlowsvc(fileName, filePath);
            File physical = new File(filePath);
            if (physical.exists()) {
                var updateFile = org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary.builder()
                        .id(fileId)
                        .fileSize(physical.length())
                        .updateBy(userId)
                        .updateTime(LocalDateTime.now())
                        .build();
                fileManagerRepository.update(updateFile);
            }
            log.info("重新生成系统文件成功: fileId={}, fileName={}", fileId, fileName);
            return true;
        } catch (Exception e) {
            log.error("重新生成系统文件失败: fileId={}", fileId, e);
            return false;
        }
    }
    
    /**
     * ✅ 20260604-100%对齐：重建历史数据（返回successCount）
     */
    public Map<String, Object> rebuildHistoricalDataResult(Long fileId, String userId) {
        Map<String, Object> result = new HashMap<>();
        
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            result.put("successCount", 0);
            return result;
        }
        
        var fileLibrary = file.get();
        String fileName = fileLibrary.getFileName();
        String filePath = fileLibrary.getFilePath();
        
        // 调用flowsvc重建历史数据
        try {
            rebuildHistoricalDataFromFlowsvc(fileName, filePath);
            result.put("successCount", 1);
        } catch (Exception e) {
            log.error("重建历史数据失败: fileId={}", fileId, e);
            result.put("successCount", 0);
        }
        
        return result;
    }
    
    /**
     * 强制重建历史数据：先保证空白 Excel 存在，再调 flowsvc
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    public Map<String, Object> forceRebuildHistoricalDataResult(Long fileId, String userId) {
        Map<String, Object> result = new HashMap<>();
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            result.put("successCount", 0);
            return result;
        }
        var fileLibrary = file.get();
        String fileName = fileLibrary.getFileName();
        String filePath = fileLibrary.getFilePath();
        try {
            if (filePath != null && !filePath.isBlank()) {
                ensureBlankExcel(filePath, fileName);
            }
            rebuildHistoricalDataFromFlowsvc(fileName, filePath);
            result.put("successCount", 1);
        } catch (Exception e) {
            log.error("强制重建历史数据失败: fileId={}", fileId, e);
            result.put("successCount", 0);
        }
        return result;
    }
    
    /**
     * ✅ 20260604-100%对齐：通过origUrl调用flowsvc重建历史数据
     */
    public Map<String, Object> rebuildByOrigUrl(String origUrl) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            // 从origUrl提取文件名
            String fileName = origUrl;
            if (origUrl != null && origUrl.contains("/")) {
                fileName = origUrl.substring(origUrl.lastIndexOf('/') + 1);
            }
            
            // 调用flowsvc
            rebuildHistoricalDataFromFlowsvc(fileName, origUrl);
            result.put("success", true);
            result.put("successCount", 1);
        } catch (Exception e) {
            log.error("flowsvc重建失败: origUrl={}", origUrl, e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        
        return result;
    }

    /**
     * 20260407-强制重建历史数据（用于Admin Controller）
     * ✅ 20260604-已对齐：flowsvc调用逻辑
     */
    public Map<String, Object> forceRebuildHistoricalData(Long fileId, String origUrl) {
        Map<String, Object> result = new HashMap<>();
        
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            result.put("success", false);
            result.put("message", "文件不存在");
            return result;
        }
        
        var fileLibrary = file.get();
        String fileName = fileLibrary.getFileName();
        if (fileName == null) {
            fileName = origUrl;
        }
        
        try {
            // 调用flowsvc重建历史数据
            rebuildHistoricalDataFromFlowsvc(fileName, origUrl);
            result.put("successCount", 1);
            result.put("success", true);
        } catch (Exception e) {
            log.error("强制重建历史数据失败: fileId={}", fileId, e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        
        return result;
    }
    
    /**
     * ✅ 20260604-已对齐：通过fileId重建历史数据
     * 用于存在文件的强制重建
     */
    public Map<String, Object> rebuildHistoricalDataByFileId(Long fileId) {
        Map<String, Object> result = new HashMap<>();
        
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            result.put("success", false);
            result.put("message", "文件不存在");
            return result;
        }
        
        var fileLibrary = file.get();
        String fileName = fileLibrary.getFileName();
        String filePath = fileLibrary.getFilePath();
        
        try {
            rebuildHistoricalDataFromFlowsvc(fileName, filePath);
            result.put("successCount", 1);
            result.put("success", true);
        } catch (Exception e) {
            log.error("重建历史数据失败: fileId={}", fileId, e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        
        return result;
    }
    
    /**
     * ✅ 20260604-已对齐：通过origUrl调用flowsvc重建历史数据
     * @param fileName 文件名（用于提取流程名）
     * @param origUrl 文件路径
     */
    private void rebuildHistoricalDataFromFlowsvc(String fileName, String origUrl) {
        String processName = extractProcessNameFromFileName(fileName);
        if (processName == null) {
            log.warn("无法从文件名提取流程名: {}", fileName);
            return;
        }
        // 开发时间：2026-09-11 作者：chenweihua — 用 Redis 记录已重建流程，避免进程重启丢状态
        String rebuiltKey = FLOW_REBUILT_KEY_PREFIX + processName;
        if (Boolean.TRUE.equals(RedisUtils.getCacheObject(rebuiltKey))) {
            log.info("流程 {} 已重建过，跳过", processName);
            return;
        }
        String apiUrl = flowsvcUrl + "/rebuild/historicalData/rebuildByOrigUrl";
        Map<String, Object> params = new HashMap<>();
        params.put("origUrl", origUrl);
        try {
            restTemplate.postForObject(apiUrl, params, Map.class);
            RedisUtils.setCacheObject(rebuiltKey, Boolean.TRUE, Duration.ofDays(1));
            log.info("流程 {} 历史数据重建成功", processName);
        } catch (Exception e) {
            log.error("流程 {} 历史数据重建失败: {}", processName, e.getMessage());
            throw new ServiceException("flowsvc调用失败: " + e.getMessage());
        }
    }
    
    /**
     * ✅ 20260604-已对齐：从文件名提取流程名称
     * 格式: 第X版{流程名}总表.xlsx 或 第X版{流程名}YYYY年MM月.xlsx
     */
    private String extractProcessNameFromFileName(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return null;
        }
        
        // 去掉扩展名
        String name = fileName;
        if (name.toLowerCase().endsWith(".xlsx")) {
            name = name.substring(0, name.length() - 5);
        } else if (name.toLowerCase().endsWith(".xls")) {
            name = name.substring(0, name.length() - 4);
        }
        
        // 尝试匹配: 第X版{流程名}总表 或 第X版{流程名}YYYY年MM月
        if (name.startsWith("第") && name.contains("版")) {
            int versionEnd = name.indexOf("版");
            if (versionEnd > 0 && versionEnd < name.length() - 1) {
                String afterVersion = name.substring(versionEnd + 1);
                
                // 去掉末尾的"总表"
                if (afterVersion.endsWith("总表")) {
                    return afterVersion.substring(0, afterVersion.length() - 2);
                }
                
                // 去掉末尾的年月格式 (YYYY年MM月)
                java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("^(.+?)\\d{4}年\\d{1,2}月$");
                java.util.regex.Matcher matcher = pattern.matcher(afterVersion);
                if (matcher.matches() && matcher.group(1) != null) {
                    return matcher.group(1);
                }
                
                // 如果都不匹配，返回去掉版本号后的内容
                return afterVersion;
            }
        }
        
        return null;
    }
    
    /**
     * 重置已重建流程记录（Redis 模式删除）
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    public void resetFlowRebuiltSet() {
        RedisUtils.deleteKeys(FLOW_REBUILT_KEY_PREFIX + "*");
        log.info("已重置流程重建记录");
    }

    /**
     * 20260401-批量删除缺失文件
     */
    @Transactional(rollbackFor = Exception.class)
    public int batchDeleteMissingFiles(List<Long> missingFileIds, String userId) {
        if (missingFileIds == null || missingFileIds.isEmpty()) {
            return 0;
        }

        AtomicInteger count = new AtomicInteger(0);
        for (Long fileId : missingFileIds) {
            try {
                fileManagerRepository.deleteById(fileId);
                count.incrementAndGet();
                log.info("删除缺失文件记录: fileId={}", fileId);
            } catch (Exception e) {
                log.error("删除缺失文件失败: fileId={}", fileId, e);
            }
        }

        return count.get();
    }

    /**
     * 重建历史 Excel：缺失则建空白文件并调 flowsvc，存在则刷新大小
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    @Async
    public CompletableFuture<Boolean> rebuildHistoricalExcelFile(Long fileId, String userId) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                var file = fileManagerRepository.findById(fileId);
                if (file.isEmpty()) {
                    log.warn("文件不存在: fileId={}", fileId);
                    return false;
                }
                var fileLibrary = file.get();
                String filePath = fileLibrary.getFilePath();
                String fileName = fileLibrary.getFileName();
                String fileSuffix = fileLibrary.getFileSuffix();
                if (!"xls".equalsIgnoreCase(fileSuffix) && !"xlsx".equalsIgnoreCase(fileSuffix)
                        && fileName != null
                        && !fileName.toLowerCase().endsWith(".xls")
                        && !fileName.toLowerCase().endsWith(".xlsx")) {
                    log.warn("不是Excel文件: fileId={}, suffix={}", fileId, fileSuffix);
                    return false;
                }
                if (filePath == null || filePath.isBlank()) {
                    return false;
                }
                ensureBlankExcel(filePath, fileName != null ? fileName : filePath);
                if (isSystemFile(fileName)) {
                    rebuildHistoricalDataFromFlowsvc(fileName, filePath);
                }
                File physicalFile = new File(filePath);
                if (!physicalFile.exists()) {
                    return false;
                }
                var updateFile = org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary.builder()
                        .id(fileId)
                        .fileSize(physicalFile.length())
                        .updateBy(userId)
                        .updateTime(LocalDateTime.now())
                        .build();
                fileManagerRepository.update(updateFile);
                log.info("重建Excel文件成功: fileId={}, newSize={}", fileId, physicalFile.length());
                return true;
            } catch (Exception e) {
                log.error("重建Excel文件失败: fileId={}", fileId, e);
                return false;
            }
        });
    }

    /**
     * 20260401-批量重建历史Excel文件
     */
    @Async
    public CompletableFuture<Map<String, Integer>> batchRebuildHistoricalExcelFiles(List<Long> fileIds, String userId) {
        return CompletableFuture.supplyAsync(() -> {
            AtomicInteger success = new AtomicInteger(0);
            AtomicInteger failed = new AtomicInteger(0);

            for (Long fileId : fileIds) {
                try {
                    var file = fileManagerRepository.findById(fileId);
                    if (file.isEmpty()) {
                        failed.incrementAndGet();
                        continue;
                    }

                    var fileLibrary = file.get();
                    File physicalFile = new File(fileLibrary.getFilePath());
                    if (!physicalFile.exists()) {
                        failed.incrementAndGet();
                        continue;
                    }

                    long fileSize = physicalFile.length();
                    var updateFile = org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary.builder()
                            .id(fileId)
                            .fileSize(fileSize)
                            .updateBy(userId)
                            .updateTime(LocalDateTime.now())
                            .build();
                    fileManagerRepository.update(updateFile);

                    success.incrementAndGet();
                } catch (Exception e) {
                    log.error("重建Excel文件失败: fileId={}", fileId, e);
                    failed.incrementAndGet();
                }
            }

            Map<String, Integer> result = new HashMap<>();
            result.put("success", success.get());
            result.put("failed", failed.get());
            return result;
        });
    }

    /**
     * 获取文件 MD5（异步，流式读取，避免大文件撑爆内存）
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    @Async
    public CompletableFuture<String> calculateFileMd5(String filePath) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                File file = new File(filePath);
                if (!file.exists()) {
                    return null;
                }
                MessageDigest md = MessageDigest.getInstance("MD5");
                try (java.io.InputStream in = new java.io.BufferedInputStream(new java.io.FileInputStream(file))) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        md.update(buf, 0, n);
                    }
                }
                return HexFormat.of().formatHex(md.digest());
            } catch (Exception e) {
                log.error("计算MD5失败: filePath={}", filePath, e);
                return null;
            }
        });
    }

    /**
     * 清理孤立记录（分批扫描，无 10000 上限）
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    @Transactional(rollbackFor = Exception.class)
    public int cleanOrphanedRecords(int days) {
        LocalDateTime threshold = LocalDateTime.now().minusDays(days);
        AtomicInteger count = new AtomicInteger(0);
        forEachFileBatch(batch -> {
            for (Map<String, Object> file : batch) {
                Object createTimeObj = file.get("createTime") != null ? file.get("createTime") : file.get("create_time");
                LocalDateTime fileCreateTime = parseCreateTime(createTimeObj);
                if (fileCreateTime == null || !fileCreateTime.isBefore(threshold)) {
                    continue;
                }
                Object id = file.get("id");
                if (id == null) {
                    continue;
                }
                String filePath = firstString(file, "filePath", "file_path");
                String fileHref = firstString(file, "fileHref", "file_href");
                boolean missing = true;
                if (filePath != null && !filePath.isEmpty()) {
                    missing = !new File(filePath).exists();
                } else if (fileHref != null && !fileHref.isEmpty()) {
                    missing = !new File(fileHref).exists();
                }
                if (missing) {
                    fileManagerRepository.deleteById(((Number) id).longValue());
                    count.incrementAndGet();
                }
            }
        });
        log.info("清理孤立记录完成: cleaned={}", count.get());
        return count.get();
    }

    /**
     * 分批遍历全部文件记录
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    private void forEachFileBatch(java.util.function.Consumer<List<Map<String, Object>>> consumer) {
        int offset = 0;
        while (true) {
            List<Map<String, Object>> batch = fileManagerRepository.selectFilesBatch(offset, SCAN_BATCH_SIZE);
            if (batch == null || batch.isEmpty()) {
                break;
            }
            consumer.accept(batch);
            if (batch.size() < SCAN_BATCH_SIZE) {
                break;
            }
            offset += SCAN_BATCH_SIZE;
        }
    }

    /**
     * 确保目标路径存在可写空白 Excel（已存在则不覆盖）
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    private void ensureBlankExcel(String filePath, String fileName) throws Exception {
        File target = new File(filePath);
        if (target.exists()) {
            return;
        }
        File parent = target.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new ServiceException("无法创建目录: " + parent.getAbsolutePath());
        }
        boolean xlsx = fileName == null || fileName.toLowerCase().endsWith(".xlsx") || !fileName.toLowerCase().endsWith(".xls");
        if (xlsx) {
            try (org.apache.poi.ss.usermodel.Workbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook();
                 FileOutputStream out = new FileOutputStream(target)) {
                workbook.createSheet("Sheet1");
                workbook.write(out);
            }
        } else {
            try (org.apache.poi.ss.usermodel.Workbook workbook = new org.apache.poi.hssf.usermodel.HSSFWorkbook();
                 FileOutputStream out = new FileOutputStream(target)) {
                workbook.createSheet("Sheet1");
                workbook.write(out);
            }
        }
        log.info("已创建空白Excel: path={}", filePath);
    }

    // ==================== 内部类 ====================

    /**
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    private static String firstString(Map<String, Object> map, String... keys) {
        if (map == null) {
            return null;
        }
        for (String key : keys) {
            Object value = map.get(key);
            if (value != null) {
                return value.toString();
            }
        }
        return null;
    }

    private static LocalDateTime parseCreateTime(Object createTimeObj) {
        if (createTimeObj instanceof LocalDateTime) {
            return (LocalDateTime) createTimeObj;
        }
        if (createTimeObj instanceof java.sql.Timestamp) {
            return ((java.sql.Timestamp) createTimeObj).toLocalDateTime();
        }
        return null;
    }

    /**
     * 完整性检查结果
     */
    public static class IntegrityCheckResult {
        public boolean success;
        public String message;
        public int totalCount;
        public int missingCount;
        public int corruptedCount;
        public int normalCount;
        public List<Long> missingFileIds;
        public List<Long> corruptedFileIds;
        public List<Long> normalFileIds;
    }
}
