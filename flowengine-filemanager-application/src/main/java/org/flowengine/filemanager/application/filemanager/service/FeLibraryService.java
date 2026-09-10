package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileAuthRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 20260401-文库管理服务
 * 20260604-100%对齐：实现j系统API完全兼容
 * - 使用 "dir" 作为目录类型标识
 * - 返回 dirs/tabFiles 结构
 * - 支持14个文库配置参数
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
public class FeLibraryService {

    private final FileManagerRepository fileManagerRepository;
    private final FileAuthRepository fileAuthRepository;

    public FeLibraryService(FileManagerRepository fileManagerRepository,
                            FileAuthRepository fileAuthRepository) {
        this.fileManagerRepository = fileManagerRepository;
        this.fileAuthRepository = fileAuthRepository;
    }

    /** ✅ 20260604-100%对齐：目录标志使用 "dir" */
    private static final String FILE_TYPE_DIR = "dir";

    // ==================== 文库基础管理 ====================

    /**
     * 20260904-创建文库（支持14个配置参数）
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createLibrary(String libraryName, String description, String userId, String userName, Map<String, Object> extraSettings) {
        var libraryBuilder = FileLibrary.builder()
                .fileName(libraryName)
                // 使用 "dir" 而非 "folder"
                .fileType(FILE_TYPE_DIR)
                .libraryFlag("1")
                .description(description)
                .isPublic("0")
                .recycleFlag("0")
                .delFlag("0")
                .fileFloor(0)
                .versionNum(1)
                .createBy(userId)
                .createTime(LocalDateTime.now())
                .updateBy(userId)
                .updateTime(LocalDateTime.now());

        // 存储扩展配置
        if (extraSettings != null) {
            if (extraSettings.containsKey("cover")) libraryBuilder.cover((String) extraSettings.get("cover"));
            if (extraSettings.containsKey("title")) libraryBuilder.title((String) extraSettings.get("title"));
            if (extraSettings.containsKey("color")) libraryBuilder.color((String) extraSettings.get("color"));
            if (extraSettings.containsKey("fontSize")) {
                Object fontSize = extraSettings.get("fontSize");
                if (fontSize instanceof Number) {
                    libraryBuilder.fontSize(((Number) fontSize).intValue());
                }
            }
            if (extraSettings.containsKey("titleBackground")) libraryBuilder.titleBackground((String) extraSettings.get("titleBackground"));
            if (extraSettings.containsKey("backgroundColor")) libraryBuilder.backgroundColor((String) extraSettings.get("backgroundColor"));
            if (extraSettings.containsKey("backgroundImageUrl")) libraryBuilder.backgroundImageUrl((String) extraSettings.get("backgroundImageUrl"));
            if (extraSettings.containsKey("layout")) libraryBuilder.layout((String) extraSettings.get("layout"));
            if (extraSettings.containsKey("tabNum")) {
                Object tabNum = extraSettings.get("tabNum");
                if (tabNum instanceof Number) {
                    libraryBuilder.tabNum(((Number) tabNum).intValue());
                }
            }
            if (extraSettings.containsKey("libraryCategory")) libraryBuilder.libraryCategory((String) extraSettings.get("libraryCategory"));
        }

        FileLibrary savedLibrary = fileManagerRepository.save(libraryBuilder.build());
        log.info("创建文库成功: id={}, name={}", savedLibrary.getId(), libraryName);
        return savedLibrary.getId();
    }

    /**
     * 20260904-更新文库（支持14个配置参数）
     * ✅ 20260910-完善：支持扩展配置更新
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateLibrary(Long libraryId, String libraryName, String description, String userId, Map<String, Object> extraSettings) {
        var library = fileManagerRepository.findById(libraryId);
        if (library.isEmpty()) {
            return false;
        }
        
        var existingLibrary = library.get();
        
        // 构建 builder
        var libraryBuilder = FileLibrary.builder()
                .id(existingLibrary.getId())
                .fileName(libraryName != null ? libraryName : existingLibrary.getFileName())
                .fileSize(existingLibrary.getFileSize())
                .fileType(existingLibrary.getFileType())
                .fileSuffix(existingLibrary.getFileSuffix())
                .fileHref(existingLibrary.getFileHref())
                .filePath(existingLibrary.getFilePath())
                .fileParentId(existingLibrary.getFileParentId())
                .fileFloor(existingLibrary.getFileFloor())
                .fileParentPath(existingLibrary.getFileParentPath())
                .fileOrigUrl(existingLibrary.getFileOrigUrl())
                .versionNum(existingLibrary.getVersionNum())
                .delFlag(existingLibrary.getDelFlag())
                .recycleFlag(existingLibrary.getRecycleFlag())
                .fileNum(existingLibrary.getFileNum())
                .libraryFlag(existingLibrary.getLibraryFlag())
                .libraryId(existingLibrary.getLibraryId())
                .libraryType(existingLibrary.getLibraryType())
                .isPublic(existingLibrary.getIsPublic())
                .description(description != null ? description : existingLibrary.getDescription())
                .tags(existingLibrary.getTags())
                .sortOrder(existingLibrary.getSortOrder())
                .createBy(existingLibrary.getCreateBy())
                .createTime(existingLibrary.getCreateTime())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .tenantCode(existingLibrary.getTenantCode())
                .remark(existingLibrary.getRemark());

        // 更新扩展配置
        if (extraSettings != null) {
            if (extraSettings.containsKey("cover")) {
                libraryBuilder.cover((String) extraSettings.get("cover"));
            } else {
                libraryBuilder.cover(existingLibrary.getCover());
            }
            if (extraSettings.containsKey("title")) {
                libraryBuilder.title((String) extraSettings.get("title"));
            } else {
                libraryBuilder.title(existingLibrary.getTitle());
            }
            if (extraSettings.containsKey("color")) {
                libraryBuilder.color((String) extraSettings.get("color"));
            } else {
                libraryBuilder.color(existingLibrary.getColor());
            }
            if (extraSettings.containsKey("fontSize")) {
                Object fontSize = extraSettings.get("fontSize");
                if (fontSize instanceof Number) {
                    libraryBuilder.fontSize(((Number) fontSize).intValue());
                } else {
                    libraryBuilder.fontSize(existingLibrary.getFontSize());
                }
            } else {
                libraryBuilder.fontSize(existingLibrary.getFontSize());
            }
            if (extraSettings.containsKey("titleBackground")) {
                libraryBuilder.titleBackground((String) extraSettings.get("titleBackground"));
            } else {
                libraryBuilder.titleBackground(existingLibrary.getTitleBackground());
            }
            if (extraSettings.containsKey("backgroundColor")) {
                libraryBuilder.backgroundColor((String) extraSettings.get("backgroundColor"));
            } else {
                libraryBuilder.backgroundColor(existingLibrary.getBackgroundColor());
            }
            if (extraSettings.containsKey("backgroundImageUrl")) {
                libraryBuilder.backgroundImageUrl((String) extraSettings.get("backgroundImageUrl"));
            } else {
                libraryBuilder.backgroundImageUrl(existingLibrary.getBackgroundImageUrl());
            }
            if (extraSettings.containsKey("layout")) {
                libraryBuilder.layout((String) extraSettings.get("layout"));
            } else {
                libraryBuilder.layout(existingLibrary.getLayout());
            }
            if (extraSettings.containsKey("tabNum")) {
                Object tabNum = extraSettings.get("tabNum");
                if (tabNum instanceof Number) {
                    libraryBuilder.tabNum(((Number) tabNum).intValue());
                } else {
                    libraryBuilder.tabNum(existingLibrary.getTabNum());
                }
            } else {
                libraryBuilder.tabNum(existingLibrary.getTabNum());
            }
            if (extraSettings.containsKey("libraryCategory")) {
                libraryBuilder.libraryCategory((String) extraSettings.get("libraryCategory"));
            } else {
                libraryBuilder.libraryCategory(existingLibrary.getLibraryCategory());
            }
        } else {
            // 保留现有扩展配置
            libraryBuilder.cover(existingLibrary.getCover())
                       .title(existingLibrary.getTitle())
                       .fontSize(existingLibrary.getFontSize())
                       .titleBackground(existingLibrary.getTitleBackground())
                       .backgroundColor(existingLibrary.getBackgroundColor())
                       .backgroundImageUrl(existingLibrary.getBackgroundImageUrl())
                       .layout(existingLibrary.getLayout())
                       .tabNum(existingLibrary.getTabNum())
                       .libraryCategory(existingLibrary.getLibraryCategory())
                       .icon(existingLibrary.getIcon())
                       .color(existingLibrary.getColor())
                       .status(existingLibrary.getStatus());
        }
        
        fileManagerRepository.update(libraryBuilder.build());
        
        log.info("更新文库成功: id={}", libraryId);
        return true;
    }

    /**
     * 20260904-查询文库列表
     */
    public List<Map<String, Object>> findLibraryList(String userId) {
        List<Map<String, Object>> libraries = fileManagerRepository.selectLibraryList(userId);
        return libraries != null ? libraries : List.of();
    }

