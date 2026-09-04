package org.flowengine.filemanager.application.filemanager.service;

import cn.hutool.core.util.IdUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.dto.*;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.*;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 20260330-文件管理-增强服务
 * 包含：最近访问、收藏、版本管理、分片上传
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
public class FeFileManagerEnhancedService {

    private final FeFileUserRecordMapper recordMapper;
    private final FeFileVersionMapper versionMapper;
    private final FeFileUploadSliceMapper sliceMapper;
    private final FileManagerRepository fileManagerRepository;

    public FeFileManagerEnhancedService(FeFileUserRecordMapper recordMapper,
                                       FeFileVersionMapper versionMapper,
                                       FeFileUploadSliceMapper sliceMapper,
                                       FileManagerRepository fileManagerRepository) {
        this.recordMapper = recordMapper;
        this.versionMapper = versionMapper;
        this.sliceMapper = sliceMapper;
        this.fileManagerRepository = fileManagerRepository;
    }

    // ==================== 最近访问 ====================

    /**
     * 20260330-记录最近访问
     */
    public void recordRecentAccess(String userId, Long fileId, String fileName, String fileType) {
        FeFileUserRecordPO po = new FeFileUserRecordPO();
        po.setUserId(userId);
        po.setFileId(fileId);
        po.setFileName(fileName);
        po.setFileType(fileType);
        po.setType(FeFileUserRecordPO.TYPE_RECENT);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateTime(LocalDateTime.now());
        recordMapper.insert(po);
    }

