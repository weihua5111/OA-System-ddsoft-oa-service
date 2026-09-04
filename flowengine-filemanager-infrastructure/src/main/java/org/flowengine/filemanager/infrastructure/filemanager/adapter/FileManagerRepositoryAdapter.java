package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 文件管理仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class FileManagerRepositoryAdapter implements FileManagerRepository {

    private final FeFileManagerMapper fileManagerMapper;

    @Override
    public Optional<FileLibrary> findById(Long id) {
        FeFileManagerPO po = fileManagerMapper.selectById(id);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public FileLibrary save(FileLibrary fileLibrary) {
        FeFileManagerPO po = convertToPO(fileLibrary);
        fileManagerMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public FileLibrary update(FileLibrary fileLibrary) {
        FeFileManagerPO po = convertToPO(fileLibrary);
        fileManagerMapper.updateById(po);
        return convertToDomain(po);
    }

    @Override
    public void deleteById(Long id) {
        fileManagerMapper.deleteById(id);
    }

    @Override
    public Optional<FileLibrary> findByPath(String filePath) {
        // 简化实现，实际应该根据 Mapper 的具体方法实现
        return Optional.empty();
    }

    @Override
    public List<FileLibrary> findByParentId(Long parentId) {
        // 简化实现，实际应该根据 Mapper 的具体方法实现
        return List.of();
    }

    @Override
    public List<FileLibrary> findByName(String fileName) {
        // 简化实现，实际应该根据 Mapper 的具体方法实现
        return List.of();
    }

    @Override
    public boolean existsByPath(String filePath) {
        // 简化实现，实际应该根据 Mapper 的具体方法实现
        return false;
    }

    @Override
    public List<Map<String, Object>> selectLibraryList(String userId) {
        return fileManagerMapper.selectLibraryList(userId);
    }

    @Override
    public List<Map<String, Object>> selectFileList(String fileName, String fileType, String recycleFlag,
                                                     String createBy, Long libraryId, Long fileParentId,
                                                     int offset, int limit) {
        return fileManagerMapper.selectFileList(fileName, fileType, recycleFlag, createBy, libraryId, fileParentId, offset, limit);
    }

    /**
     * 将领域模型转换为持久化模型
     * @param fileLibrary 领域模型
     * @return 持久化模型
     */
    private FeFileManagerPO convertToPO(FileLibrary fileLibrary) {
        if (fileLibrary == null) {
            return null;
        }
        
        FeFileManagerPO po = new FeFileManagerPO();
        po.setId(fileLibrary.getId());
        po.setFileName(fileLibrary.getFileName());
        po.setFileSize(fileLibrary.getFileSize());
        po.setFileType(fileLibrary.getFileType());
        po.setFileSuffix(fileLibrary.getFileSuffix());
        po.setFileHref(fileLibrary.getFileHref());
        po.setFilePath(fileLibrary.getFilePath());
        po.setFileParentId(fileLibrary.getFileParentId());
        po.setFileFloor(fileLibrary.getFileFloor());
        po.setFileParentPath(fileLibrary.getFileParentPath());
        po.setFileOrigUrl(fileLibrary.getFileOrigUrl());
        po.setVersionNum(fileLibrary.getVersionNum());
        po.setDelFlag(fileLibrary.getDelFlag());
        po.setRecycleFlag(fileLibrary.getRecycleFlag());
        po.setFileNum(fileLibrary.getFileNum());
        po.setLibraryFlag(fileLibrary.getLibraryFlag());
        po.setLibraryId(fileLibrary.getLibraryId());
        po.setLibraryType(fileLibrary.getLibraryType());
        po.setIsPublic(fileLibrary.getIsPublic());
        po.setDescription(fileLibrary.getDescription());
        po.setTags(fileLibrary.getTags());
        po.setSortOrder(fileLibrary.getSortOrder());
        po.setCreateBy(fileLibrary.getCreateBy());
        po.setCreateTime(fileLibrary.getCreateTime());
        po.setUpdateBy(fileLibrary.getUpdateBy());
        po.setUpdateTime(fileLibrary.getUpdateTime());
        po.setTenantCode(fileLibrary.getTenantCode());
        po.setRemark(fileLibrary.getRemark());
        po.setCover(fileLibrary.getCover());
        po.setTitle(fileLibrary.getTitle());
        po.setFontSize(fileLibrary.getFontSize());
        po.setTitleBackground(fileLibrary.getTitleBackground());
        po.setBackgroundColor(fileLibrary.getBackgroundColor());
        po.setBackgroundImageUrl(fileLibrary.getBackgroundImageUrl());
        po.setLayout(fileLibrary.getLayout());
        po.setTabNum(fileLibrary.getTabNum());
        po.setLibraryCategory(fileLibrary.getLibraryCategory());
        po.setIcon(fileLibrary.getIcon());
        po.setColor(fileLibrary.getColor());
        po.setStatus(fileLibrary.getStatus());
        
        return po;
    }

    /**
     * 将持久化模型转换为领域模型
     * @param po 持久化模型
     * @return 领域模型
     */
    private FileLibrary convertToDomain(FeFileManagerPO po) {
        if (po == null) {
            return null;
        }
        
        return FileLibrary.builder()
                .id(po.getId())
                .fileName(po.getFileName())
                .fileSize(po.getFileSize())
                .fileType(po.getFileType())
                .fileSuffix(po.getFileSuffix())
                .fileHref(po.getFileHref())
                .filePath(po.getFilePath())
                .fileParentId(po.getFileParentId())
                .fileFloor(po.getFileFloor())
                .fileParentPath(po.getFileParentPath())
                .fileOrigUrl(po.getFileOrigUrl())
                .versionNum(po.getVersionNum())
                .delFlag(po.getDelFlag())
                .recycleFlag(po.getRecycleFlag())
                .fileNum(po.getFileNum())
                .libraryFlag(po.getLibraryFlag())
                .libraryId(po.getLibraryId())
                .libraryType(po.getLibraryType())
                .isPublic(po.getIsPublic())
                .description(po.getDescription())
                .tags(po.getTags())
                .sortOrder(po.getSortOrder())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .tenantCode(po.getTenantCode())
                .remark(po.getRemark())
                .cover(po.getCover())
                .title(po.getTitle())
                .fontSize(po.getFontSize())
                .titleBackground(po.getTitleBackground())
                .backgroundColor(po.getBackgroundColor())
                .backgroundImageUrl(po.getBackgroundImageUrl())
                .layout(po.getLayout())
                .tabNum(po.getTabNum())
                .libraryCategory(po.getLibraryCategory())
                .icon(po.getIcon())
                .color(po.getColor())
                .status(po.getStatus())
                .build();
    }
}