    /**
     * 20260904-查询文库详情
     */
    public Map<String, Object> findLibraryDetail(Long libraryId, String userId) {
        List<Map<String, Object>> files = fileManagerRepository.selectFileList(
            null, null, "0", userId, libraryId, null, 0, 100);
        if (files == null || files.isEmpty()) {
            Map<String, Object> emptyResult = new HashMap<>();
            emptyResult.put("id", libraryId);
            emptyResult.put("fileName", "");
            emptyResult.put("files", Collections.emptyList());
            return emptyResult;
        }

        Map<String, Object> library = files.get(0);
        List<Map<String, Object>> allFiles = fileManagerRepository.selectFileList(
            null, null, "0", userId, libraryId, null, 0, 1000);

        Map<String, Object> result = new HashMap<>(library);
        result.put("files", allFiles != null ? allFiles : List.of());
        result.put("fileCount", allFiles != null ? allFiles.size() : 0);
        return result;
    }

    /**
     * 20260904-删除文库（软删除）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteLibrary(Long libraryId, String userId) {
        var library = fileManagerRepository.findById(libraryId);
        if (library.isEmpty()) {
            return false;
        }
        
        var existingLibrary = library.get();
        var updatedLibrary = FileLibrary.builder()
                .id(existingLibrary.getId())
                .fileName(existingLibrary.getFileName())
                .fileSize(existingLibrary.getFileSize())
                .fileType(existingLibrary.getFileType())
                .fileSuffix(existingLibrary.getFileSuffix())
                .fileHref(existingLibrary.getFileHref())
                .filePath(existingLibrary.getFilePath())
                .fileParentId(existingLibrary.getFileParentId())
                .fileFloor(existingLibrary.getFileFloor())
                .fileParentPath(existingLibrary.getFileParentPath())
                .fileOrigUrl(existingLibrary.getFileOrigUrl())
                .versionNum(existingLibrary.getVersionNum())
                .delFlag("1")
                .recycleFlag(existingLibrary.getRecycleFlag())
                .fileNum(existingLibrary.getFileNum())
                .libraryFlag(existingLibrary.getLibraryFlag())
                .libraryId(existingLibrary.getLibraryId())
                .libraryType(existingLibrary.getLibraryType())
                .isPublic(existingLibrary.getIsPublic())
                .description(existingLibrary.getDescription())
                .tags(existingLibrary.getTags())
                .sortOrder(existingLibrary.getSortOrder())
                .createBy(existingLibrary.getCreateBy())
                .createTime(existingLibrary.getCreateTime())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .tenantCode(existingLibrary.getTenantCode())
                .remark(existingLibrary.getRemark())
                .cover(existingLibrary.getCover())
                .title(existingLibrary.getTitle())
                .fontSize(existingLibrary.getFontSize())
                .titleBackground(existingLibrary.getTitleBackground())
                .backgroundColor(existingLibrary.getBackgroundColor())
                .backgroundImageUrl(existingLibrary.getBackgroundImageUrl())
                .layout(existingLibrary.getLayout())
                .tabNum(existingLibrary.getTabNum())
                .libraryCategory(existingLibrary.getLibraryCategory())
                .icon(existingLibrary.getIcon())
                .color(existingLibrary.getColor())
                .status(existingLibrary.getStatus())
                .build();
        
        fileManagerRepository.update(updatedLibrary);
        
        log.info("删除文库成功: id={}", libraryId);
        return true;
    }

    // ==================== 栏目管理 ====================

    /**
     * 20260904-创建栏目（使用 "dir" 类型）
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createColumn(Long libraryId, String columnName, String userId, String userName) {
        FileLibrary column = FileLibrary.builder()
                .fileName(columnName)
                // 使用 "dir" 而非 "folder"
                .fileType(FILE_TYPE_DIR)
                .libraryFlag("1")
                .libraryId(libraryId)
                .isPublic("0")
                .recycleFlag("0")
                .delFlag("0")
                .fileFloor(1)
                .fileParentId(libraryId)
                .versionNum(1)
                .createBy(userId)
                .createTime(LocalDateTime.now())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .build();
        
        FileLibrary savedColumn = fileManagerRepository.save(column);

        log.info("创建栏目成功: id={}, name={}", savedColumn.getId(), columnName);
        return savedColumn.getId();
    }

    /**
     * 20260904-查询栏目列表
     * 开发时间：2026-09-10
     * 作者：chenweihua
     */
    public List<Map<String, Object>> findColumnList(Long libraryId, String userId) {
        List<Map<String, Object>> columns = fileManagerRepository.selectColumnList(libraryId, userId);
        return columns != null ? columns : List.of();
    }

