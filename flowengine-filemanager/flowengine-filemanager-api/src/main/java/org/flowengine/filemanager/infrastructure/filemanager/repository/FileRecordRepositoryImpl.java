package org.flowengine.filemanager.infrastructure.filemanager.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileRecord;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecordRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileRecordMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileRecordPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 20260429-文件记录仓储实现
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class FileRecordRepositoryImpl implements FileRecordRepository {

    private final FeFileRecordMapper fileRecordMapper;

    @Override
    public Optional<FileRecord> findById(Long id) {
        FeFileRecordPO po = fileRecordMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toEntity);
    }

    @Override
    public FileRecord save(FileRecord fileRecord) {
        FeFileRecordPO po = toPO(fileRecord);
        if (fileRecord.getId() == null) {
            fileRecordMapper.insert(po);
            fileRecord.setId(po.getId());
        } else {
            fileRecordMapper.updateById(po);
        }
        return fileRecord;
    }

    @Override
    public List<FileRecord> saveAll(List<FileRecord> fileRecords) {
        fileRecords.forEach(this::save);
        return fileRecords;
    }

    @Override
    public boolean deleteById(Long id) {
        return fileRecordMapper.selectById(id) != null;
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        return fileRecordMapper.batchMarkAsRead(ids);
    }

    @Override
    public List<FileRecord> findByFileId(Long fileId) {
        return fileRecordMapper.selectByFileId(fileId).stream()
                .map(this::toEntity)
                .collect(Collectors.toList());
    }

    @Override
    public List<FileRecord> findRecentByFileId(Long fileId, int limit) {
        return fileRecordMapper.selectPage(fileId, null, 0, limit).stream()
                .map(this::toEntity)
                .collect(Collectors.toList());
    }

    @Override
    public List<FileRecord> findByOperatorId(String userId, int limit) {
        return fileRecordMapper.selectPage(null, null, 0, limit).stream()
                .map(this::toEntity)
                .filter(r -> userId.equals(r.getOperationUserId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<FileRecord> findByRecordType(String recordType) {
        return fileRecordMapper.selectByFileIdAndType(null, Integer.valueOf(recordType)).stream()
                .map(this::toEntity)
                .collect(Collectors.toList());
    }

    @Override
    public List<FileRecord> findByParentId(Long parentId) {
        return fileRecordMapper.selectByFolderId(parentId).stream()
                .map(this::toEntity)
                .collect(Collectors.toList());
    }

    @Override
    public List<FileRecord> findUnreadByUserId(String userId) {
        return fileRecordMapper.selectRootLogs(null).stream()
                .map(this::toEntity)
                .filter(r -> userId.equals(r.getOperationUserId()) && "0".equals(r.getReadFlag()))
                .collect(Collectors.toList());
    }

    @Override
    public long countUnreadByUserId(String userId) {
        return findUnreadByUserId(userId).size();
    }

    @Override
    public int batchMarkAsRead(List<Long> ids) {
        return fileRecordMapper.batchMarkAsRead(ids);
    }

    @Override
    public long countByFileId(Long fileId) {
        return fileRecordMapper.countByFileId(fileId, null);
    }

    @Override
    public long countByOperatorId(String userId) {
        return fileRecordMapper.selectRootLogs(null).stream()
                .filter(po -> userId.equals(po.getOperationUserId()))
                .count();
    }

    @Override
    public long countAccessByFileId(Long fileId) {
        return fileRecordMapper.countByFileId(fileId, 1);
    }

    @Override
    public long countDownloadByFileId(Long fileId) {
        return fileRecordMapper.countByFileId(fileId, 2);
    }

    @Override
    public List<FileRecord> findByTimeRange(String userId, LocalDateTime startTime, LocalDateTime endTime) {
        return fileRecordMapper.selectRootLogs(null).stream()
                .map(this::toEntity)
                .filter(r -> userId.equals(r.getOperationUserId()))
                .filter(r -> r.getCreateTime() != null &&
                        r.getCreateTime().isAfter(startTime) &&
                        r.getCreateTime().isBefore(endTime))
                .collect(Collectors.toList());
    }

    @Override
    public List<FileRecord> findRecentDays(String userId, int days) {
        LocalDateTime startTime = LocalDateTime.now().minusDays(days);
        return findByTimeRange(userId, startTime, LocalDateTime.now());
    }

    @Override
    public int cleanExpiredRecords(int days) {
        return 0;
    }

    @Override
    public int cleanByFileId(Long fileId) {
        return fileRecordMapper.batchMarkAsRead(
                fileRecordMapper.selectByFileId(fileId).stream()
                        .map(FeFileRecordPO::getId)
                        .collect(Collectors.toList()));
    }

    private FileRecord toEntity(FeFileRecordPO po) {
        if (po == null) return null;
        return FileRecord.builder()
                .id(po.getId())
                .fileId(po.getFileId())
                .fileName(po.getFileName())
                .fileType(po.getFileType())
                .fileFullPath(po.getFileFullPath())
                .recordType(po.getRecordType())
                .recordInfo(po.getRecordInfo())
                .ip(po.getIp())
                .device(po.getDevice())
                .operationUserId(po.getOperationUserId())
                .operationUserName(po.getOperationUserName())
                .fileParentId(po.getFileParentId())
                .logFloor(po.getLogFloor())
                .logParentId(po.getLogParentId())
                .openLogType(po.getOpenLogType())
                .editLogType(po.getEditLogType())
                .pasteLogType(po.getPasteLogType())
                .delLogType(po.getDelLogType())
                .readFlag(po.getReadFlag())
                .readTime(po.getReadTime())
                .tenantCode(po.getTenantCode())
                .delFlag(po.getDelFlag())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .build();
    }

    private FeFileRecordPO toPO(FileRecord entity) {
        FeFileRecordPO po = new FeFileRecordPO();
        po.setId(entity.getId());
        po.setFileId(entity.getFileId());
        po.setFileName(entity.getFileName());
        po.setFileType(entity.getFileType());
        po.setFileFullPath(entity.getFileFullPath());
        po.setRecordType(entity.getRecordType());
        po.setRecordInfo(entity.getRecordInfo());
        po.setIp(entity.getIp());
        po.setDevice(entity.getDevice());
        po.setOperationUserId(entity.getOperationUserId());
        po.setOperationUserName(entity.getOperationUserName());
        po.setFileParentId(entity.getFileParentId());
        po.setLogFloor(entity.getLogFloor());
        po.setLogParentId(entity.getLogParentId());
        po.setOpenLogType(entity.getOpenLogType());
        po.setEditLogType(entity.getEditLogType());
        po.setPasteLogType(entity.getPasteLogType());
        po.setDelLogType(entity.getDelLogType());
        po.setReadFlag(entity.getReadFlag());
        po.setReadTime(entity.getReadTime());
        po.setTenantCode(entity.getTenantCode());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
