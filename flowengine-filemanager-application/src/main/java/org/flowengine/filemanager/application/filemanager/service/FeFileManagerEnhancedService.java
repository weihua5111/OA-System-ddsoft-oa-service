package org.flowengine.filemanager.application.filemanager.service;

import cn.hutool.core.util.IdUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.filemanager.application.filemanager.dto.*;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileUploadSlice;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileVersion;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileUserRecordRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileUploadSliceRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileVersionRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.*;
import java.util.Optional;

/**
 * 20260330-文件管理-增强服务
 * 包含：版本管理、分片上传
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 * 20260909-优化：移除重复的用户文件记录功能（已在FeFileUserRecordService中实现）
 */
@Slf4j
@Service
public class FeFileManagerEnhancedService {

    // 常量定义（原 PO 类中的常量）
    private static final int TYPE_RECENT = 1;
    private static final int TYPE_FAVORITE = 3;
    private static final int TYPE_COMMON = 2;

    private final FileUserRecordRepository userRecordRepository;
    private final FileUploadSliceRepository uploadSliceRepository;
    private final FileManagerRepository fileManagerRepository;
    private final FileVersionRepository fileVersionRepository;
    /** 20261115-chenweihua：P0-02 覆盖保存前归档旧内容需要存储端口 */
    private final FileStorage fileStorage;

    public FeFileManagerEnhancedService(FileUserRecordRepository userRecordRepository,
                                       FileUploadSliceRepository uploadSliceRepository,
                                       FileManagerRepository fileManagerRepository,
                                       FileVersionRepository fileVersionRepository,
                                       FileStorage fileStorage) {
        this.userRecordRepository = userRecordRepository;
        this.uploadSliceRepository = uploadSliceRepository;
        this.fileManagerRepository = fileManagerRepository;
        this.fileVersionRepository = fileVersionRepository;
        this.fileStorage = fileStorage;
    }

    // ==================== 版本管理 ====================

    /**
     * 20261115-chenweihua：P0-02 覆盖保存前归档当前内容。
     * OnlyOffice 回调原先直接覆盖物理文件再递增 version_num，旧内容永久丢失、误保存不可回滚。
     * 本方法把旧内容复制到独立版本文件并写 fe_file_version（isCurrent=0 历史快照，
     * 主表始终代表当前内容）。物理复制在事务外执行（规范 §3.1 事务内禁文件 I/O），
     * 落库为单条 insert 天然原子；复制失败抛异常拒绝本次覆盖保存，绝不静默丢历史。
     *
     * @param fileId     文件ID
     * @param changeDesc 归档说明
     * @param operator   操作人（回调侧取会话编辑者，取不到用系统标识）
     * @return 版本记录ID；文件不存在/文件夹/物理文件缺失时返回 null（调用方继续保存）
     */
    public Long archiveCurrentContent(Long fileId, String changeDesc, String operator) {
        var fileOpt = fileManagerRepository.findById(fileId);
        if (fileOpt.isEmpty()) {
            return null;
        }
        FileLibrary file = fileOpt.get();
        if ("folder".equals(file.getFileType())) {
            return null;
        }
        String physicalPath = fileStorage.resolvePhysicalPath(file.getFilePath(), file.getFileHref());
        if (physicalPath == null || !fileStorage.exists(physicalPath)) {
            log.warn("[VersionArchive] 物理文件缺失，跳过归档: fileId={}, filePath={}", fileId, file.getFilePath());
            return null;
        }

        Integer maxVersionNum = fileVersionRepository.findMaxVersionNum(fileId);
        int newVersionNum = (maxVersionNum != null ? maxVersionNum : 0) + 1;
        String suffix = file.getFileSuffix();
        String versionFileName = "v" + newVersionNum + "_" + IdUtil.fastSimpleUUID()
                + (suffix == null || suffix.isEmpty() ? "" : "." + suffix);
        String versionPath = fileStorage.buildFilePath(FileStorage.MODULE_FILEMANAGER, versionFileName);
        try (InputStream in = fileStorage.open(physicalPath)) {
            fileStorage.write(in, versionPath);
        } catch (Exception e) {
            log.error("[VersionArchive] 归档复制失败，拒绝覆盖保存: fileId={}", fileId, e);
            throw new ServiceException("保存前版本归档失败，已中止覆盖以保护原内容");
        }

        FileVersion version = FileVersion.builder()
                .fileId(fileId)
                .versionNum(newVersionNum)
                .fileName(file.getFileName())
                .fileSize(fileStorage.size(versionPath))
                .fileSuffix(suffix)
                .filePath(versionPath)
                .fileHref(fileStorage.buildRelativePath(FileStorage.MODULE_FILEMANAGER, versionFileName))
                .versionType("history")
                .changeDesc(changeDesc)
                .createBy(operator)
                .createTime(LocalDateTime.now())
                .isCurrent(0)
                .build();
        FileVersion saved = fileVersionRepository.save(version);
        log.info("[VersionArchive] 覆盖保存前归档完成: fileId={}, versionNum={}, versionId={}",
                fileId, newVersionNum, saved.getId());
        return saved.getId();
    }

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
     * ✅ 20260910-完善：实现分片初始化逻辑
     */
    @Transactional(rollbackFor = Exception.class)
    public String initSliceUpload(FeFileSliceInitDTO dto, String userId) {
        String uploadId = IdUtil.fastSimpleUUID();
        
        // 为每个分片创建 FileUploadSlice 领域对象
        for (int i = 0; i < dto.getChunkTotal(); i++) {
            FileUploadSlice slice = FileUploadSlice.builder()
                .uploadId(uploadId)
                .fileName(dto.getFileName())
                .fileSize(dto.getFileSize())
                .fileSuffix(dto.getFileSuffix())
                .fileType(dto.getFileType())
                .sliceIndex(i)
                .sliceSize(dto.getSliceSize())
                .chunkTotal(dto.getChunkTotal())
                .chunkUploaded(0)
                .status(FileUploadSlice.STATUS_UPLOADING)
                .createBy(userId)
                .createTime(LocalDateTime.now())
                .expireTime(LocalDateTime.now().plusHours(2))
                .build();
            
            uploadSliceRepository.save(slice);
        }
        
        log.info("分片上传初始化成功: uploadId={}, chunkTotal={}, userId={}", 
            uploadId, dto.getChunkTotal(), userId);
        return uploadId;
    }