    /**
     * 20260904-更新栏目
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateColumn(Long columnId, String columnName, String userId) {
        var column = fileManagerRepository.findById(columnId);
        if (column.isEmpty()) {
            return false;
        }
        
        var existingColumn = column.get();
        var updatedColumn = FileLibrary.builder()
                .id(existingColumn.getId())
                .fileName(columnName)
                .fileSize(existingColumn.getFileSize())
                .fileType(existingColumn.getFileType())
                .fileSuffix(existingColumn.getFileSuffix())
                .fileHref(existingColumn.getFileHref())
                .filePath(existingColumn.getFilePath())
                .fileParentId(existingColumn.getFileParentId())
                .fileFloor(existingColumn.getFileFloor())
                .fileParentPath(existingColumn.getFileParentPath())
                .fileOrigUrl(existingColumn.getFileOrigUrl())
                .versionNum(existingColumn.getVersionNum())
                .delFlag(existingColumn.getDelFlag())
                .recycleFlag(existingColumn.getRecycleFlag())
                .fileNum(existingColumn.getFileNum())
                .libraryFlag(existingColumn.getLibraryFlag())
                .libraryId(existingColumn.getLibraryId())
                .libraryType(existingColumn.getLibraryType())
                .isPublic(existingColumn.getIsPublic())
                .description(existingColumn.getDescription())
                .tags(existingColumn.getTags())
                .sortOrder(existingColumn.getSortOrder())
                .createBy(existingColumn.getCreateBy())
                .createTime(existingColumn.getCreateTime())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .tenantCode(existingColumn.getTenantCode())
                .remark(existingColumn.getRemark())
                .cover(existingColumn.getCover())
                .title(existingColumn.getTitle())
                .fontSize(existingColumn.getFontSize())
                .titleBackground(existingColumn.getTitleBackground())
                .backgroundColor(existingColumn.getBackgroundColor())
                .backgroundImageUrl(existingColumn.getBackgroundImageUrl())
                .layout(existingColumn.getLayout())
                .tabNum(existingColumn.getTabNum())
                .libraryCategory(existingColumn.getLibraryCategory())
                .icon(existingColumn.getIcon())
                .color(existingColumn.getColor())
                .status(existingColumn.getStatus())
                .build();
        
        fileManagerRepository.update(updatedColumn);
        
        log.info("更新栏目成功: id={}", columnId);
        return true;
    }

    /**
     * 20260904-删除栏目
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteColumn(Long columnId, String userId) {
        var column = fileManagerRepository.findById(columnId);
        if (column.isEmpty()) {
            return false;
        }
        
        var existingColumn = column.get();
        var updatedColumn = FileLibrary.builder()
                .id(existingColumn.getId())
                .fileName(existingColumn.getFileName())
                .fileSize(existingColumn.getFileSize())
                .fileType(existingColumn.getFileType())
                .fileSuffix(existingColumn.getFileSuffix())
                .fileHref(existingColumn.getFileHref())
                .filePath(existingColumn.getFilePath())
                .fileParentId(existingColumn.getFileParentId())
                .fileFloor(existingColumn.getFileFloor())
                .fileParentPath(existingColumn.getFileParentPath())
                .fileOrigUrl(existingColumn.getFileOrigUrl())
                .versionNum(existingColumn.getVersionNum())
                .delFlag("1")
                .recycleFlag(existingColumn.getRecycleFlag())
                .fileNum(existingColumn.getFileNum())
                .libraryFlag(existingColumn.getLibraryFlag())
                .libraryId(existingColumn.getLibraryId())
                .libraryType(existingColumn.getLibraryType())
                .isPublic(existingColumn.getIsPublic())
                .description(existingColumn.getDescription())
                .tags(existingColumn.getTags())
                .sortOrder(existingColumn.getSortOrder())
                .createBy(existingColumn.getCreateBy())
                .createTime(existingColumn.getCreateTime())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .tenantCode(existingColumn.getTenantCode())
                .remark(existingColumn.getRemark())
                .cover(existingColumn.getCover())
                .title(existingColumn.getTitle())
                .fontSize(existingColumn.getFontSize())
                .titleBackground(existingColumn.getTitleBackground())
                .backgroundColor(existingColumn.getBackgroundColor())
                .backgroundImageUrl(existingColumn.getBackgroundImageUrl())
                .layout(existingColumn.getLayout())
                .tabNum(existingColumn.getTabNum())
                .libraryCategory(existingColumn.getLibraryCategory())
                .icon(existingColumn.getIcon())
                .color(existingColumn.getColor())
                .status(existingColumn.getStatus())
                .build();
        
        fileManagerRepository.update(updatedColumn);
        
        log.info("删除栏目成功: id={}", columnId);
        return true;
    }

    // ==================== 文库聚合查询 ====================

    /**
     * ✅ 20260604-100%对齐：获取文库完整信息（聚合查询）
     */
    public Map<String, Object> getLibraryFullInfo(Long libraryId, String userId) {
        Map<String, Object> detail = findLibraryDetail(libraryId, userId);

        // ✅ 20260604-100%对齐：获取栏目信息（dirs）
        List<Map<String, Object>> dirs = findColumnList(libraryId, userId);
        detail.put("dirs", dirs);
        detail.put("columnCount", dirs.size());

        // ✅ 20260604-100%对齐：获取文件信息（tabFiles）
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> files = (List<Map<String, Object>>) detail.get("files");
        detail.put("tabFiles", files != null ? files : List.of());

        // ✅ 20260604-100%对齐：统计各类型文件数量
        if (files != null) {
            Map<String, Long> typeStats = new HashMap<>();
            for (Map<String, Object> file : files) {
                String fileType = (String) file.get("file_type");
                // ✅ 20260604-100%对齐：使用 "dir" 而非 "folder"
                if (fileType != null && !FILE_TYPE_DIR.equals(fileType)) {
                    typeStats.merge(fileType, 1L, Long::sum);
                }
            }
            detail.put("typeStats", typeStats);
        }

        return detail;
    }

