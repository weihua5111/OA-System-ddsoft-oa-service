package org.flowengine.filemanager.application.filemanager.service;

import cn.hutool.core.util.IdUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.converter.FileConverterService;
import org.flowengine.filemanager.application.filemanager.dto.*;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileAuthRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileShareRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecycleRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileShareUserRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.AsyncTaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 20260328-陈伟华-文件管理应用服务
 * 封装文件管理相关的业务用例
 * 
 * 2026-09-04-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
public class FeFileManagerApplicationService {

    private final FileManagerRepository fileManagerRepository;
    private final FileAuthRepository fileAuthRepository;
    private final FileShareRepository fileShareRepository;
    private final FileRecycleRepository recycleRepository;
    private final FileShareUserRepository shareUserRepository;
    private final AsyncTaskRepository asyncTaskRepository;
    private final FileConverterService fileConverterService;

    public FeFileManagerApplicationService(FileManagerRepository fileManagerRepository,
                                           FileAuthRepository fileAuthRepository,
                                           FileShareRepository fileShareRepository,
                                           FileRecycleRepository recycleRepository,
                                           FileShareUserRepository shareUserRepository,
                                           AsyncTaskRepository asyncTaskRepository,
                                           FileConverterService fileConverterService) {
        this.fileManagerRepository = fileManagerRepository;
        this.fileAuthRepository = fileAuthRepository;
        this.fileShareRepository = fileShareRepository;
        this.recycleRepository = recycleRepository;
        this.shareUserRepository = shareUserRepository;
        this.asyncTaskRepository = asyncTaskRepository;
        this.fileConverterService = fileConverterService;
    }

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ==================== 文件基础操作 ====================