    /**
     * 20260330-检查已上传的分片
     * ✅ 20260910-完善：返回已上传的分片索引列表
     */
    public List<Integer> getUploadedSlices(String uploadId) {
        List<FileUploadSlice> slices = uploadSliceRepository.findByUploadId(uploadId);
        return slices.stream()
            .filter(slice -> "1".equals(slice.getStatus()) || 
                            FileUploadSlice.STATUS_MERGED.equals(slice.getStatus()))
            .map(FileUploadSlice::getSliceIndex)
            .sorted()
            .toList();
    }

    /**
     * 20260330-保存分片信息
     * ✅ 20260910-完善：更新分片路径和哈希值
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveSliceInfo(String uploadId, int sliceIndex, String slicePath, String sliceHash) {
        List<FileUploadSlice> slices = uploadSliceRepository.findByUploadId(uploadId);
        
        for (FileUploadSlice slice : slices) {
            if (slice.getSliceIndex().equals(sliceIndex)) {
                // 更新分片信息
                FileUploadSlice updatedSlice = FileUploadSlice.builder()
                    .id(slice.getId())
                    .uploadId(slice.getUploadId())
                    .fileName(slice.getFileName())
                    .fileSize(slice.getFileSize())
                    .fileSuffix(slice.getFileSuffix())
                    .fileType(slice.getFileType())
                    .sliceIndex(slice.getSliceIndex())
                    .sliceSize(slice.getSliceSize())
                    .slicePath(slicePath)
                    .sliceHash(sliceHash)
                    .chunkTotal(slice.getChunkTotal())
                    .chunkUploaded(slice.getChunkUploaded() + 1)
                    .status("1") // 标记为已上传
                    .createBy(slice.getCreateBy())
                    .createTime(slice.getCreateTime())
                    .expireTime(slice.getExpireTime())
                    .build();
                
                uploadSliceRepository.update(updatedSlice);
                log.debug("分片信息更新成功: uploadId={}, sliceIndex={}", uploadId, sliceIndex);
                break;
            }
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
     * ✅ 20260910-完善：返回合并信息
     */
    public Map<String, Object> getMergeInfo(String uploadId) {
        List<FileUploadSlice> slices = uploadSliceRepository.findByUploadId(uploadId);
        
        if (slices.isEmpty()) {
            return Map.of(
                "uploadId", uploadId,
                "exists", false,
                "message", "上传记录不存在"
            );
        }
        
        // 统计分片信息
        int totalSlices = slices.size();
        int uploadedSlices = (int) slices.stream()
            .filter(slice -> "1".equals(slice.getStatus()) || 
                            FileUploadSlice.STATUS_MERGED.equals(slice.getStatus()))
            .count();
        
        FileUploadSlice firstSlice = slices.get(0);
        
        return Map.of(
            "uploadId", uploadId,
            "exists", true,
            "fileName", firstSlice.getFileName(),
            "fileSize", firstSlice.getFileSize(),
            "fileType", firstSlice.getFileType(),
            "totalSlices", totalSlices,
            "uploadedSlices", uploadedSlices,
            "progress", totalSlices == 0 ? 0 : (uploadedSlices * 100 / totalSlices),
            "status", uploadedSlices == totalSlices ? "ready_to_merge" : "uploading",
            "message", uploadedSlices == totalSlices ? "所有分片已上传，可以合并" : 
                     "已上传 " + uploadedSlices + "/" + totalSlices + " 个分片"
        );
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
            map.put("status", slice.getStatus());
            map.put("chunkUploaded", slice.getChunkUploaded());
            map.put("chunkTotal", slice.getChunkTotal());
            map.put("createTime", slice.getCreateTime());
            map.put("expireTime", slice.getExpireTime());
            result.add(map);
        }
        return result;
    }

    /**
     * 20260330-取消分片上传
     * ✅ 20260910-完善：使用批量删除优化性能
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelSliceUpload(String uploadId) {
        int deletedCount = uploadSliceRepository.deleteByUploadId(uploadId);
        log.info("取消分片上传成功: uploadId={}, deletedCount={}", uploadId, deletedCount);
        return deletedCount > 0;
    }

    /**
     * 20260909-标记合并完成
     * ✅ 20260910-完善：更新分片状态为已合并
     */
    @Transactional(rollbackFor = Exception.class)
    public void markMergeComplete(String uploadId) {
        int updatedCount = uploadSliceRepository.updateStatusByUploadId(uploadId, FileUploadSlice.STATUS_MERGED);
        log.info("标记合并完成: uploadId={}, updatedCount={}", uploadId, updatedCount);
    }

    /**
     * 20260909-标记合并失败
     * ✅ 20260910-完善：更新分片状态为失败
     */
    @Transactional(rollbackFor = Exception.class)
    public void markMergeFailed(String uploadId) {
        int updatedCount = uploadSliceRepository.updateStatusByUploadId(uploadId, FileUploadSlice.STATUS_FAILED);
        log.warn("标记合并失败: uploadId={}, updatedCount={}", uploadId, updatedCount);
    }

    /**
     * 20260909-清理过期上传记录
     * ✅ 20260910-完善：实现过期记录清理
     */
    @Transactional(rollbackFor = Exception.class)
    public int cleanupExpiredUploads() {
        LocalDateTime expireTime = LocalDateTime.now();
        int deletedCount = uploadSliceRepository.deleteExpiredByExpireTime(expireTime);
        log.info("清理过期上传记录完成: expireTime={}, deletedCount={}", expireTime, deletedCount);
        return deletedCount;
    }

    /**
     * ✅ 20260910-扫描物理文件存在状态（高性能版本）
     * 扫描所有文件的物理存在状态并更新数据库标记
     * 优化：分批处理、批量更新、并发检查
     * 
     * ✅ 20261003-陈伟华：修复与定时任务 FileExistsCheckTask 口径不一致——
     * 1) 文件夹（dir/folder）为逻辑节点恒存在，统一标记 file_exists=1 并刷新检查时间，
     *    此前 continue 跳过导致残留历史误判的 0、检查时间不更新；
     * 2) 文件物理存在性统一走 FileExistsUtils.physicalFileExists（按存储根目录/basePath 反推），
     *    替代裸 new File() 相对路径判断，与列表查询/定时任务/完整性检查口径完全一致。
     * 
     * @param userId 操作用户ID
     * @param userName 操作用户名
     * @return 扫描结果统计
     */
    public Map<String, Object> scanPhysicalFiles(String userId, String userName) {
        log.info("开始扫描物理文件，操作者: userId={}, userName={}", userId, userName);
        
        int totalFiles = 0;
        int existingFiles = 0;
        int missingFiles = 0;
        int errorFiles = 0;
        
        try {
            // 分批处理，每批500个文件
            int batchSize = 500;
            int offset = 0;
            boolean hasMore = true;
            
            while (hasMore) {
                // 分批查询文件
                List<Map<String, Object>> batchFiles = fileManagerRepository.selectFilesBatch(offset, batchSize);
                
                if (batchFiles == null || batchFiles.isEmpty()) {
                    hasMore = false;
                    break;
                }
                
                totalFiles += batchFiles.size();
                log.info("处理批次: offset={}, size={}", offset, batchFiles.size());
                
                // 批量检查物理文件存在性
                List<Map<String, Object>> fileExistsUpdates = new java.util.ArrayList<>();
                
                for (Map<String, Object> file : batchFiles) {
                    try {
                        Object idObj = file.get("id");
                        if (idObj == null) {
                            continue;
                        }
                        Long fileId = ((Number) idObj).longValue();
                        String fileType = firstString(file, "fileType", "file_type");
                        String filePath = firstString(file, "filePath", "file_path");
                        String fileHref = firstString(file, "fileHref", "file_href");
                        
                        // 文件夹为逻辑节点恒存在：标记 1 并刷新检查时间（与定时任务 FileExistsCheckTask 口径一致）
                        if (fileType != null && (fileType.equals("dir") || fileType.equals("folder"))) {
                            Map<String, Object> updateData = new java.util.HashMap<>();
                            updateData.put("fileId", fileId);
                            updateData.put("fileExists", 1);
                            updateData.put("checkTime", LocalDateTime.now());
                            fileExistsUpdates.add(updateData);
                            existingFiles++;
                            continue;
                        }
                        
                        // 物理存在性统一走公共工具（含下载URL/相对路径按存储根目录反推）
                        boolean fileExists = FileExistsUtils.physicalFileExists(filePath, fileHref);
                        
                        // 收集更新数据
                        Map<String, Object> updateData = new java.util.HashMap<>();
                        updateData.put("fileId", fileId);
                        updateData.put("fileExists", fileExists ? 1 : 0);
                        updateData.put("checkTime", LocalDateTime.now());
                        fileExistsUpdates.add(updateData);
                        
                        if (fileExists) {
                            existingFiles++;
                        } else {
                            missingFiles++;
                            log.debug("物理文件不存在: id={}, fileName={}, filePath={}", 
                                fileId, firstString(file, "fileName", "file_name"), filePath);
                        }
                        
                    } catch (Exception e) {
                        errorFiles++;
                        log.error("扫描文件失败: id={}, error={}", file.get("id"), e.getMessage());
                    }
                }
                
                // 批量更新数据库
                if (!fileExistsUpdates.isEmpty()) {
                    fileManagerRepository.batchUpdateFileExists(fileExistsUpdates);
                }
                
                offset += batchSize;
                
                // 如果获取的文件数少于批次大小，说明是最后一批
                if (batchFiles.size() < batchSize) {
                    hasMore = false;
                }
            }
            
            log.info("物理文件扫描完成: total={}, existing={}, missing={}, errors={}", 
                totalFiles, existingFiles, missingFiles, errorFiles);
            
            // 确保 userName 不为 null
            String safeUserName = userName != null ? userName : "system";
            
            return Map.of(
                "totalFiles", totalFiles,
                "existingFiles", existingFiles,
                "missingFiles", missingFiles,
                "errorFiles", errorFiles,
                "operator", safeUserName,
                "scanTime", LocalDateTime.now()
            );
            
        } catch (Exception e) {
            log.error("扫描物理文件异常", e);
            throw new RuntimeException("扫描物理文件失败: " + e.getMessage(), e);
        }
    }

    /**
     * 开发时间：2026-09-11
     * 作者：chenweihua
     * 说明：兼容 MyBatis 驼峰别名与历史下划线 key
     */
    private static String firstString(Map<String, Object> map, String... keys) {
        if (map == null) {
            return null;
        }
        for (String key : keys) {
            Object value = map.get(key);
            if (value != null) {
                return value.toString();
            }
        }
        return null;
    }
}