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
     * 20260402-根据ID查询文件记录
     *
     * @param id 记录ID
     * @return 文件记录
     */
    Optional<FileRecord> findById(Long id);

    /**
     * 20260402-保存文件记录
     *
     * @param fileRecord 文件记录聚合根
     * @return 保存后的文件记录
     */
    FileRecord save(FileRecord fileRecord);

    /**
     * 20260402-批量保存文件记录
     *
     * @param fileRecords 文件记录列表
     * @return 保存后的文件记录列表
     */
    List<FileRecord> saveAll(List<FileRecord> fileRecords);

    /**
     * 20260402-删除文件记录
     *
     * @param id 记录ID
     * @return true 表示删除成功
     */
    boolean deleteById(Long id);

    /**
     * 20260402-批量删除文件记录
     *
     * @param ids 记录ID列表
     * @return 删除数量
     */
    int deleteByIds(List<Long> ids);

    // ==================== 文件操作记录查询 ====================

    /**
     * 20260402-根据文件ID查询操作记录
     *
     * @param fileId 文件ID
     * @return 操作记录列表
     */
    List<FileRecord> findByFileId(Long fileId);

    /**
     * 20260402-根据父目录ID查询操作记录
     *
     * @param parentId 父文件ID
     * @return 操作记录列表
     */
    List<FileRecord> findByParentId(Long parentId);

    // ==================== 统计查询 ====================

    /**
     * 20260402-统计文件的操作记录数量
     *
     * @param fileId 文件ID
     * @return 记录数量
     */
    long countByFileId(Long fileId);

    /**
     * 20260402-查询文件访问次数
     *
     * @param fileId 文件ID
     * @return 访问次数
     */
    long countAccessByFileId(Long fileId);

    /**
     * 20260402-查询文件下载次数
     *
     * @param fileId 文件ID
     * @return 下载次数
     */
    long countDownloadByFileId(Long fileId);

    // ==================== FeFileLogService 需要的扩展方法 ====================

    /**
     * 20260904-根据文件ID和类型查询日志
     *
     * @param fileId 文件ID
     * @param logType 日志类型（可选）
     * @return 日志记录列表（返回 Map 用于兼容现有应用层）
     */
    List<Map<String, Object>> selectByFileIdAndType(Long fileId, Integer logType);

    /**
     * 20260904-根据文件夹ID和类型查询日志
     *
     * @param fileId 文件夹ID
     * @param logType 日志类型（可选）
     * @return 日志记录列表
     */
    List<Map<String, Object>> selectByFolderIdAndType(Long fileId, Integer logType);

    /**
     * 20260904-查询根目录日志
     *
     * @param logType 日志类型（可选）
     * @return 日志记录列表
     */
    List<Map<String, Object>> selectRootLogs(Integer logType);

    /**
     * 20260904-分页查询
     *
     * @param fileId 文件ID
     * @param logType 日志类型（可选）
     * @param offset 偏移量
     * @param limit 限制数量
     * @return 日志记录列表
     */
    List<Map<String, Object>> selectPage(Long fileId, Integer logType, int offset, int limit);

    /**
     * 20260904-按类型统计
     *
     * @param fileId 文件ID
     * @param logType 日志类型
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 统计数量
     */
    long countByType(Long fileId, Integer logType, LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 20260904-获取热门文件
     *
     * @param limit 限制数量
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 热门文件列表
     */
    List<Map<String, Object>> selectHotFiles(Integer limit, LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 20260904-根据文件夹ID和类型查询日志（分页）
     *
     * @param fileId 文件夹ID
     * @param logType 日志类型（可选）
     * @param offset 偏移量
     * @param limit 限制数量
     * @return 日志记录列表
     */
    List<Map<String, Object>> selectByFolderIdAndTypePage(Long fileId, Integer logType, int offset, int limit);

    /**
     * 20260904-统计文件夹日志数量
     *
     * @param fileId 文件夹ID
     * @param logType 日志类型（可选）
     * @return 统计数量
     */
    long countByFolderId(Long fileId, Integer logType);

    /**
     * 20260904-查询根目录日志（分页）
     *
     * @param logType 日志类型（可选）
     * @param offset 偏移量
     * @param limit 限制数量
     * @return 日志记录列表
     */
    List<Map<String, Object>> selectRootLogsPage(Integer logType, int offset, int limit);

    /**
     * 20260904-统计根目录日志数量
     *
     * @param logType 日志类型（可选）
     * @return 统计数量
     */
    long countRootLogs(Integer logType);

    /**
     * 20260904-按类型统计根目录日志数量
     *
     * @param logType 日志类型
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 统计数量
     */
    long countRootLogsByType(Integer logType, LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 20260904-标记已读
     *
     * @param id 记录ID
     * @return 更新数量
     */
    int markAsRead(Long id);

    /**
     * 20260904-批量标记已读
     *
     * @param ids 记录ID列表
     * @return 更新数量
     */
    int batchMarkAsRead(List<Long> ids);

    /**
     * 20260904-根据ID查询
     *
     * @param id 记录ID
     * @return 日志记录（返回 Map 用于兼容现有应用层）
     */
    Map<String, Object> selectById(Long id);

    // ==================== EmbedPreviewService 需要的扩展方法 ====================

    /**
     * 20260907-根据文件ID查询最近的记录
     *
     * @param fileId 文件ID
     * @param limit 限制数量
     * @return 记录列表
     */
    List<FileRecord> findRecentByFileId(Long fileId, int limit);

    /**
     * 20260907-根据用户ID查询未读记录
     *
     * @param userId 用户ID
     * @return 未读记录列表
     */
    List<FileRecord> findUnreadByUserId(String userId);

    /**
     * 20260907-统计用户未读记录数量
     *
     * @param userId 用户ID
     * @return 未读数量
     */
    long countUnreadByUserId(String userId);

    /**
     * 20260907-根据创建者查询最近的记录
     *
     * @param createBy 创建者
     * @param limit 限制数量
     * @return 记录列表
     */
    List<FileRecord> findRecentByCreateBy(String createBy, int limit);

    /**
     * 20260907-根据创建者查询最近几天的记录
     *
     * @param createBy 创建者
     * @param days 天数
     * @return 记录列表
     */
    List<FileRecord> findRecentDays(String createBy, int days);

    /**
     * 20261115-chenweihua：P2-10 异常行为告警——近 1 小时删除/下载超阈值的用户。
     * @param threshold 计数阈值
     * @return [{userId, delCount, downCount}]
     */
    List<Map<String, Object>> selectBulkOperationAlerts(int threshold);
}