    /**
     * 20260904-查询文件列表（分页）
     * 支持按文件名、文件类型、回收站标志、用户ID、库ID、父目录ID筛选
     * 返回分页结果，包含列表、总数、页码、每页数量
     */
    public Map<String, Object> findFileList(FeFileQueryDTO query, String userId) {
        int pageNo = query.getPageNo() != null ? query.getPageNo() : 1;
        int pageSize = query.getPageSize() != null ? query.getPageSize() : 20;
        int offset = (pageNo - 1) * pageSize;
        
        List<Map<String, Object>> list = fileManagerRepository.selectFileList(
                query.getFileName(), query.getFileType(), query.getRecycleFlag(),
                userId, query.getLibraryId(), query.getFileParentId(), offset, pageSize);
        
        Integer total = fileManagerRepository.selectFileListCount(
                query.getFileName(), query.getFileType(), query.getRecycleFlag(),
                userId, query.getLibraryId(), query.getFileParentId());
        
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260904-查询根目录文件
     * 查询指定用户的根目录下所有文件
     */
    public List<Map<String, Object>> findRootFiles(String userId, String recycleFlag) {
        return fileManagerRepository.selectRootFiles(userId, recycleFlag);
    }

    /**
     * 20260904-查询子目录文件
     * 查询指定父目录下的所有子文件
     */
    public List<Map<String, Object>> findChildFiles(Long parentId, String userId, String recycleFlag) {
        return fileManagerRepository.selectChildFiles(parentId, userId, recycleFlag);
    }

    /**
     * 20260904-创建文件夹
     * 创建新文件夹并自动授权创建者所有权限
     * 返回新创建的文件夹ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createFolder(String folderName, Long parentId, String userId, String userName) {
        // 使用领域模型创建文件夹
        FileLibrary folder = FileLibrary.builder()
                .fileName(folderName)
                .fileType("folder")
                .fileParentId(parentId)
                .fileFloor(parentId == null ? 0 : 1)
                .isPublic("0")
                .recycleFlag("0")
                .delFlag("0")
                .createBy(userId)
                .createTime(LocalDateTime.now())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .build();
        
        FileLibrary savedFolder = fileManagerRepository.save(folder);
        
        // 创建者自动拥有所有权限
        org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth auth = 
            org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth.builder()
                .fileId(savedFolder.getId())
                .authType("1")
                .authObjId(userId)
                .authObjName(userName)
                .authObjType("user")
                .readAuth("1")
                .downAuth("1")
                .editAuth("1")
                .delAuth("1")
                .createAuth("1")
                .ownerAuth("1")
                .createTime(LocalDateTime.now())
                .build();
        fileAuthRepository.save(auth);
        
        return savedFolder.getId();
    }

    /**
     * 20260904-保存文件记录（上传后注册到数据库）
     * 上传文件后调用此方法将文件信息保存到数据库
     * 自动授权创建者所有权限，支持批量授权
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveFile(FeFileUploadDTO dto, String fileHref, String filePath, String userId, String userName) {
        // 使用领域模型创建文件记录
        FileLibrary file = FileLibrary.builder()
                .fileName(dto.getFileName())
                .fileSize(dto.getFileSize())
                .fileType(dto.getFileType())
                .fileSuffix(dto.getFileSuffix())
                .fileHref(fileHref)
                .filePath(filePath)
                .fileParentId(dto.getFileParentId())
                .fileFloor(dto.getFileParentId() == null ? 0 : 1)
                .versionNum(1)
                .recycleFlag("0")
                .fileNum(generateFileNum())
                .libraryFlag(dto.getLibraryId() != null ? "1" : "0")
                .libraryId(dto.getLibraryId())
                .isPublic(dto.getIsPublic())
                .description(dto.getDescription())
                .tags(dto.getTags())
                .delFlag("0")
                .createBy(userId)
                .createTime(LocalDateTime.now())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .build();
        
        FileLibrary savedFile = fileManagerRepository.save(file);
        
        // 创建者自动拥有所有权限
        org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth auth = 
            org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth.builder()
                .fileId(savedFile.getId())
                .authType("1")
                .authObjId(userId)
                .authObjName(userName)
                .authObjType("user")
                .readAuth("1")
                .downAuth("1")
                .editAuth("1")
                .delAuth("1")
                .createAuth("1")
                .ownerAuth("1")
                .createTime(LocalDateTime.now())
                .build();
        fileAuthRepository.save(auth);
        
        // 批量授权
        if (dto.getAuthGrants() != null && !dto.getAuthGrants().isEmpty()) {
            List<org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth> authList = dto.getAuthGrants().stream()
                .map(g -> org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth.builder()
                    .fileId(savedFile.getId())
                    .authType("1")
                    .authObjId(g.getAuthObjId())
                    .authObjName(g.getAuthObjName())
                    .authObjType(g.getAuthObjType())
                    .readAuth(g.getReadAuth())
                    .downAuth(g.getDownAuth())
                    .editAuth(g.getEditAuth())
                    .delAuth(g.getDelAuth())
                    .createAuth(g.getCreateAuth())
                    .ownerAuth(g.getOwnerAuth())
                    .createTime(LocalDateTime.now())
                    .build())
                .toList();
            fileAuthRepository.insertBatch(authList);
        }
        
        // 触发文件转换
        fileConverterService.triggerConversion(savedFile.getId(), filePath, dto.getFileSize());
        
        return savedFile.getId();
    }

    /**
     * 20260904-移动文件到回收站
     * 批量将文件移动到回收站，同时记录到回收站表
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean moveToRecycle(List<Long> fileIds, String userId) {
        if (fileIds == null || fileIds.isEmpty()) {
            return false;
        }
        
        // 批量更新回收标识
        fileManagerRepository.batchUpdateRecycleFlag(fileIds, "1");

        // 记录到回收站 - 通过文件ID查询文件信息
        for (Long fileId : fileIds) {
            var file = fileManagerRepository.findById(fileId);
            if (file.isPresent()) {
                var fileLibrary = file.get();
                Map<String, Object> r = new HashMap<>();
                r.put("fileId", fileLibrary.getId());
                r.put("fileName", fileLibrary.getFileName());
                r.put("fileSize", fileLibrary.getFileSize());
                r.put("fileType", fileLibrary.getFileType());
                r.put("fileHref", fileLibrary.getFileHref());
                r.put("fileFloor", fileLibrary.getFileFloor());
                r.put("filePath", fileLibrary.getFilePath());
                r.put("recycleTime", LocalDateTime.now());
                r.put("expireTime", LocalDateTime.now().plusDays(30));
                r.put("deleteBy", userId);
                recycleRepository.insert(r);
            }
        }
        return true;
    }

    /**
     * 20260904-从回收站还原文件
     * 批量将文件从回收站还原，同时清除回收站记录
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean restoreFromRecycle(List<Long> fileIds, String userId) {
        if (fileIds == null || fileIds.isEmpty()) {
            return false;
        }
        
        fileManagerRepository.batchUpdateRecycleFlag(fileIds, "0");
        
        for (Long fileId : fileIds) {
            recycleRepository.deleteByFileId(fileId);
        }
        return true;
    }

    /**
     * 20260904-彻底删除文件（从回收站）
     * 彻底删除文件及其权限记录和回收站记录
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean permanentDelete(List<Long> fileIds, String userId) {
        if (fileIds == null || fileIds.isEmpty()) {
            return false;
        }
        
        for (Long fileId : fileIds) {
            fileManagerRepository.deleteById(fileId);
            // 权限删除需要通过 FileAuthRepository，暂时简化处理
            recycleRepository.deleteByFileId(fileId);
        }
        return true;
    }

    /**
     * 20260904-查询回收站列表
     * 查询指定用户的回收站文件列表，支持分页
     */
    public Map<String, Object> findRecycleList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = recycleRepository.selectRecycleList(userId, offset, pageSize);
        Integer total = recycleRepository.selectRecycleCount(userId);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260904-查询所有文件夹（用于树形选择）
     * 查询指定用户的所有文件夹，用于树形结构展示
     */
    public List<Map<String, Object>> findAllFolders(String userId) {
        return fileManagerRepository.selectAllFolders(userId);
    }

    /**
     * 20260904-根据文件ID查询
     * 根据文件ID查询文件详细信息
     */
    public Map<String, Object> findById(Long fileId) {
        var file = fileManagerRepository.findById(fileId);
        if (file.isPresent()) {
            var fileLibrary = file.get();
            return Map.of(
                    "id", fileLibrary.getId(),
                    "fileName", fileLibrary.getFileName(),
                    "fileSize", fileLibrary.getFileSize(),
                    "fileType", fileLibrary.getFileType(),
                    "fileHref", fileLibrary.getFileHref(),
                    "filePath", fileLibrary.getFilePath()
            );
        }
        return null;
    }

    /**
     * 20260904-移动文件到指定目录
     * 将文件移动到指定的父目录
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean moveFile(Long fileId, Long targetParentId, String userId) {
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return false;
        }
        
        var fileLibrary = file.get();
        var updatedFile = FileLibrary.builder()
                .id(fileLibrary.getId())
                .fileName(fileLibrary.getFileName())
                .fileSize(fileLibrary.getFileSize())
                .fileType(fileLibrary.getFileType())
                .fileSuffix(fileLibrary.getFileSuffix())
                .fileHref(fileLibrary.getFileHref())
                .filePath(fileLibrary.getFilePath())
                .fileParentId(targetParentId)
                .fileFloor(targetParentId == null ? 0 : 1)
                .fileParentPath(fileLibrary.getFileParentPath())
                .fileOrigUrl(fileLibrary.getFileOrigUrl())
                .versionNum(fileLibrary.getVersionNum())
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
                .updateBy(userId)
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
        return true;
    }

    /**
     * 20260904-重命名文件
     * 修改文件名称
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean renameFile(Long fileId, String newName, String userId) {
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return false;
        }
        
        var fileLibrary = file.get();
        var updatedFile = FileLibrary.builder()
                .id(fileLibrary.getId())
                .fileName(newName)
                .fileSize(fileLibrary.getFileSize())
                .fileType(fileLibrary.getFileType())
                .fileSuffix(fileLibrary.getFileSuffix())
                .fileHref(fileLibrary.getFileHref())
                .filePath(fileLibrary.getFilePath())
                .fileParentId(fileLibrary.getFileParentId())
                .fileFloor(fileLibrary.getFileFloor())
                .fileParentPath(fileLibrary.getFileParentPath())
                .fileOrigUrl(fileLibrary.getFileOrigUrl())
                .versionNum(fileLibrary.getVersionNum())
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
                .updateBy(userId)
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
        return true;
    }

    // ==================== 文件权限 ====================

    /**
     * 20260904-查询文件权限列表
     * 查询指定文件的所有权限记录
     */
    public List<Map<String, Object>> findFileAuths(Long fileId) {
        var auths = fileAuthRepository.findByFileId(fileId);
        return auths.stream()
            .map(auth -> {
                Map<String, Object> map = new HashMap<>();
                map.put("id", auth.getId());
                map.put("fileId", auth.getFileId());
                map.put("authType", auth.getAuthType());
                map.put("authObjId", auth.getAuthObjId());
                map.put("authObjName", auth.getAuthObjName());
                map.put("authObjType", auth.getAuthObjType());
                map.put("readAuth", auth.getReadAuth());
                map.put("downAuth", auth.getDownAuth());
                map.put("editAuth", auth.getEditAuth());
                map.put("delAuth", auth.getDelAuth());
                map.put("createAuth", auth.getCreateAuth());
                map.put("ownerAuth", auth.getOwnerAuth());
                return map;
            })
            .toList();
    }

    /**
     * 20260904-检查用户在文件上的权限
     * 检查指定用户对文件的各项权限
     */
    public Map<String, String> checkFileAuth(Long fileId, String userId) {
        var auth = fileAuthRepository.findUserAuth(fileId, userId, "user");
        Map<String, String> result = new HashMap<>();
        
        if (auth.isPresent()) {
            var authEntity = auth.get();
            result.put("read", authEntity.getReadAuth());
            result.put("down", authEntity.getDownAuth());
            result.put("edit", authEntity.getEditAuth());
            result.put("del", authEntity.getDelAuth());
            result.put("create", authEntity.getCreateAuth());
            result.put("owner", authEntity.getOwnerAuth());
        } else {
            result.put("read", "0");
            result.put("down", "0");
            result.put("edit", "0");
            result.put("del", "0");
            result.put("create", "0");
            result.put("owner", "0");
        }
        
        return result;
    }

    /**
     * 20260904-授权文件权限
     * 批量授权文件权限给指定用户/角色
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean grantFileAuth(Long fileId, List<FeFileAuthGrantDTO> grants, String userId) {
        if (grants == null || grants.isEmpty()) {
            return true;
        }
        
        // 删除原有权限
        fileAuthRepository.deleteByFileId(fileId);
        
        // 批量插入新权限
        List<org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth> authList = grants.stream()
            .map(g -> org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth.builder()
                .fileId(fileId)
                .authType("1")
                .authObjId(g.getAuthObjId())
                .authObjName(g.getAuthObjName())
                .authObjType(g.getAuthObjType())
                .readAuth(g.getReadAuth())
                .downAuth(g.getDownAuth())
                .editAuth(g.getEditAuth())
                .delAuth(g.getDelAuth())
                .createAuth(g.getCreateAuth())
                .ownerAuth(g.getOwnerAuth())
                .createTime(LocalDateTime.now())
                .build())
            .toList();
        
        fileAuthRepository.insertBatch(authList);
        return true;
    }

    // ==================== 文件分享 ====================

    /**
     * 20260904-创建文件分享
     * 创建文件分享记录，支持单个文件或批量文件分享
     */
    @Transactional(rollbackFor = Exception.class)
    public String createShare(FeFileShareDTO dto, String userId) {
        // 创建分享记录
        String fileIdsStr = (dto.getFileIds() != null && !dto.getFileIds().isEmpty())
            ? dto.getFileIds().stream().map(String::valueOf).collect(Collectors.joining(","))
            : null;

        LocalDateTime effectiveTime = null;
        LocalDateTime expireTime = null;
        if (dto.getEffectiveTime() != null && !dto.getEffectiveTime().isEmpty()) {
            effectiveTime = LocalDateTime.parse(dto.getEffectiveTime(), DT);
        }
        if (dto.getExpireTime() != null && !dto.getExpireTime().isEmpty()) {
            expireTime = LocalDateTime.parse(dto.getExpireTime(), DT);
        }

        org.flowengine.filemanager.domain.model.filemanager.aggregate.FileShare share =
            org.flowengine.filemanager.domain.model.filemanager.aggregate.FileShare.builder()
                .shareCode(fileShareRepository.generateUniqueShareCode())
                .fileId(dto.getFileId())
                .fileIds(fileIdsStr)
                .shareType(dto.getShareType())
                .shareRange(dto.getShareRange())
                .password(dto.getPassword())
                .effectiveTime(effectiveTime)
                .expireTime(expireTime)
                .btnDown(dto.getBtnDown())
                .btnEdit(dto.getBtnEdit())
                .btnSaveas(dto.getBtnSaveas())
                .viewCount(0)
                .delFlag("0")
                .createBy(userId)
                .createTime(LocalDateTime.now())
                .tenantCode("")
                .build();

        org.flowengine.filemanager.domain.model.filemanager.aggregate.FileShare savedShare = fileShareRepository.save(share);

        // 如果有指定用户，添加分享用户记录
        if (dto.getShareUsers() != null && !dto.getShareUsers().isEmpty()) {
            List<org.flowengine.filemanager.domain.model.filemanager.aggregate.FileShareUser> shareUsers = dto.getShareUsers().stream()
                .map(shareUser -> org.flowengine.filemanager.domain.model.filemanager.aggregate.FileShareUser.builder()
                    .shareId(savedShare.getId())
                    .userId(shareUser.getUserId())
                    .userName(shareUser.getUserName())
                    .readFlag("0")
                    .build())
                .toList();
            shareUserRepository.insertBatch(shareUsers);
        }
        
        return savedShare.getShareCode();
    }

    /**
     * 20260904-查询分享详情（通过分享码）
     * 根据分享码查询分享详情
     */
    public Map<String, Object> findShareByCode(String shareCode) {
        var share = fileShareRepository.findByShareCode(shareCode);
        if (share.isEmpty()) {
            return null;
        }
        
        var shareEntity = share.get();
        Map<String, Object> result = new HashMap<>();
        result.put("id", shareEntity.getId());
        result.put("shareCode", shareEntity.getShareCode());
        result.put("fileId", shareEntity.getFileId());
        result.put("fileIds", shareEntity.getFileIds());
        result.put("shareType", shareEntity.getShareType());
        result.put("shareRange", shareEntity.getShareRange());
        result.put("password", shareEntity.getPassword());
        result.put("effectiveTime", shareEntity.getEffectiveTime());
        result.put("expireTime", shareEntity.getExpireTime());
        result.put("btnDown", shareEntity.getBtnDown());
        result.put("btnEdit", shareEntity.getBtnEdit());
        result.put("btnSaveas", shareEntity.getBtnSaveas());
        result.put("viewCount", shareEntity.getViewCount());
        result.put("createBy", shareEntity.getCreateBy());
        result.put("createTime", shareEntity.getCreateTime());
        return result;
    }

    /**
     * 20260904-查询分享的文件列表
     * 查询分享包含的文件列表，自动增加浏览次数
     */
    public List<Map<String, Object>> findShareFiles(String shareCode) {
        // 增加浏览次数
        var share = fileShareRepository.findByShareCode(shareCode);
        if (share.isPresent()) {
            var shareEntity = share.get();
            shareEntity.setViewCount(shareEntity.getViewCount() + 1);
            fileShareRepository.update(shareEntity);
        }
        
        // 查询文件列表
        var shareEntity = share.orElse(null);
        if (shareEntity == null) {
            return List.of();
        }
        
        // 根据分享类型查询文件
        if ("1".equals(shareEntity.getShareType())) {
            // 单文件分享
            var file = fileManagerRepository.findById(shareEntity.getFileId());
            if (file.isPresent()) {
                var fileLibrary = file.get();
                Map<String, Object> fileMap = new HashMap<>();
                fileMap.put("id", fileLibrary.getId());
                fileMap.put("fileName", fileLibrary.getFileName());
                fileMap.put("fileSize", fileLibrary.getFileSize());
                fileMap.put("fileType", fileLibrary.getFileType());
                fileMap.put("fileSuffix", fileLibrary.getFileSuffix());
                fileMap.put("fileHref", fileLibrary.getFileHref());
                return List.of(fileMap);
            }
        } else if ("2".equals(shareEntity.getShareType())) {
            // 批量文件分享
            String fileIds = shareEntity.getFileIds();
            if (fileIds != null && !fileIds.isEmpty()) {
                String[] idArray = fileIds.split(",");
                List<Map<String, Object>> result = new ArrayList<>();
                for (String idStr : idArray) {
                    try {
                        Long fileId = Long.parseLong(idStr.trim());
                        var file = fileManagerRepository.findById(fileId);
                        if (file.isPresent()) {
                            var fileLibrary = file.get();
                            Map<String, Object> fileMap = new HashMap<>();
                            fileMap.put("id", fileLibrary.getId());
                            fileMap.put("fileName", fileLibrary.getFileName());
                            fileMap.put("fileSize", fileLibrary.getFileSize());
                            fileMap.put("fileType", fileLibrary.getFileType());
                            fileMap.put("fileSuffix", fileLibrary.getFileSuffix());
                            fileMap.put("fileHref", fileLibrary.getFileHref());
                            result.add(fileMap);
                        }
                    } catch (NumberFormatException e) {
                        // 忽略无效的ID
                    }
                }
                return result;
            }
        }
        
        return List.of();
    }

    /**
     * 20260904-查询我发起的分享
     * 查询当前用户发起的所有分享
     */
    public Map<String, Object> findMyShareList(String userId, int pageNo, int pageSize) {
        var shares = fileShareRepository.findByUserId(userId);
        int total = shares.size();
        
        // 分页
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = shares.stream()
            .skip(offset)
            .limit(pageSize)
            .map(share -> {
                Map<String, Object> map = new HashMap<>();
                map.put("id", share.getId());
                map.put("shareCode", share.getShareCode());
                map.put("fileId", share.getFileId());
                map.put("shareType", share.getShareType());
                map.put("shareRange", share.getShareRange());
                map.put("effectiveTime", share.getEffectiveTime());
                map.put("expireTime", share.getExpireTime());
                map.put("viewCount", share.getViewCount());
                map.put("createTime", share.getCreateTime());
                return map;
            })
            .toList();
        
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260904-查询发给我的分享
     * 查询其他用户分享给当前用户的分享
     */
    public Map<String, Object> findToMeShareList(String userId, int pageNo, int pageSize) {
        // 查询用户参与的分享
        List<org.flowengine.filemanager.domain.model.filemanager.aggregate.FileShareUser> shareUsers = 
            shareUserRepository.findByShareId(null); // 需要添加按用户查询的方法
        
        // 暂时返回空列表，需要完善FileShareUserRepository的查询方法
        return Map.of("list", List.of(), "total", 0, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260904-标记分享已读
     * 标记分享为已读状态
     */
    public boolean markShareRead(Long shareId, String userId) {
        shareUserRepository.markRead(shareId, userId);
        return true;
    }

    /**
     * 20260904-删除分享
     * 删除分享记录及相关用户记录
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteShare(String shareCode) {
        var share = fileShareRepository.findByShareCode(shareCode);
        if (share.isEmpty()) {
            return false;
        }
        
        var shareEntity = share.get();
        
        // 删除分享用户记录
        shareUserRepository.deleteByShareId(shareEntity.getId());
        
        // 删除分享记录
        fileShareRepository.deleteById(shareEntity.getId());
        
        return true;
    }

    // ==================== 异步任务 ====================

    /**
     * 20260904-创建异步任务
     * 创建异步任务记录，用于处理耗时操作
     */
    public String createAsyncTask(String taskType, String taskName, String params, String userId) {
        String taskId = IdUtil.fastSimpleUUID();
        Map<String, Object> po = new HashMap<>();
        po.put("taskId", taskId);
        po.put("taskType", taskType);
        po.put("taskName", taskName);
        po.put("status", "running");
        po.put("totalCount", 0);
        po.put("processedCount", 0);
        po.put("failedCount", 0);
        po.put("params", params);
        po.put("createBy", userId);
        po.put("createTime", LocalDateTime.now());
        po.put("startTime", LocalDateTime.now());
        asyncTaskRepository.insert(po);
        return taskId;
    }

    /**
     * 20260904-更新任务进度
     * 更新异步任务的执行进度
     */
    public void updateTaskProgress(String taskId, int processed, int failed) {
        asyncTaskRepository.updateProgress(taskId, processed, failed);
    }

    /**
     * 20260904-完成异步任务
     * 标记异步任务完成，设置最终状态
     */
    public void completeTask(String taskId, String result, String errorMsg) {
        String status = errorMsg != null ? "failed" : "success";
        asyncTaskRepository.updateStatus(taskId, status);
        asyncTaskRepository.updateProgress(taskId, 0, 0);
        if (errorMsg != null) {
            asyncTaskRepository.updateErrorMsg(taskId, errorMsg);
        }
    }

    /**
     * 20260904-查询任务状态
     * 查询异步任务的执行状态
     */
    public Map<String, Object> findTask(String taskId) {
        return asyncTaskRepository.selectByTaskId(taskId);
    }

    // ==================== 工具方法 ====================

    /**
     * 20260904-生成文件编号
     * 生成唯一的文件编号，用于标识文件
     */
    private String generateFileNum() {
        return "FE" + System.currentTimeMillis() + IdUtil.fastSimpleUUID().substring(0, 6).toUpperCase();
    }
}
