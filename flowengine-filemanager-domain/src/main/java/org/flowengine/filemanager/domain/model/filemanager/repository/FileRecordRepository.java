package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileRecord;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 文件记录仓储接口
 *
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 定义文件操作记录的领域仓储操作规范
 */
public interface FileRecordRepository {

    // ==================== 基础 CRUD ====================

    /**
     *
     * @param id 记录ID
     * @return 文件记录
     */
    Optional<FileRecord> findById(Long id);

    /**
     *
     * @param fileRecord 文件记录聚合根
     * @return 保存后的文件记录
     */
    FileRecord save(FileRecord fileRecord);

    /**
     *
     * @param fileRecords 文件记录列表
     * @return 保存后的文件记录列表
     */
    List<FileRecord> saveAll(List<FileRecord> fileRecords);

    /**
     *
     * @param id 记录ID
     * @return true 表示删除成功
     */
    boolean deleteById(Long id);

    /**
     *
     * @param ids 记录ID列表
     * @return 删除数量
     */
    int deleteByIds(List<Long> ids);

    // ==================== 文件操作记录查询 ====================

    /**
     *
     * @param fileId 文件ID
     * @return 操作记录列表
     */
    List<FileRecord> findByFileId(Long fileId);

    /**
     *
     * @param parentId 父文件ID
     * @return 操作记录列表
     */
    List<FileRecord> findByParentId(Long parentId);

    // ==================== 统计查询 ====================

    /**
     *
     * @param fileId 文件ID
     * @return 记录数量
     */
    long countByFileId(Long fileId);

    /**
     *
     * @param fileId 文件ID
     * @return 访问次数
     */
    long countAccessByFileId(Long fileId);

    /**
     *
     * @param fileId 文件ID
     * @return 下载次数
     */
    long countDownloadByFileId(Long fileId);

    // ==================== FeFileLogService 需要的扩展方法 ====================

    /**
     *
     * @param fileId 文件ID
     * @param logType 日志类型（可选）
     * @return 日志记录列表（返回 Map 用于兼容现有应用层）
     */
    List<Map<String, Object>> selectByFileIdAndType(Long fileId, Integer logType);

    /**
     *
     * @param fileId 文件夹ID
     * @param logType 日志类型（可选）
     * @return 日志记录列表
     */
    List<Map<String, Object>> selectByFolderIdAndType(Long fileId, Integer logType);

    /**
     *
     * @param logType 日志类型（可选）
     * @return 日志记录列表
     */
    List<Map<String, Object>> selectRootLogs(Integer logType);

    /**
     *
     * @param fileId 文件ID
     * @param logType 日志类型（可选）
     * @param offset 偏移量
     * @param limit 限制数量
     * @return 日志记录列表
     */
    List<Map<String, Object>> selectPage(Long fileId, Integer logType, int offset, int limit);

    /**
     *
     * @param fileId 文件ID
     * @param logType 日志类型
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 统计数量
     */
    long countByType(Long fileId, Integer logType, LocalDateTime startTime, LocalDateTime endTime);

    /**
     *
     * @param limit 限制数量
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 热门文件列表
     */
    List<Map<String, Object>> selectHotFiles(Integer limit, LocalDateTime startTime, LocalDateTime endTime);

    /**
     *
     * @param fileId 文件夹ID
     * @param logType 日志类型（可选）
     * @param offset 偏移量
     * @param limit 限制数量
     * @return 日志记录列表
     */
    List<Map<String, Object>> selectByFolderIdAndTypePage(Long fileId, Integer logType, int offset, int limit);

    /**
     *
     * @param fileId 文件夹ID
     * @param logType 日志类型（可选）
     * @return 统计数量
     */
    long countByFolderId(Long fileId, Integer logType);

    /**
     *
     * @param logType 日志类型（可选）
     * @param offset 偏移量
     * @param limit 限制数量
     * @return 日志记录列表
     */
    List<Map<String, Object>> selectRootLogsPage(Integer logType, int offset, int limit);

    /**
     *
     * @param logType 日志类型（可选）
     * @return 统计数量
     */
    long countRootLogs(Integer logType);

    /**
     *
     * @param logType 日志类型
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 统计数量
     */
    long countRootLogsByType(Integer logType, LocalDateTime startTime, LocalDateTime endTime);

    /**
     *
     * @param id 记录ID
     * @return 更新数量
     */
    int markAsRead(Long id);

    /**
     *
     * @param ids 记录ID列表
     * @return 更新数量
     */
    int batchMarkAsRead(List<Long> ids);

    /**
     *
     * @param id 记录ID
     * @return 日志记录（返回 Map 用于兼容现有应用层）
     */
    Map<String, Object> selectById(Long id);

    // ==================== EmbedPreviewService 需要的扩展方法 ====================

    /**
     *
     * @param fileId 文件ID
     * @param limit 限制数量
     * @return 记录列表
     */
    List<FileRecord> findRecentByFileId(Long fileId, int limit);

    /**
     *
     * @param userId 用户ID
     * @return 未读记录列表
     */
    List<FileRecord> findUnreadByUserId(String userId);

    /**
     *
     * @param userId 用户ID
     * @return 未读数量
     */
    long countUnreadByUserId(String userId);

    /**
     *
     * @param createBy 创建者
     * @param limit 限制数量
     * @return 记录列表
     */
    List<FileRecord> findRecentByCreateBy(String createBy, int limit);

    /**
     *
     * @param createBy 创建者
     * @param days 天数
     * @return 记录列表
     */
    List<FileRecord> findRecentDays(String createBy, int days);

    /**
     * 10 异常行为告警——近 1 小时删除/下载超阈值的用户。
     * @param threshold 计数阈值
     * @return [{userId, delCount, downCount}]
     */
    List<Map<String, Object>> selectBulkOperationAlerts(int threshold);
}
