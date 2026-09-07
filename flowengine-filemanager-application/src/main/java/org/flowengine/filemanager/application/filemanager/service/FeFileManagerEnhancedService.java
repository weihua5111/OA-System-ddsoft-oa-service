package org.flowengine.filemanager.application.filemanager.service;

import cn.hutool.core.util.IdUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.dto.*;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileUploadSlice;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileVersion;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileUserRecordRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileUploadSliceRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileVersionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.Optional;

/**
 * 20260330-文件管理-增强服务
 * 包含：最近访问、收藏、版本管理、分片上传
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
public class FeFileManagerEnhancedService {

    // 常量定义（原 PO 类中的常量）
    private static final int TYPE_RECENT = 1;
    private static final int TYPE_FAVORITE = 3;
    private static final int TYPE_COMMON = 2;
    private static final String STATUS_UPLOADING = "uploading";
    private static final String STATUS_MERGED = "merged";
    private static final String STATUS_FAILED = "failed";

    private final FileUserRecordRepository userRecordRepository;
    private final FileUploadSliceRepository uploadSliceRepository;
    private final FileManagerRepository fileManagerRepository;
    private final FileVersionRepository fileVersionRepository;

    public FeFileManagerEnhancedService(FileUserRecordRepository userRecordRepository,
                                       FileUploadSliceRepository uploadSliceRepository,
                                       FileManagerRepository fileManagerRepository,
                                       FileVersionRepository fileVersionRepository) {
        this.userRecordRepository = userRecordRepository;
        this.uploadSliceRepository = uploadSliceRepository;
        this.fileManagerRepository = fileManagerRepository;
        this.fileVersionRepository = fileVersionRepository;
    }

    // ==================== 最近访问 ====================

    /**
     * 20260330-记录最近访问
     */
    public void recordRecentAccess(String userId, Long fileId, String fileName, String fileType) {
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return;
        }
        var fileLibrary = file.get();
        
        // 简化实现：直接使用 Repository 的保存方法
        // 实际需要转换为 FileUserRecord 领域对象
        // 暂时保持原有逻辑，后续需要创建 FileUserRecord 聚合
        /*
        FeFileUserRecordPO po = new FeFileUserRecordPO();
        po.setUserId(userId);
        po.setFileId(fileId);
        po.setFileName(fileName);
        po.setFileType(fileType);
        po.setType(TYPE_RECENT);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateTime(LocalDateTime.now());
        // 暂时需要保留 Mapper 调用，需要实现 FileUserRecordRepository 的完整方法
        // recordMapper.insert(po);
        */
        log.warn("recordRecentAccess 方法暂未完全实现，需要 FileUserRecord 领域对象支持");
    }

    /**
     * 20260330-获取最近访问列表
     */
    public Map<String, Object> getRecentAccessList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        // 暂时需要保留 Mapper 调用，需要实现 FileUserRecordRepository 的完整方法
        // List<FeFileUserRecordPO> records = recordMapper.selectRecentListWithFile(userId, offset, pageSize);
        // int total = recordMapper.countByUserAndType(userId, TYPE_RECENT);
        // return Map.of("list", records, "total", total, "pageNo", pageNo, "pageSize", pageSize);

        // 临时返回空列表
        return Map.of("list", List.of(), "total", 0, "pageNo", pageNo, "pageSize", pageSize);
    }

    // ==================== 收藏功能 ====================

    /**
     * 20260904-收藏/取消收藏文件
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleFavorite(String userId, Long fileId, int actionType) {
        boolean exists = userRecordRepository.existsByUserAndFileAndType(userId, fileId, TYPE_FAVORITE);
        if (actionType == 1) {
            if (exists) {
                return true;
            }
            var file = fileManagerRepository.findById(fileId);
            if (file.isEmpty()) {
                return false;
            }
            var fileLibrary = file.get();
            // 需要转换为 FileUserRecord 领域对象
            // 暂时保持原有逻辑
            /*
            FeFileUserRecordPO po = new FeFileUserRecordPO();
            po.setUserId(userId);
            po.setFileId(fileId);
            po.setFileName(fileLibrary.getFileName());
            po.setFileType(fileLibrary.getFileType());
            po.setType(TYPE_FAVORITE);
            po.setCreateTime(LocalDateTime.now());
            po.setUpdateTime(LocalDateTime.now());
            // recordMapper.insert(po);
            */
            log.warn("toggleFavorite 方法暂未完全实现，需要 FileUserRecord 领域对象支持");
        } else {
            if (!exists) {
                return true;
            }
            userRecordRepository.deleteByUserAndFileAndType(userId, fileId, TYPE_FAVORITE);
        }
        return true;
    }

    /**
     * 20260330-获取收藏列表
     */
    public Map<String, Object> getFavoriteList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        // 暂时需要保留 Mapper 调用
        // List<FeFileUserRecordPO> records = recordMapper.selectFavoriteListWithFile(userId, offset, pageSize);
        // int total = recordMapper.countByUserAndType(userId, TYPE_FAVORITE);
        // return Map.of("list", records, "total", total, "pageNo", pageNo, "pageSize", pageSize);
        
        // 临时返回空列表
        return Map.of("list", List.of(), "total", 0, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260330-检查文件是否已收藏
     */
    public boolean isFavorited(String userId, Long fileId) {
        return userRecordRepository.existsByUserAndFileAndType(userId, fileId, TYPE_FAVORITE);
    }

    /**
     * 20260330-批量检查文件是否已收藏
     */
    public Set<Long> getFavoritedFileIds(String userId, List<Long> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return Collections.emptySet();
        }
        List<Long> favoritedIds = userRecordRepository.findFavoriteFileIdsByUserId(userId);
        Set<Long> result = new HashSet<>();
        for (Long id : favoritedIds) {
            if (fileIds.contains(id)) {
                result.add(id);
            }
        }
        return result;
    }

    // ==================== 版本管理 ====================

    /**
     * 20260330-创建新版本记录
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createVersion(Long fileId, String fileName, Long fileSize, String fileSuffix,
                              String filePath, String fileHref, String versionType,
                              String changeDesc, String createBy) {
        // 查询当前最大版本号
        Integer maxVersionNum = fileVersionRepository.findMaxVersionNum(fileId);
        int newVersionNum = (maxVersionNum != null ? maxVersionNum : 0) + 1;
        
        // 清除当前版本标记
        fileVersionRepository.clearCurrentVersion(fileId);
        
        // 创建新版本
        FileVersion version = FileVersion.builder()
            .fileId(fileId)
            .versionNum(newVersionNum)
            .fileName(fileName)
            .fileSize(fileSize)
            .fileSuffix(fileSuffix)
            .filePath(filePath)
            .fileHref(fileHref)
            .versionType(versionType)
            .changeDesc(changeDesc)
            .createBy(createBy)
            .createTime(LocalDateTime.now())
            .isCurrent(1)
            .build();
        
        FileVersion savedVersion = fileVersionRepository.save(version);
        
        // 设置为当前版本
        fileVersionRepository.setCurrentVersion(savedVersion.getId());
        
        log.info("创建版本成功: fileId={}, versionNum={}", fileId, newVersionNum);
        return savedVersion.getId();
    }

    /**
     * 20260330-获取文件版本列表
     */
    public Map<String, Object> getVersionList(Long fileId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        
        // 查询历史版本
        List<FileVersion> versions = fileVersionRepository.findHistoryVersions(fileId, offset, pageSize);
        
        // 查询当前版本
        Optional<FileVersion> currentVersion = fileVersionRepository.findCurrentVersion(fileId);
        
        // 查询总数
        int total = fileVersionRepository.countHistoryVersions(fileId);
        
        List<Map<String, Object>> history = versions.stream()
            .map(v -> {
                Map<String, Object> map = new HashMap<>();
                map.put("id", v.getId());
                map.put("fileId", v.getFileId());
                map.put("versionNum", v.getVersionNum());
                map.put("fileName", v.getFileName());
                map.put("fileSize", v.getFileSize());
                map.put("fileSuffix", v.getFileSuffix());
                map.put("filePath", v.getFilePath());
                map.put("fileHref", v.getFileHref());
                map.put("versionType", v.getVersionType());
                map.put("changeDesc", v.getChangeDesc());
                map.put("createBy", v.getCreateBy());
                map.put("createTime", v.getCreateTime());
                map.put("isCurrent", v.getIsCurrent());
                return map;
            })
            .toList();
        
        Map<String, Object> current = null;
        if (currentVersion.isPresent()) {
            var cv = currentVersion.get();
            current = Map.of(
                "id", cv.getId(),
                "versionNum", cv.getVersionNum(),
                "fileName", cv.getFileName(),
                "createTime", cv.getCreateTime()
            );
        }
        
        return Map.of("current", current, "history", history, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260330-恢复历史版本
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean restoreVersion(Long historyVersionId) {
        var version = fileVersionRepository.findById(historyVersionId);
        if (version.isEmpty()) {
            log.warn("版本不存在: versionId={}", historyVersionId);
            return false;
        }
        
        var v = version.get();
        Long fileId = v.getFileId();
        
        // 清除当前版本标记
        fileVersionRepository.clearCurrentVersion(fileId);
        
        // 设置恢复的版本为当前版本
        fileVersionRepository.setCurrentVersion(historyVersionId);
        
        // 更新主文件的版本信息
        var file = fileManagerRepository.findById(fileId);
        if (file.isPresent()) {
            var fileLibrary = file.get();
            var updatedFile = FileLibrary.builder()
                .id(fileLibrary.getId())
                .fileName(fileLibrary.getFileName())
                .fileSize(fileLibrary.getFileSize())
                .fileType(fileLibrary.getFileType())
                .fileSuffix(fileLibrary.getFileSuffix())
                .fileHref(v.getFileHref())
                .filePath(v.getFilePath())
                .fileParentId(fileLibrary.getFileParentId())
                .fileFloor(fileLibrary.getFileFloor())
                .fileParentPath(fileLibrary.getFileParentPath())
                .fileOrigUrl(fileLibrary.getFileOrigUrl())
                .versionNum(v.getVersionNum())
                .delFlag(fileLibrary.getDelFlag())
                .recycleFlag(fileLibrary.getRecycleFlag())
                .fileNum(fileLibrary.getFileNum())
                .libraryFlag(fileLibrary.getLibraryFlag())
                .libraryId(fileLibrary.getLibraryId())
                .libraryType(fileLibrary.getLibraryType())
                .isPublic(fileLibrary.getIsPublic())
                .description(fileLibrary.getDescription())
                .tags(fileLibrary.getTags())
                .sortOrder(fileLibrary.getSortOrder())
                .createBy(fileLibrary.getCreateBy())
                .createTime(fileLibrary.getCreateTime())
                .updateBy(v.getCreateBy())
                .updateTime(LocalDateTime.now())
                .tenantCode(fileLibrary.getTenantCode())
                .remark(fileLibrary.getRemark())
                .cover(fileLibrary.getCover())
                .title(fileLibrary.getTitle())
                .fontSize(fileLibrary.getFontSize())
                .titleBackground(fileLibrary.getTitleBackground())
                .backgroundColor(fileLibrary.getBackgroundColor())
                .backgroundImageUrl(fileLibrary.getBackgroundImageUrl())
                .layout(fileLibrary.getLayout())
                .tabNum(fileLibrary.getTabNum())
                .libraryCategory(fileLibrary.getLibraryCategory())
                .icon(fileLibrary.getIcon())
                .color(fileLibrary.getColor())
                .status(fileLibrary.getStatus())
                .build();
            
            fileManagerRepository.update(updatedFile);
        }
        
        log.info("恢复版本成功: versionId={}, fileId={}", historyVersionId, fileId);
        return true;
    }

    // ==================== 分片上传 ====================

    /**
     * 20260330-初始化分片上传
     */
    @Transactional(rollbackFor = Exception.class)
    public String initSliceUpload(FeFileSliceInitDTO dto, String userId) {
        String uploadId = IdUtil.fastSimpleUUID();
        // 需要转换为 FileUploadSlice 领域对象
        // 暂时保持原有逻辑
        /*
        for (int i = 0; i < dto.getChunkTotal(); i++) {
            FeFileUploadSlicePO po = new FeFileUploadSlicePO();
            po.setUploadId(uploadId);
            po.setFileName(dto.getFileName());
            po.setFileSize(dto.getFileSize());
            po.setFileSuffix(dto.getFileSuffix());
            po.setFileType(dto.getFileType());
            po.setSliceIndex(i);
            po.setSliceSize(dto.getSliceSize());
            po.setChunkTotal(dto.getChunkTotal());
            po.setChunkUploaded(0);
            po.setStatus(STATUS_UPLOADING);
            po.setCreateBy(userId);
            po.setCreateTime(LocalDateTime.now());
            po.setExpireTime(LocalDateTime.now().plusHours(2));
            // sliceMapper.insert(po);
        }
        */
        log.warn("initSliceUpload 方法暂未完全实现，需要 FileUploadSlice 领域对象支持");
        return uploadId;
    }

    /**
     * 20260330-检查已上传的分片
     */
    public List<Integer> getUploadedSlices(String uploadId) {
        List<FileUploadSlice> slices = uploadSliceRepository.findByUploadId(uploadId);
        List<Integer> uploaded = new ArrayList<>();
        for (FileUploadSlice slice : slices) {
            // 需要检查分片是否已上传
            // 暂时返回空列表
        }
        return uploaded;
    }

    /**
     * 20260330-保存分片信息
     */
    public void saveSliceInfo(String uploadId, int sliceIndex, String slicePath, String sliceHash) {
        List<FileUploadSlice> slices = uploadSliceRepository.findByUploadId(uploadId);
        for (FileUploadSlice slice : slices) {
            // 需要更新分片信息
            // 暂时为空实现
            break;
        }
    }

    /**
     * 20260330-检查是否所有分片都已上传
     */
    public boolean isAllSlicesUploaded(String uploadId) {
        List<FileUploadSlice> slices = uploadSliceRepository.findByUploadId(uploadId);
        if (slices.isEmpty()) {
            return false;
        }
        
        // 检查是否所有分片都已上传
        return slices.stream().allMatch(slice -> "1".equals(slice.getStatus()));
    }

    /**
     * 20260330-合并分片（由异步任务执行）
     */
    public Map<String, Object> getMergeInfo(String uploadId) {
        // 需要转换为 Map 对象
        // 暂时返回空 Map
        return Map.of();
    }

    /**
     * 20260330-获取分片列表（用于取消上传）
     */
    public List<Map<String, Object>> getMergeInfoList(String uploadId) {
        List<FileUploadSlice> slices = uploadSliceRepository.findByUploadId(uploadId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (FileUploadSlice slice : slices) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", slice.getId());
            map.put("uploadId", slice.getUploadId());
            map.put("fileName", slice.getFileName());
            map.put("fileSize", slice.getFileSize());
            map.put("fileSuffix", slice.getFileSuffix());
            map.put("fileType", slice.getFileType());
            map.put("sliceIndex", slice.getSliceIndex());
            map.put("sliceSize", slice.getSliceSize());
            map.put("slicePath", slice.getSlicePath());
            map.put("sliceHash", slice.getSliceHash());
            map.put("chunkTotal", slice.getChunkTotal());
            map.put("chunkUploaded", slice.getChunkUploaded());
            map.put("status", slice.getStatus());
            map.put("createBy", slice.getCreateBy());
            map.put("createTime", slice.getCreateTime());
            map.put("expireTime", slice.getExpireTime());
            result.add(map);
        }
        return result;
    }

    /**
     * 20260330-标记上传完成
     * 20260515-陈伟华-修正方法名避免重载冲突
     */
    public void markMergeComplete(String uploadId) {
        uploadSliceRepository.updateStatusByUploadId(uploadId, STATUS_MERGED);
    }

    /**
     * 20260330-标记上传失败
     * 20260515-陈伟华-修正方法名避免重载冲突
     */
    public void markMergeFailed(String uploadId) {
        uploadSliceRepository.updateStatusByUploadId(uploadId, STATUS_FAILED);
    }

    /**
     * 20260330-查询过期上传任务并清理
     */
    @Transactional(rollbackFor = Exception.class)
    public int cleanupExpiredUploads() {
        // 需要实现查询过期记录的逻辑
        // 暂时返回 0
        return 0;
    }

    // ==================== 20260604 常用文件 ====================

    /**
     * 20260604-获取常用文件列表
     */
    public Map<String, Object> getCommonUseList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        // 暂时需要保留 Mapper 调用
        // List<Map<String, Object>> records = recordMapper.selectCommonUseListWithFile(userId, offset, pageSize);
        // int total = recordMapper.countByUserAndType(userId, TYPE_COMMON);
        // return Map.of("list", records, "total", total, "pageNo", pageNo, "pageSize", pageSize);
        
        // 临时返回空列表
        return Map.of("list", List.of(), "total", 0, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260604-从常用文件移除
     */
    @Transactional(rollbackFor = Exception.class)
    public void removeFromCommonUse(String userId, Long fileId) {
        userRecordRepository.deleteByUserAndFileAndType(userId, fileId, TYPE_COMMON);
    }

    /**
     * 20260604-批量从常用文件移除
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchRemoveFromCommonUse(String userId, List<Long> fileIds) {
        for (Long fileId : fileIds) {
            userRecordRepository.deleteByUserAndFileAndType(userId, fileId, TYPE_COMMON);
        }
    }

    /**
     * 20260604-获取用户收藏文件ID列表
     */
    public List<Long> getFavoriteFileIds(String userId) {
        return userRecordRepository.findFavoriteFileIdsByUserId(userId);
    }

    // ==================== 20260603 浏览次数统计 ====================

    /**
     * 20260904-增加文件浏览次数
     */
    public void incrementBrowseCount(Long fileId) {
        fileManagerRepository.incrementBrowseCount(fileId);
    }

    /**
     * 20260904-获取文件浏览次数
     */
    public Integer getBrowseCount(Long fileId) {
        // 简化实现：需要在 Repository 中添加 getBrowseCount 方法
        // 暂时返回 0
        return 0;
    }

    /**
     * 20260904-重置文件浏览次数
     */
    public void resetBrowseCount(Long fileId) {
        // 简化实现：需要在 Repository 中添加 resetBrowseCount 方法
        // 暂时为空实现
    }

    /**
     * 20260904-获取热门文件列表（按浏览次数排序）
     */
    public Map<String, Object> getHotFiles(int pageNo, int pageSize) {
        // 简化实现：需要在 Repository 中添加 selectHotFiles 和 selectHotFilesCount 方法
        // 暂时返回空列表
        return Map.of("list", List.of(), "total", 0, "pageNo", pageNo, "pageSize", pageSize);
    }
}
