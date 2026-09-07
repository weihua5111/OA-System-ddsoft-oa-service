package org.flowengine.filemanager.infrastructure.filemanager.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileRecord;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecordRepository;
import org.springframework.stereotype.Repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 20260429-文件记录仓储实现
 * 
 * 注意：此实现已被 FileRecordRepositoryAdapter 替代
 * 文件管理域DDD重构后，使用适配器模式实现仓储接口
 */
@Slf4j
@Repository
@RequiredArgsConstructor
@Deprecated
public class FileRecordRepositoryImpl implements FileRecordRepository {

    @Override
    public Optional<FileRecord> findById(Long id) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public FileRecord save(FileRecord fileRecord) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public List<FileRecord> saveAll(List<FileRecord> fileRecords) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public boolean deleteById(Long id) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public List<FileRecord> findByFileId(Long fileId) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public List<FileRecord> findRecentByFileId(Long fileId, int limit) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public List<FileRecord> findByOperatorId(String userId, int limit) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public List<FileRecord> findByRecordType(String recordType) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public List<FileRecord> findByParentId(Long parentId) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public List<FileRecord> findUnreadByUserId(String userId) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public long countUnreadByUserId(String userId) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public int markAsRead(Long id) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public int batchMarkAsRead(List<Long> ids) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public long countByFileId(Long fileId) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public long countByOperatorId(String userId) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public long countAccessByFileId(Long fileId) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public long countDownloadByFileId(Long fileId) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public List<FileRecord> findByTimeRange(String userId, LocalDateTime startTime, LocalDateTime endTime) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public List<FileRecord> findRecentDays(String userId, int days) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public int cleanExpiredRecords(int days) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public int cleanByFileId(Long fileId) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public List<Map<String, Object>> selectByFileIdAndType(Long fileId, Integer logType) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public List<Map<String, Object>> selectByFolderIdAndType(Long fileId, Integer logType) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public List<Map<String, Object>> selectRootLogs(Integer logType) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public List<Map<String, Object>> selectPage(Long fileId, Integer logType, int offset, int limit) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public long countByType(Long fileId, Integer logType, LocalDateTime startTime, LocalDateTime endTime) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public List<Map<String, Object>> selectHotFiles(Integer limit, LocalDateTime startTime, LocalDateTime endTime) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public List<Map<String, Object>> selectByFolderIdAndTypePage(Long fileId, Integer logType, int offset, int limit) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public long countByFolderId(Long fileId, Integer logType) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public List<Map<String, Object>> selectRootLogsPage(Integer logType, int offset, int limit) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public long countRootLogs(Integer logType) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public long countRootLogsByType(Integer logType, LocalDateTime startTime, LocalDateTime endTime) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public Map<String, Object> selectById(Long id) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }

    @Override
    public List<FileRecord> findRecentByCreateBy(String createBy, int limit) {
        throw new UnsupportedOperationException("此实现已被废弃，请使用 FileRecordRepositoryAdapter");
    }
}
