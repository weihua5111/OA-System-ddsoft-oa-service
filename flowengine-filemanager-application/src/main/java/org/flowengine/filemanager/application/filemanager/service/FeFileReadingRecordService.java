package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileReadingRecord;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileReadingRecordRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileReadingRecordMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileReadingRecordPO;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 20260603-文件阅读记录服务
 * 实现：开始阅读、结束阅读、阅读历史、阅读统计
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
public class FeFileReadingRecordService {

    private final FileReadingRecordRepository readingRecordRepository;
    private final FileManagerRepository fileManagerRepository;
    private final FeFileReadingRecordMapper readingRecordMapper;

    public FeFileReadingRecordService(FileReadingRecordRepository readingRecordRepository,
                                       FileManagerRepository fileManagerRepository,
                                       FeFileReadingRecordMapper readingRecordMapper) {
        this.readingRecordRepository = readingRecordRepository;
        this.fileManagerRepository = fileManagerRepository;
        this.readingRecordMapper = readingRecordMapper;
    }

    // ==================== 开始阅读 ====================

    /**
     * 20260904-开始阅读记录
     * 如果存在未完成的阅读记录，则返回该记录；否则创建新记录
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> startReading(String userId, String userName, Long fileId,
                                            String ipAddress, String deviceType) {
        // 获取文件信息
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return Map.of("success", false, "message", "文件不存在");
        }

        var fileLibrary = file.get();

        // 检查是否存在未完成的阅读记录
        Optional<FileReadingRecord> unfinishedRecordOpt = readingRecordRepository.findUnfinishedByUserAndFile(userId, fileId);
        if (unfinishedRecordOpt.isPresent()) {
            FileReadingRecord unfinishedRecord = unfinishedRecordOpt.get();
            // 更新状态为进行中
            readingRecordRepository.updateReadStatus(unfinishedRecord.getId(), FileReadingRecord.STATUS_START);

            return Map.of(
                    "success", true,
                    "message", "继续阅读",
                    "recordId", unfinishedRecord.getId(),
                    "continueReading", true
            );
        }

        // 创建新的阅读记录
        FileReadingRecord record = FileReadingRecord.builder()
                .fileId(fileId)
                .fileName(fileLibrary.getFileName())
                .fileType(fileLibrary.getFileType())
                .userId(userId)
                .userName(userName)
                .readStartTime(LocalDateTime.now())
                .readStatus(FileReadingRecord.STATUS_START)
                .ipAddress(ipAddress)
                .deviceType(deviceType)
                .readDuration(0)
                .createBy(userId)
                .createTime(LocalDateTime.now())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .delFlag("0")
                .build();

        FileReadingRecord savedRecord = readingRecordRepository.save(record);

        log.info("[开始阅读] userId={}, fileId={}, recordId={}", userId, fileId, savedRecord.getId());

        return Map.of(
                "success", true,
                "message", "开始阅读",
                "recordId", savedRecord.getId(),
                "continueReading", false
        );
    }

    /**
     * 20260603-开始阅读（异步）
     */
    @Async
    public void startReadingAsync(String userId, String userName, Long fileId,
                                  String ipAddress, String deviceType) {
        try {
            startReading(userId, userName, fileId, ipAddress, deviceType);
        } catch (Exception e) {
            log.error("[开始阅读-异步] 失败: userId={}, fileId={}", userId, fileId, e);
        }
    }

    // ==================== 结束阅读 ====================