    /**
     * ✅ 20260604-100%对齐：获取用户所有文库完整信息
     */
    public List<Map<String, Object>> getAllLibraryFullInfo(String userId) {
        List<Map<String, Object>> libraries = findLibraryList(userId);
        List<Map<String, Object>> result = new ArrayList<>();

        for (Map<String, Object> library : libraries) {
            Long libraryId = ((Number) library.get("id")).longValue();
            Map<String, Object> fullInfo = getLibraryFullInfo(libraryId, userId);
            result.add(fullInfo);
        }

        return result;
    }

    // ==================== 文库文件管理 (20260604-新增) ====================

    /**
     * 20260904-在文库中搜索文件
     */
    public List<Map<String, Object>> searchFilesInLibrary(Long libraryId, String fileName, String userId) {
        List<Map<String, Object>> allFiles = fileManagerRepository.selectFileList(
            null, null, "0", userId, libraryId, null, 0, 1000);

        if (allFiles == null) {
            return List.of();
        }

        // 根据文件名过滤
        String keyword = fileName.toLowerCase();
        return allFiles.stream()
                .filter(file -> {
                    String name = (String) file.get("file_name");
                    return name != null && name.toLowerCase().contains(keyword);
                })
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * 20260904-获取子文件夹列表（栏目）
     * 返回 fileType === "dir" 的记录
     */
    public List<Map<String, Object>> findChildDirs(Long libraryId, String userId) {
        List<Map<String, Object>> allFiles = fileManagerRepository.selectFileList(
            null, null, "0", userId, libraryId, null, 1, 1000);

        if (allFiles == null) {
            return List.of();
        }

        // 筛选 dir 类型（栏目）
        return allFiles.stream()
                .filter(file -> FILE_TYPE_DIR.equals(file.get("file_type")))
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * 20260904-获取子文件列表（非 dir 类型）
     * 如果 columnId 不为空，则获取该栏目下的文件
     */
    public List<Map<String, Object>> findChildFiles(Long libraryId, Long columnId, String userId) {
        List<Map<String, Object>> allFiles;

        if (columnId != null) {
            // 获取指定栏目下的文件
            allFiles = fileManagerRepository.selectFileList(
                null, null, "0", userId, libraryId, columnId, 0, 1000);
        } else {
            // 获取文库下所有非 dir 类型的文件
            allFiles = fileManagerRepository.selectFileList(
                null, null, "0", userId, libraryId, null, 0, 1000);
        }

        if (allFiles == null) {
            return List.of();
        }

        // 筛选非 dir 类型（文件）
        return allFiles.stream()
                .filter(file -> !FILE_TYPE_DIR.equals(file.get("file_type")))
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * ✅ 20260604-100%对齐：获取文库完整信息（聚合接口）
     * 返回 dirs（栏目）+ tabFiles（文件）+ 文库配置属性
     */
    public Map<String, Object> getLibraryFullInfo(Long libraryId, String userId, int tabPageSize, boolean needCovers) {
        // 获取文库基本信息
        Map<String, Object> detail = findLibraryDetail(libraryId, userId);

        // ✅ 20260604-100%对齐：获取栏目列表（dirs）
        List<Map<String, Object>> dirs = findChildDirs(libraryId, userId);
        detail.put("dirs", dirs);
        detail.put("columnCount", dirs.size());

        // ✅ 20260604-100%对齐：获取文件列表（tabFiles）
        List<Map<String, Object>> tabFiles = findChildFiles(libraryId, null, userId);
        detail.put("tabFiles", tabFiles);
        detail.put("fileCount", tabFiles.size());

        // ✅ 20260604-100%对齐：Tab分页参数
        detail.put("tabPageSize", tabPageSize);
        detail.put("needCovers", needCovers);

        return detail;
    }

    /**
     * 20260904-获取文件预览信息
     */
    public Map<String, Object> getFilePreviewInfo(Long fileId, String userId) {
        Map<String, Object> previewInfo = new HashMap<>();
        previewInfo.put("fileId", fileId);
        previewInfo.put("previewType", "unsupported");
        
        // 获取文件信息
        List<Map<String, Object>> files = fileManagerRepository.selectFileList(
            null, null, "0", userId, null, fileId, 0, 1);
        
        if (files != null && !files.isEmpty()) {
            Map<String, Object> file = files.get(0);
            String fileName = (String) file.get("file_name");
            String fileHref = (String) file.get("file_href");
            
            previewInfo.put("fileName", fileName);
            
            // 根据文件扩展名判断预览类型
            if (fileName != null) {
                String ext = fileName.substring(fileName.lastIndexOf(".") + 1).toLowerCase();
                
                if (ext.matches("jpe?g|png|gif|bmp|webp|svg")) {
                    previewInfo.put("previewType", "image");
                    previewInfo.put("previewUrl", "/api" + fileHref);
                } else if ("pdf".equals(ext)) {
                    previewInfo.put("previewType", "pdf");
                    previewInfo.put("previewUrl", "/api" + fileHref);
                } else if (ext.matches("docx?|xlsx?|pptx?|doc|xls|ppt")) {
                    previewInfo.put("previewType", "office");
                    // Office文件预览通常需要转换为PDF或使用在线预览服务
                    previewInfo.put("previewUrl", "/api" + fileHref);
                }
            }
        }
        
        return previewInfo;
    }

    /**
     * 20260904-删除文库文件
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteLibraryFiles(List<Long> fileIds, String userId) {
        int count = 0;
        for (Long fileId : fileIds) {
            var file = fileManagerRepository.findById(fileId);
            if (file.isPresent()) {
                var existingFile = file.get();
                var updatedFile = FileLibrary.builder()
                        .id(existingFile.getId())
                        .fileName(existingFile.getFileName())
                        .fileSize(existingFile.getFileSize())
                        .fileType(existingFile.getFileType())
                        .fileSuffix(existingFile.getFileSuffix())
                        .fileHref(existingFile.getFileHref())
                        .filePath(existingFile.getFilePath())
                        .fileParentId(existingFile.getFileParentId())
                        .fileFloor(existingFile.getFileFloor())
                        .fileParentPath(existingFile.getFileParentPath())
                        .fileOrigUrl(existingFile.getFileOrigUrl())
                        .versionNum(existingFile.getVersionNum())
                        .delFlag("1")
                        .recycleFlag(existingFile.getRecycleFlag())
                        .fileNum(existingFile.getFileNum())
                        .libraryFlag(existingFile.getLibraryFlag())
                        .libraryId(existingFile.getLibraryId())
                        .libraryType(existingFile.getLibraryType())
                        .isPublic(existingFile.getIsPublic())
                        .description(existingFile.getDescription())
                        .tags(existingFile.getTags())
                        .sortOrder(existingFile.getSortOrder())
                        .createBy(existingFile.getCreateBy())
                        .createTime(existingFile.getCreateTime())
                        .updateBy(userId)
                        .updateTime(LocalDateTime.now())
                        .tenantCode(existingFile.getTenantCode())
                        .remark(existingFile.getRemark())
                        .cover(existingFile.getCover())
                        .title(existingFile.getTitle())
                        .fontSize(existingFile.getFontSize())
                        .titleBackground(existingFile.getTitleBackground())
                        .backgroundColor(existingFile.getBackgroundColor())
                        .backgroundImageUrl(existingFile.getBackgroundImageUrl())
                        .layout(existingFile.getLayout())
                        .tabNum(existingFile.getTabNum())
                        .libraryCategory(existingFile.getLibraryCategory())
                        .icon(existingFile.getIcon())
                        .color(existingFile.getColor())
                        .status(existingFile.getStatus())
                        .build();
                
                fileManagerRepository.update(updatedFile);
                count++;
            }
        }
        log.info("删除文库文件: 共{}个文件，成功删除{}个", fileIds.size(), count);
        return count;
    }

    // ==================== 文库权限管理 (20260604-新增) ====================

    /**
     * 获取文库权限列表
     * 开发时间：2026-09-10
     * 作者：chenweihua
     * 说明：文库与文件共用 fe_file_manager_auth，fileId 即文库ID
     */
    public List<Map<String, Object>> getLibraryAuthList(Long libraryId, String userId) {
        log.info("获取文库权限列表: libraryId={}, userId={}", libraryId, userId);
        List<FileAuth> auths = fileAuthRepository.findByFileId(libraryId);
        List<Map<String, Object>> result = new ArrayList<>(auths.size());
        for (FileAuth auth : auths) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", auth.getId());
            map.put("libraryId", auth.getFileId());
            map.put("authType", auth.getAuthType());
            map.put("authObjId", auth.getAuthObjId());
            map.put("authObjName", auth.getAuthObjName());
            map.put("readAuth", auth.getReadAuth());
            map.put("downAuth", auth.getDownAuth());
            map.put("editAuth", auth.getEditAuth());
            map.put("delAuth", auth.getDelAuth());
            map.put("createAuth", auth.getCreateAuth());
            map.put("ownerAuth", auth.getOwnerAuth());
            map.put("loggerAuth", auth.getLoggerAuth());
            result.add(map);
        }
        return result;
    }

    /**
     * 设置文库权限
     * 开发时间：2026-09-10
     * 作者：chenweihua
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean grantLibraryAuth(Long libraryId, String authType, String targetId,
                                     String permission, boolean granted, String userId) {
        if (libraryId == null || targetId == null || targetId.isEmpty()) {
            throw new ServiceException("文库ID或授权对象不能为空");
        }
        String type = authType != null ? authType : FileAuth.AUTH_TYPE_USER;
        Optional<FileAuth> existing = fileAuthRepository.findUserAuth(libraryId, targetId, type);
        if (existing.isEmpty()) {
            if (!granted) {
                return true;
            }
            FileAuth auth = FileAuth.builder()
                    .fileId(libraryId)
                    .authType(type)
                    .authObjId(targetId)
                    .authObjType(type)
                    .readAuth(FileAuth.FLAG_NO)
                    .downAuth(FileAuth.FLAG_NO)
                    .editAuth(FileAuth.FLAG_NO)
                    .delAuth(FileAuth.FLAG_NO)
                    .createAuth(FileAuth.FLAG_NO)
                    .ownerAuth(FileAuth.FLAG_NO)
                    .loggerAuth(FileAuth.FLAG_NO)
                    .inheritFlag(FileAuth.FLAG_NO)
                    .createBy(userId)
                    .createTime(LocalDateTime.now())
                    .updateBy(userId)
                    .updateTime(LocalDateTime.now())
                    .build();
            applyPermission(auth, permission, true);
            fileAuthRepository.save(auth);
            return true;
        }
        FileAuth auth = existing.get();
        applyPermission(auth, permission, granted);
        auth.setUpdateBy(userId);
        auth.setUpdateTime(LocalDateTime.now());
        if (!granted && isAllDenied(auth)) {
            fileAuthRepository.deleteById(auth.getId());
            return true;
        }
        fileAuthRepository.updateById(auth);
        return true;
    }

    /**
     * 批量设置文库权限
     * 开发时间：2026-09-10
     * 作者：chenweihua
     */
    @Transactional(rollbackFor = Exception.class)
    public int batchGrantLibraryAuth(Long libraryId, List<String> authTypes, List<String> targetIds,
                                      List<String> permissions, boolean granted, String userId) {
        if (targetIds == null || targetIds.isEmpty()) {
            throw new ServiceException("授权对象列表不能为空");
        }
        int count = 0;
        for (int i = 0; i < targetIds.size(); i++) {
            String type = (authTypes != null && i < authTypes.size()) ? authTypes.get(i) : FileAuth.AUTH_TYPE_USER;
            String permission = (permissions != null && i < permissions.size()) ? permissions.get(i) : "read";
            if (grantLibraryAuth(libraryId, type, targetIds.get(i), permission, granted, userId)) {
                count++;
            }
        }
        log.info("批量设置文库权限: libraryId={}, count={}, granted={}, userId={}",
                libraryId, count, granted, userId);
        return count;
    }

    /**
     * 开发时间：2026-09-10
     * 作者：chenweihua
     */
    private void applyPermission(FileAuth auth, String permission, boolean granted) {
        String flag = granted ? FileAuth.FLAG_YES : FileAuth.FLAG_NO;
        String key = permission == null ? "read" : permission.toLowerCase();
        switch (key) {
            case "read", "readauth" -> auth.setReadAuth(flag);
            case "down", "downauth", "download" -> auth.setDownAuth(flag);
            case "edit", "editauth" -> auth.setEditAuth(flag);
            case "del", "delauth", "delete" -> auth.setDelAuth(flag);
            case "create", "createauth" -> auth.setCreateAuth(flag);
            case "owner", "ownerauth" -> auth.setOwnerAuth(flag);
            case "logger", "loggerauth" -> auth.setLoggerAuth(flag);
            default -> throw new ServiceException("不支持的权限类型: " + permission);
        }
    }

    /**
     * 开发时间：2026-09-10
     * 作者：chenweihua
     */
    private boolean isAllDenied(FileAuth auth) {
        return FileAuth.FLAG_NO.equals(nullToNo(auth.getReadAuth()))
                && FileAuth.FLAG_NO.equals(nullToNo(auth.getDownAuth()))
                && FileAuth.FLAG_NO.equals(nullToNo(auth.getEditAuth()))
                && FileAuth.FLAG_NO.equals(nullToNo(auth.getDelAuth()))
                && FileAuth.FLAG_NO.equals(nullToNo(auth.getCreateAuth()))
                && FileAuth.FLAG_NO.equals(nullToNo(auth.getOwnerAuth()))
                && FileAuth.FLAG_NO.equals(nullToNo(auth.getLoggerAuth()));
    }

    private String nullToNo(String value) {
        return value == null ? FileAuth.FLAG_NO : value;
    }
}