    /**
     * 20260330-获取最近访问列表
     */
    public Map<String, Object> getRecentAccessList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<FeFileUserRecordPO> records = recordMapper.selectRecentListWithFile(userId, offset, pageSize);
        int total = recordMapper.countByUserAndType(userId, FeFileUserRecordPO.TYPE_RECENT);
        return Map.of("list", records, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    // ==================== 收藏功能 ====================

    /**
     * 20260904-收藏/取消收藏文件
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleFavorite(String userId, Long fileId, int actionType) {
        int count = recordMapper.countByUserAndFileAndType(userId, fileId, FeFileUserRecordPO.TYPE_FAVORITE);
        if (actionType == 1) {
            if (count > 0) {
                return true;
            }
            var file = fileManagerRepository.findById(fileId);
            if (file.isEmpty()) {
                return false;
            }
            var fileLibrary = file.get();
            FeFileUserRecordPO po = new FeFileUserRecordPO();
            po.setUserId(userId);
            po.setFileId(fileId);
            po.setFileName(fileLibrary.getFileName());
            po.setFileType(fileLibrary.getFileType());
            po.setType(FeFileUserRecordPO.TYPE_FAVORITE);
            po.setCreateTime(LocalDateTime.now());
            po.setUpdateTime(LocalDateTime.now());
            recordMapper.insert(po);
        } else {
            if (count == 0) {
                return true;
            }
            recordMapper.deleteByUserAndFileAndType(userId, fileId, FeFileUserRecordPO.TYPE_FAVORITE);
        }
        return true;
    }

    /**
     * 20260330-获取收藏列表
     */
    public Map<String, Object> getFavoriteList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<FeFileUserRecordPO> records = recordMapper.selectFavoriteListWithFile(userId, offset, pageSize);
        int total = recordMapper.countByUserAndType(userId, FeFileUserRecordPO.TYPE_FAVORITE);
        return Map.of("list", records, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260330-检查文件是否已收藏
     */
    public boolean isFavorited(String userId, Long fileId) {
        return recordMapper.countByUserAndFileAndType(userId, fileId, FeFileUserRecordPO.TYPE_FAVORITE) > 0;
    }

    /**
     * 20260330-批量检查文件是否已收藏
     */
    public Set<Long> getFavoritedFileIds(String userId, List<Long> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return Collections.emptySet();
        }
        List<Long> favoritedIds = recordMapper.selectFavoriteFileIdsByUserId(userId);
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
        int maxVersion = versionMapper.selectMaxVersionNum(fileId);
        int newVersion = maxVersion + 1;
        versionMapper.clearCurrentVersion(fileId);
        FeFileVersionPO po = new FeFileVersionPO();
        po.setFileId(fileId);
        po.setVersionNum(newVersion);
        po.setFileName(fileName);
        po.setFileSize(fileSize);
        po.setFileSuffix(fileSuffix);
        po.setFilePath(filePath);
        po.setFileHref(fileHref);
        po.setVersionType(versionType);
        po.setChangeDesc(changeDesc);
        po.setCreateBy(createBy);
        po.setCreateTime(LocalDateTime.now());
        po.setIsCurrent(1);
        versionMapper.insert(po);
        return po.getId();
    }

    /**
     * 20260330-获取文件版本列表
     */
    public Map<String, Object> getVersionList(Long fileId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<FeFileVersionPO> versions = versionMapper.selectHistoryVersions(fileId, offset, pageSize);
        int total = versionMapper.countHistoryVersions(fileId);
        FeFileVersionPO current = versionMapper.selectCurrentVersion(fileId);
        return Map.of("current", current, "history", versions, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260330-恢复历史版本
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean restoreVersion(Long historyVersionId) {
        FeFileVersionPO historyVersion = versionMapper.selectById(historyVersionId);
        if (historyVersion == null) {
            return false;
        }
        versionMapper.clearCurrentVersion(historyVersion.getFileId());
        versionMapper.setCurrentVersion(historyVersionId);
        return true;
    }

    // ==================== 分片上传 ====================

    /**
     * 20260330-初始化分片上传
     */
    @Transactional(rollbackFor = Exception.class)
    public String initSliceUpload(FeFileSliceInitDTO dto, String userId) {
        String uploadId = IdUtil.fastSimpleUUID();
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
            po.setStatus(FeFileUploadSlicePO.STATUS_UPLOADING);
            po.setCreateBy(userId);
            po.setCreateTime(LocalDateTime.now());
            po.setExpireTime(LocalDateTime.now().plusHours(2));
            sliceMapper.insert(po);
        }
        return uploadId;
    }

    /**
     * 20260330-检查已上传的分片
     */
    public List<Integer> getUploadedSlices(String uploadId) {
        List<FeFileUploadSlicePO> slices = sliceMapper.selectByUploadId(uploadId);
        List<Integer> uploaded = new ArrayList<>();
        for (FeFileUploadSlicePO slice : slices) {
            if (slice.getSlicePath() != null && !slice.getSlicePath().isEmpty()) {
                uploaded.add(slice.getSliceIndex());
            }
        }
        return uploaded;
    }

    /**
     * 20260330-保存分片信息
     */
    public void saveSliceInfo(String uploadId, int sliceIndex, String slicePath, String sliceHash) {
        List<FeFileUploadSlicePO> slices = sliceMapper.selectByUploadId(uploadId);
        for (FeFileUploadSlicePO slice : slices) {
            if (slice.getSliceIndex() == sliceIndex) {
                slice.setSlicePath(slicePath);
                slice.setSliceHash(sliceHash);
                sliceMapper.updateById(slice);
                break;
            }
        }
    }

    /**
     * 20260330-检查是否所有分片都已上传
     */
    public boolean isAllSlicesUploaded(String uploadId) {
        FeFileUploadSlicePO first = sliceMapper.selectFirstByUploadId(uploadId);
        if (first == null) {
            return false;
        }
        int uploaded = sliceMapper.countByUploadId(uploadId);
        return uploaded >= first.getChunkTotal();
    }

    /**
     * 20260330-合并分片（由异步任务执行）
     */
    public FeFileUploadSlicePO getMergeInfo(String uploadId) {
        return sliceMapper.selectFirstByUploadId(uploadId);
    }

    /**
     * 20260330-获取分片列表（用于取消上传）
     */
    public List<FeFileUploadSlicePO> getMergeInfoList(String uploadId) {
        return sliceMapper.selectByUploadId(uploadId);
    }

    /**
     * 20260330-标记上传完成
     * 20260515-陈伟华-修正方法名避免重载冲突
     */
    public void markMergeComplete(String uploadId) {
        List<FeFileUploadSlicePO> slices = sliceMapper.selectByUploadId(uploadId);
        int total = slices.size();
        sliceMapper.updateStatusAndChunkByUploadId(uploadId, FeFileUploadSlicePO.STATUS_MERGED, total);
    }

    /**
     * 20260330-标记上传失败
     * 20260515-陈伟华-修正方法名避免重载冲突
     */
    public void markMergeFailed(String uploadId) {
        sliceMapper.updateStatusAndChunkByUploadId(uploadId, FeFileUploadSlicePO.STATUS_FAILED, 0);
    }

    /**
     * 20260330-查询过期上传任务并清理
     */
    @Transactional(rollbackFor = Exception.class)
    public int cleanupExpiredUploads() {
        List<FeFileUploadSlicePO> expired = sliceMapper.selectExpiredRecords(LocalDateTime.now());
        Set<String> uploadIds = new HashSet<>();
        for (FeFileUploadSlicePO po : expired) {
            uploadIds.add(po.getUploadId());
        }
        for (String uploadId : uploadIds) {
            sliceMapper.deleteByUploadId(uploadId);
        }
        return uploadIds.size();
    }

    // ==================== 20260604 常用文件 ====================

    /**
     * 20260604-获取常用文件列表
     */
    public Map<String, Object> getCommonUseList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> records = recordMapper.selectCommonUseListWithFile(userId, offset, pageSize);
        int total = recordMapper.countByUserAndType(userId, FeFileUserRecordPO.TYPE_COMMON);
        return Map.of("list", records, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260604-从常用文件移除
     */
    @Transactional(rollbackFor = Exception.class)
    public void removeFromCommonUse(String userId, Long fileId) {
        recordMapper.deleteByUserAndFileAndType(userId, fileId, FeFileUserRecordPO.TYPE_COMMON);
    }

    /**
     * 20260604-批量从常用文件移除
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchRemoveFromCommonUse(String userId, List<Long> fileIds) {
        for (Long fileId : fileIds) {
            recordMapper.deleteByUserAndFileAndType(userId, fileId, FeFileUserRecordPO.TYPE_COMMON);
        }
    }

    /**
     * 20260604-获取用户收藏文件ID列表
     */
    public List<Long> getFavoriteFileIds(String userId) {
        return recordMapper.selectFavoriteFileIdsByUserId(userId);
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
