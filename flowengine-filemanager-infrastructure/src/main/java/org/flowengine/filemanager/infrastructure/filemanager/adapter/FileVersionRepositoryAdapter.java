package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileVersion;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileVersionRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileVersionMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileVersionPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 文件版本仓储适配器实现
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class FileVersionRepositoryAdapter implements FileVersionRepository {

    private final FeFileVersionMapper fileVersionMapper;

    @Override
    public Optional<FileVersion> findById(Long id) {
        FeFileVersionPO po = fileVersionMapper.selectById(id);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public List<FileVersion> findByFileId(Long fileId) {
        List<FeFileVersionPO> pos = fileVersionMapper.selectByFileId(fileId);
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public Optional<FileVersion> findCurrentVersion(Long fileId) {
        FeFileVersionPO po = fileVersionMapper.selectCurrentVersion(fileId);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public List<FileVersion> findHistoryVersions(Long fileId, int offset, int limit) {
        List<FeFileVersionPO> pos = fileVersionMapper.selectHistoryVersions(fileId, offset, limit);
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public int countHistoryVersions(Long fileId) {
        return fileVersionMapper.countHistoryVersions(fileId);
    }

    @Override
    public int findMaxVersionNum(Long fileId) {
        return fileVersionMapper.selectMaxVersionNum(fileId);
    }

    @Override
    public FileVersion save(FileVersion fileVersion) {
        FeFileVersionPO po = convertToPO(fileVersion);
        fileVersionMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public int clearCurrentVersion(Long fileId) {
        return fileVersionMapper.clearCurrentVersion(fileId);
    }

    @Override
    public int setCurrentVersion(Long id) {
        return fileVersionMapper.setCurrentVersion(id);
    }

    @Override
    public int deleteByFileId(Long fileId) {
        return fileVersionMapper.deleteByFileId(fileId);
    }

    /**
     * 将持久化模型转换为领域模型
     * @param po 持久化模型
     * @return 领域模型
     */
    private FileVersion convertToDomain(FeFileVersionPO po) {
        if (po == null) {
            return null;
        }
        return FileVersion.builder()
                .id(po.getId())
                .fileId(po.getFileId())
                .versionNum(po.getVersionNum())
                .fileName(po.getFileName())
                .fileSize(po.getFileSize())
                .fileSuffix(po.getFileSuffix())
                .filePath(po.getFilePath())
                .fileHref(po.getFileHref())
                .versionType(po.getVersionType())
                .changeDesc(po.getChangeDesc())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .isCurrent(po.getIsCurrent())
                .build();
    }

    /**
     * 将领域模型转换为持久化模型
     * @param fileVersion 领域模型
     * @return 持久化模型
     */
    private FeFileVersionPO convertToPO(FileVersion fileVersion) {
        if (fileVersion == null) {
            return null;
        }
        FeFileVersionPO po = new FeFileVersionPO();
        po.setId(fileVersion.getId());
        po.setFileId(fileVersion.getFileId());
        po.setVersionNum(fileVersion.getVersionNum());
        po.setFileName(fileVersion.getFileName());
        po.setFileSize(fileVersion.getFileSize());
        po.setFileSuffix(fileVersion.getFileSuffix());
        po.setFilePath(fileVersion.getFilePath());
        po.setFileHref(fileVersion.getFileHref());
        po.setVersionType(fileVersion.getVersionType());
        po.setChangeDesc(fileVersion.getChangeDesc());
        po.setCreateBy(fileVersion.getCreateBy());
        po.setCreateTime(fileVersion.getCreateTime());
        po.setIsCurrent(fileVersion.getIsCurrent());
        return po;
    }
}
