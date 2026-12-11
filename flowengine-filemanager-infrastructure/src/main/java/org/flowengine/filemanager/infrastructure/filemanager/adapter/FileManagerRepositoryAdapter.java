package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.value.FileSearchQuery;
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
 * 开发时间：2026-09-07
 * 作者：chenweihua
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
    public List<FileLibrary> findByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return fileManagerMapper.selectByIds(ids).stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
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
    public List<Map<String, Object>> selectLibraryList(String userId) {
        return fileManagerMapper.selectLibraryList(userId);
    }

    @Override
    public List<Map<String, Object>> selectFileList(String fileName, String fileType, String recycleFlag,
                                                     String createBy, Long libraryId, Long fileParentId,
                                                     int offset, int limit) {
        return fileManagerMapper.selectFileList(fileName, fileType, recycleFlag, createBy, libraryId, fileParentId, offset, limit);
    }

    @Override
    public Integer selectFileListCount(String fileName, String fileType, String recycleFlag,
                                         String createBy, Long libraryId, Long fileParentId) {
        return fileManagerMapper.selectFileListCount(fileName, fileType, recycleFlag, createBy, libraryId, fileParentId);
    }

    @Override
    public List<Map<String, Object>> selectFileByMd5(String fileMd5, String createBy) {
        return fileManagerMapper.selectFileByMd5(fileMd5, createBy);
    }

    @Override
    public List<Map<String, Object>> selectRootFiles(String userId, String recycleFlag) {
        return fileManagerMapper.selectRootFiles(userId, recycleFlag);
    }

    @Override
    public List<Map<String, Object>> selectRootFilesPage(String userId, String recycleFlag, int offset, int limit) {
        return fileManagerMapper.selectRootFilesPage(userId, recycleFlag, offset, limit);
    }

    @Override
    public Integer selectRootFilesCount(String userId, String recycleFlag) {
        return fileManagerMapper.selectRootFilesCount(userId, recycleFlag);
    }

    @Override
    public Integer countVisibleFiles(String userId) {
        Integer count = fileManagerMapper.countVisibleFiles(userId);
        return count == null ? 0 : count;
    }

    @Override
    public List<Map<String, Object>> selectChildFiles(Long parentId, String userId, String recycleFlag) {
        return fileManagerMapper.selectChildFiles(parentId, userId, recycleFlag);
    }

    @Override
    public List<Map<String, Object>> selectChildFilesPage(Long parentId, String userId, String recycleFlag, int offset, int limit) {
        return fileManagerMapper.selectChildFilesPage(parentId, userId, recycleFlag, offset, limit);
    }

    @Override
    public Integer selectChildFilesCount(Long parentId, String userId, String recycleFlag) {
        return fileManagerMapper.selectChildFilesCount(parentId, userId, recycleFlag);
    }

    /** 性能优化——递归取文件夹下所有层级文档，直接委托同名 Mapper SQL */
    @Override
    public List<Map<String, Object>> selectDescendantFiles(Long parentId, String userId, int limit) {
        return fileManagerMapper.selectDescendantFiles(parentId, userId, limit);
    }

    @Override
    public List<Map<String, Object>> selectGroupFolderFiles(Long parentId, String keyword, int offset, int limit) {
        return fileManagerMapper.selectGroupFolderFiles(parentId, keyword, offset, limit);
    }

    @Override
    public Integer selectGroupFolderFilesCount(Long parentId, String keyword) {
        return fileManagerMapper.selectGroupFolderFilesCount(parentId, keyword);
    }

    @Override
    public List<String> selectHrefsByParent(Long parentId) {
        return fileManagerMapper.selectHrefsByParent(parentId);
    }

    @Override
    public List<Map<String, Object>> selectAllFolders(String userId) {
        return fileManagerMapper.selectAllFolders(userId);
    }

    @Override
    public List<Map<String, Object>> selectAllTreeFiles(String userId) {
        return fileManagerMapper.selectAllTreeFiles(userId);
    }

    @Override
    public List<Map<String, Object>> selectRecentFiles(String userId, int offset, int limit) {
        return fileManagerMapper.selectRecentFiles(userId, offset, limit);
    }

    @Override
    public Integer selectRecentFilesCount(String userId) {
        return fileManagerMapper.selectRecentFilesCount(userId);
    }

    @Override
    public List<Map<String, Object>> selectFavoriteFiles(String userId, int offset, int limit) {
        return fileManagerMapper.selectFavoriteFiles(userId, offset, limit);
    }

    @Override
    public Integer selectFavoriteFilesCount(String userId) {
        return fileManagerMapper.selectFavoriteFilesCount(userId);
    }

    @Override
    public void insertRecentAccess(String userId, Long fileId) {
        fileManagerMapper.insertRecentAccess(userId, fileId);
    }

    @Override
    public List<Map<String, Object>> selectChildFolders(Long parentId, String userId) {
        return fileManagerMapper.selectChildFolders(parentId, userId);
    }

    @Override
    public List<Map<String, Object>> selectFilesInLibraryByName(Long libraryId, String fileName, String userId) {
        return fileManagerMapper.selectFilesInLibraryByName(libraryId, fileName, userId);
    }

    @Override
    public List<Map<String, Object>> searchFilesInLibrary(Long libraryId, String keyword, String userId, int offset, int limit) {
        return fileManagerMapper.searchFilesInLibrary(libraryId, keyword, userId, offset, limit);
    }

    @Override
    public Integer searchFilesInLibraryCount(Long libraryId, String keyword, String userId) {
        return fileManagerMapper.searchFilesInLibraryCount(libraryId, keyword, userId);
    }

    @Override
    public List<Map<String, Object>> selectFileTree(Long parentId, String userId) {
        return fileManagerMapper.selectFileTree(parentId, userId);
    }

    // P1-10 高级筛选走查询对象；旧散参签名已在仓储接口保留为 default 委托，这里只实现新口径
    @Override
    public List<Map<String, Object>> searchAllFiles(FileSearchQuery query) {
        return fileManagerMapper.searchAllFiles(query);
    }

    @Override
    public Integer searchAllFilesCount(FileSearchQuery query) {
        return fileManagerMapper.searchAllFilesCount(query);
    }

    @Override
    public void incrementBrowseCount(Long fileId) {
        fileManagerMapper.incrementBrowseCount(fileId);
    }

    @Override
    public Integer getBrowseCount(Long fileId) {
        return fileManagerMapper.getBrowseCount(fileId);
    }

    @Override
    public int resetBrowseCount(Long fileId) {
        return fileManagerMapper.resetBrowseCount(fileId);
    }

    @Override
    public List<Map<String, Object>> getHotFiles(int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        return fileManagerMapper.getHotFiles(offset, pageSize);
    }

    @Override
    public int batchUpdateRecycleFlag(List<Long> ids, String recycleFlag) {
        return fileManagerMapper.batchUpdateRecycleFlag(ids, recycleFlag);
    }

    @Override
    public List<Map<String, Object>> selectColumnList(Long libraryId, String userId) {
        return fileManagerMapper.selectColumnList(libraryId, userId);
    }

    @Override
    public int updateFileTop(Long fileId, String isTop, String userId) {
        return fileManagerMapper.updateFileTop(fileId, isTop, userId);
    }

    @Override
    public List<Map<String, Object>> selectTagsWithCount(String userId) {
        return fileManagerMapper.selectTagsWithCount(userId);
    }

    @Override
    public int updateTags(Long fileId, String tags, String userId) {
        return fileManagerMapper.updateTags(fileId, tags, userId);
    }

    @Override
    public int updateContent(Long fileId, String fileHref, String filePath, Long fileSize,
                             String fileMd5, Integer versionNum, String userId) {
        return fileManagerMapper.updateContent(fileId, fileHref, filePath, fileSize, fileMd5, versionNum, userId);
    }

    @Override
    public int incrementDownloadCount(Long fileId) {
        return fileManagerMapper.incrementDownloadCount(fileId);
    }

    @Override
    public int updateVersionNum(Long fileId, Integer versionNum, String userId) {
        return fileManagerMapper.updateVersionNum(fileId, versionNum, userId);
    }

    @Override
    public Optional<FileLibrary> selectByFileHref(String fileHref) {
        FeFileManagerPO po = fileManagerMapper.selectByFileHref(fileHref);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public List<FileLibrary> selectByFileHrefs(List<String> fileHrefs) {
        List<FeFileManagerPO> pos = fileManagerMapper.selectByFileHrefs(fileHrefs);
        if (pos == null) {
            return null;
        }
        // Collectors.toList 保留 null 元素（调用方依赖 po != null 判空语义），不可换 Stream.toList
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public Optional<FileLibrary> selectLatestByFileHref(String fileHref) {
        FeFileManagerPO po = fileManagerMapper.selectLatestByFileHref(fileHref);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public Optional<FileLibrary> selectLatestByFilePath(String filePath) {
        FeFileManagerPO po = fileManagerMapper.selectLatestByFilePath(filePath);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public Long findIdByPathOrHref(String path) {
        return fileManagerMapper.selectIdByPathOrHref(path);
    }

    @Override
    public int batchDeleteByIds(List<Long> ids) {
        return fileManagerMapper.batchDeleteByIds(ids);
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
        po.setFileMd5(fileLibrary.getFileMd5());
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
        po.setCoverUrl(fileLibrary.getCover());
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
        po.setFileExists(fileLibrary.getFileExists());
        po.setFileExistsCheckTime(fileLibrary.getFileExistsCheckTime());
        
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
                .fileMd5(po.getFileMd5())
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
                .cover(po.getCoverUrl() != null ? po.getCoverUrl() : po.getCover())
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
                .fileExists(po.getFileExists())
                .fileExistsCheckTime(po.getFileExistsCheckTime())
                .build();
    }

    @Override
    public List<Map<String, Object>> selectAllFiles() {
        return fileManagerMapper.selectAllFiles();
    }

    @Override
    public int updateFileExists(Long fileId, int fileExists, java.time.LocalDateTime checkTime) {
        return fileManagerMapper.updateFileExists(fileId, fileExists, checkTime);
    }

    @Override
    public int batchUpdateFileExists(List<Map<String, Object>> updates) {
        return fileManagerMapper.batchUpdateFileExists(updates);
    }

    @Override
    public List<Map<String, Object>> selectFilesBatch(int offset, int batchSize) {
        return fileManagerMapper.selectFilesBatch(offset, batchSize);
    }

    @Override
    public int updateSortOrder(Long fileId, Integer sortOrder, String updateBy, java.time.LocalDateTime updateTime) {
        return fileManagerMapper.updateSortOrder(fileId, sortOrder, updateBy, updateTime);
    }

    @Override
    public List<Long> selectDescendantIds(Long rootId) {
        return fileManagerMapper.selectDescendantIds(rootId);
    }

    @Override
    public List<Map<String, Object>> selectTreeNodesByRoot(Long rootId) {
        return fileManagerMapper.selectTreeNodesByRoot(rootId);
    }

    @Override
    public List<Map<String, Object>> selectPhysicalPathsByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return fileManagerMapper.selectPhysicalPathsByIds(ids);
    }

    @Override
    public int updatePlacement(Long fileId, Integer fileFloor, String fileParentPath, String updateBy, java.time.LocalDateTime updateTime) {
        return fileManagerMapper.updatePlacement(fileId, fileFloor, fileParentPath, updateBy, updateTime);
    }

    @Override
    public Long sumFileSizeByCreateBy(String createBy) {
        Long sum = fileManagerMapper.sumFileSizeByCreateBy(createBy);
        return sum == null ? 0L : sum;
    }

    @Override
    public java.util.Map<String, Object> selectStorageOverview() {
        return fileManagerMapper.selectStorageOverview();
    }

    @Override
    public java.util.List<java.util.Map<String, Object>> selectCapacityByUser(int limit) {
        return fileManagerMapper.selectCapacityByUser(limit);
    }
}