    /**
     * 20260603-结束阅读记录
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> endReading(Long recordId, String userId) {
        Optional<FileReadingRecord> recordOpt = readingRecordRepository.findById(recordId);
        if (!recordOpt.isPresent()) {
            return Map.of("success", false, "message", "阅读记录不存在");
        }
        FileReadingRecord record = recordOpt.get();

        // 验证是否是本人的记录
        if (!userId.equals(record.getUserId())) {
            return Map.of("success", false, "message", "无权操作该阅读记录");
        }

        // 如果已经结束，不重复处理
        if (FileReadingRecord.STATUS_COMPLETE.equals(record.getReadStatus())) {
            return Map.of(
                    "success", true,
                    "message", "阅读已结束",
                    "readDuration", record.getReadDuration()
            );
        }

        // 计算阅读时长
        LocalDateTime endTime = LocalDateTime.now();
        long seconds = Duration.between(record.getReadStartTime(), endTime).getSeconds();

        readingRecordRepository.finishReading(recordId, endTime);

        log.info("[结束阅读] recordId={}, userId={}, duration={}秒", recordId, userId, seconds);

        return Map.of(
                "success", true,
                "message", "阅读结束",
                "recordId", recordId,
                "readDuration", seconds
        );
    }

    /**
     * 20260603-暂停阅读
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> pauseReading(Long recordId, String userId) {
        Optional<FileReadingRecord> recordOpt = readingRecordRepository.findById(recordId);
        if (!recordOpt.isPresent()) {
            return Map.of("success", false, "message", "阅读记录不存在");
        }
        FileReadingRecord record = recordOpt.get();

        if (!userId.equals(record.getUserId())) {
            return Map.of("success", false, "message", "无权操作该阅读记录");
        }

        readingRecordRepository.updateReadStatus(recordId, FileReadingRecord.STATUS_PAUSE);

        log.info("[暂停阅读] recordId={}, userId={}", recordId, userId);

        return Map.of("success", true, "message", "已暂停");
    }

    /**
     * 20260603-继续阅读
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> resumeReading(Long recordId, String userId) {
        Optional<FileReadingRecord> recordOpt = readingRecordRepository.findById(recordId);
        if (!recordOpt.isPresent()) {
            return Map.of("success", false, "message", "阅读记录不存在");
        }
        FileReadingRecord record = recordOpt.get();

        if (!userId.equals(record.getUserId())) {
            return Map.of("success", false, "message", "无权操作该阅读记录");
        }

        readingRecordRepository.updateReadStatus(recordId, FileReadingRecord.STATUS_START);

        log.info("[继续阅读] recordId={}, userId={}", recordId, userId);

        return Map.of("success", true, "message", "继续阅读");
    }

    // ==================== 阅读历史 ====================

    /**
     * 20260603-查询阅读历史
     */
    public Map<String, Object> getReadingHistory(String userId, Long fileId, String fileName,
                                                  String startDate, String endDate,
                                                  int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;

        List<FeFileReadingRecordPO> list = readingRecordMapper.selectReadingHistory(
                userId, fileId, fileName, startDate, endDate, offset, pageSize);
        int total = readingRecordMapper.selectReadingHistoryCount(
                userId, fileId, fileName, startDate, endDate);
        int totalPages = (int) Math.ceil((double) total / pageSize);

        return Map.of(
                "list", list,
                "total", total,
                "pageNo", pageNo,
                "pageSize", pageSize,
                "totalPages", totalPages
        );
    }

    /**
     * 20260603-查询文件的阅读记录
     */
    public Map<String, Object> getFileReadingRecords(Long fileId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;

        List<FeFileReadingRecordPO> list = readingRecordMapper.selectByFileId(fileId, offset, pageSize);
        int total = readingRecordMapper.countByFileId(fileId);
        int totalPages = (int) Math.ceil((double) total / pageSize);

        return Map.of(
                "list", list,
                "total", total,
                "pageNo", pageNo,
                "pageSize", pageSize,
                "totalPages", totalPages
        );
    }

    /**
     * 20260603-查询用户最近阅读
     */
    public List<FeFileReadingRecordPO> getRecentReading(String userId, int limit) {
        return readingRecordMapper.selectRecentByUserId(userId, limit);
    }

    // ==================== 阅读统计 ====================

    /**
     * 20260603-获取用户阅读统计
     */
    public Map<String, Object> getUserReadingStatistics(String userId) {
        Integer totalDuration = readingRecordMapper.sumReadDurationByUserId(userId);
        Integer readFilesCount = readingRecordMapper.countReadFilesByUserId(userId);

        // 按日期统计（最近30天）
        List<Map<String, Object>> dailyStats = readingRecordMapper.selectDailyReadingStats(userId, 30);

        // 按文件类型统计
        List<Map<String, Object>> typeStats = readingRecordMapper.selectReadingStatsByFileType(userId);

        return Map.of(
                "totalDuration", totalDuration != null ? totalDuration : 0,
                "readFilesCount", readFilesCount != null ? readFilesCount : 0,
                "dailyStats", dailyStats,
                "typeStats", typeStats
        );
    }

    /**
     * 20260603-获取文件阅读统计
     */
    public Map<String, Object> getFileReadingStatistics(Long fileId) {
        Integer readTimes = readingRecordMapper.countReadTimesByFileId(fileId);

        return Map.of(
                "fileId", fileId,
                "readTimes", readTimes != null ? readTimes : 0
        );
    }

    /**
     * 20260603-删除阅读记录
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteReadingRecord(Long recordId, String userId) {
        Optional<FileReadingRecord> recordOpt = readingRecordRepository.findById(recordId);
        if (!recordOpt.isPresent()) {
            return false;
        }
        FileReadingRecord record = recordOpt.get();

        // 只能删除自己的记录
        if (!userId.equals(record.getUserId())) {
            return false;
        }

        return readingRecordRepository.deleteById(recordId);
    }

    // ==================== 工具方法 ====================

    /**
     * 20260603-格式化时长（秒转为可读格式）
     */
    public static String formatDuration(Integer seconds) {
        if (seconds == null || seconds <= 0) {
            return "0秒";
        }
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;

        StringBuilder sb = new StringBuilder();
        if (hours > 0) {
            sb.append(hours).append("小时");
        }
        if (minutes > 0) {
            sb.append(minutes).append("分钟");
        }
        if (secs > 0 || sb.length() == 0) {
            sb.append(secs).append("秒");
        }
        return sb.toString();
    }
}
