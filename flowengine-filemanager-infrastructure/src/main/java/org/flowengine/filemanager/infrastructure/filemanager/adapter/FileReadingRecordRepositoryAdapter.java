package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileReadingRecord;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileReadingRecordRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileReadingRecordMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileReadingRecordPO;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 文件阅读记录仓储适配器实现
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class FileReadingRecordRepositoryAdapter implements FileReadingRecordRepository {

    private final FeFileReadingRecordMapper readingRecordMapper;

    @Override
    public FileReadingRecord save(FileReadingRecord record) {
        FeFileReadingRecordPO po = convertToPO(record);
        readingRecordMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public Optional<FileReadingRecord> findById(Long id) {
        FeFileReadingRecordPO po = readingRecordMapper.selectById(id);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public Optional<FileReadingRecord> findUnfinishedByUserAndFile(String userId, Long fileId) {
        FeFileReadingRecordPO po = readingRecordMapper.selectUnfinishedRecord(userId, fileId);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public List<FileReadingRecord> findByUserId(String userId) {
        List<FeFileReadingRecordPO> pos = readingRecordMapper.selectRecentByUserId(userId, 100);
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public List<FileReadingRecord> findByFileId(Long fileId) {
        List<FeFileReadingRecordPO> pos = readingRecordMapper.selectByFileId(fileId, 0, 100);
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public FileReadingRecord update(FileReadingRecord record) {
        FeFileReadingRecordPO po = convertToPO(record);
        readingRecordMapper.updateById(po);
        return convertToDomain(po);
    }

    @Override
    public boolean deleteById(Long id) {
        return readingRecordMapper.deleteById(id) > 0;
    }

    @Override
    public boolean finishReading(Long id, LocalDateTime endTime) {
        FeFileReadingRecordPO po = new FeFileReadingRecordPO();
        po.setId(id);
        po.setReadEndTime(endTime);
        po.setReadStatus(FileReadingRecord.STATUS_COMPLETE);
        po.setUpdateTime(LocalDateTime.now());
        return readingRecordMapper.updateById(po) > 0;
    }

    @Override
    public boolean updateReadStatus(Long id, String status) {
        return readingRecordMapper.updateReadStatus(id, status) > 0;
    }

    /**
     * PO 转 领域模型
     */
    private FileReadingRecord convertToDomain(FeFileReadingRecordPO po) {
        if (po == null) {
            return null;
        }
        return FileReadingRecord.builder()
                .id(po.getId())
                .fileId(po.getFileId())
                .fileName(po.getFileName())
                .fileType(po.getFileType())
                .userId(po.getUserId())
                .userName(po.getUserName())
                .readStartTime(po.getReadStartTime())
                .readEndTime(po.getReadEndTime())
                .readDuration(po.getReadDuration())
                .ipAddress(po.getIpAddress())
                .deviceType(po.getDeviceType())
                .readStatus(po.getReadStatus())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .tenantCode(po.getTenantCode())
                .build();
    }

    /**
     * 领域模型 转 PO
     */
    private FeFileReadingRecordPO convertToPO(FileReadingRecord record) {
        if (record == null) {
            return null;
        }
        FeFileReadingRecordPO po = new FeFileReadingRecordPO();
        po.setId(record.getId());
        po.setFileId(record.getFileId());
        po.setFileName(record.getFileName());
        po.setFileType(record.getFileType());
        po.setUserId(record.getUserId());
        po.setUserName(record.getUserName());
        po.setReadStartTime(record.getReadStartTime());
        po.setReadEndTime(record.getReadEndTime());
        po.setReadDuration(record.getReadDuration());
        po.setIpAddress(record.getIpAddress());
        po.setDeviceType(record.getDeviceType());
        po.setReadStatus(record.getReadStatus());
        po.setCreateBy(record.getCreateBy());
        po.setCreateTime(record.getCreateTime());
        po.setUpdateBy(record.getUpdateBy());
        po.setUpdateTime(record.getUpdateTime());
        po.setDelFlag(record.getDelFlag());
        po.setTenantCode(record.getTenantCode());
        return po;
    }
}