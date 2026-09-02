package org.flowengine.filemanager.application.filemanager.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.dto.BatchRestoreResultDTO;
import org.flowengine.filemanager.application.filemanager.dto.CopyFileRequest;
import org.flowengine.filemanager.application.filemanager.dto.CopyFileResultDTO;
import org.flowengine.filemanager.application.filemanager.dto.CreateDocRequest;
import org.flowengine.filemanager.application.filemanager.dto.FeFileUploadDTO;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerMapper;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerAuthMapper;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerRecycleMapper;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeAsyncTaskMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerPO;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerAuthPO;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerRecyclePO;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeAsyncTaskPO;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20260401-文件操作服务
 * 高性能拆分：按业务域拆分Service，单类≤300行，单方法≤30行
 */
@Slf4j
@Service
public class FeFileOperationService {

    private final FeFileManagerMapper fileMapper;
    private final FeFileManagerAuthMapper authMapper;
    private final FeFileManagerRecycleMapper recycleMapper;
    private final FeAsyncTaskMapper asyncTaskMapper;
    private final ObjectMapper objectMapper;

    public FeFileOperationService(FeFileManagerMapper fileMapper,
                                  FeFileManagerAuthMapper authMapper,
                                  FeFileManagerRecycleMapper recycleMapper,
                                  FeAsyncTaskMapper asyncTaskMapper,
                                  ObjectMapper objectMapper) {
        this.fileMapper = fileMapper;
        this.authMapper = authMapper;
        this.recycleMapper = recycleMapper;
        this.asyncTaskMapper = asyncTaskMapper;
        this.objectMapper = objectMapper;
    }

    /**
     * 20260401-创建文件夹
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createFolder(String folderName, Long parentId, String userId, String userName) {
        FeFileManagerPO po = new FeFileManagerPO();
        po.setFileName(folderName);
        po.setFileType("folder");
        po.setFileParentId(parentId);
        po.setFileFloor(parentId == null ? 0 : 1);
        po.setIsPublic("0");
        po.setRecycleFlag("0");
        po.setDelFlag("0");
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        fileMapper.insert(po);

        // 创建者自动拥有所有权限
        FeFileManagerAuthPO auth = createOwnerAuth(po.getId(), userId, userName);
        authMapper.insert(auth);

        return po.getId();
    }

    /**
     * 20260407-保存上传的文件记录
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveUploadedFile(String fileName, Long fileSize, String fileType, String fileSuffix,
                                  String fileHref, String filePath, Long parentId,
                                  String userId, String userName) {
        FeFileUploadDTO dto = new FeFileUploadDTO(
                "local", fileName, fileSize, fileType, fileSuffix,
                parentId, null, "0", null, null, null);
        return saveFile(dto, fileHref, filePath, userId, userName);
    }

    /**
     * 20260401-保存文件记录（上传后注册到数据库）
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveFile(FeFileUploadDTO dto, String fileHref, String filePath, String userId, String userName) {
        FeFileManagerPO po = new FeFileManagerPO();
        po.setFileName(dto.getFileName());
        po.setFileSize(dto.getFileSize());
        po.setFileType(dto.getFileType());
        po.setFileSuffix(dto.getFileSuffix());
        po.setFileHref(fileHref);
        po.setFilePath(filePath);
        po.setFileParentId(dto.getFileParentId());
        po.setFileFloor(dto.getFileParentId() == null ? 0 : 1);
        po.setVersionNum(1);
        po.setRecycleFlag("0");
        po.setFileNum(generateFileNum());
        po.setLibraryFlag(dto.getLibraryId() != null ? "1" : "0");
        po.setLibraryId(dto.getLibraryId());
        po.setIsPublic(dto.getIsPublic());
        po.setDescription(dto.getDescription());
        po.setTags(dto.getTags());
        po.setDelFlag("0");
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        fileMapper.insert(po);

        // 创建者自动拥有所有权限
        FeFileManagerAuthPO auth = createOwnerAuth(po.getId(), userId, userName);
        authMapper.insert(auth);

        // 批量授权
        if (dto.getAuthGrants() != null && !dto.getAuthGrants().isEmpty()) {
            List<FeFileManagerAuthPO> authList = dto.getAuthGrants().stream()
                .map(g -> createAuthFromGrant(po.getId(), g))
                .toList();
            authMapper.insertBatch(authList);
        }

        return po.getId();
    }

    /**
     * 20260401-移动文件到回收站
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean moveToRecycle(List<Long> fileIds, String userId) {
        if (fileIds == null || fileIds.isEmpty()) {
            return false;
        }
        // 批量更新回收标识
        fileMapper.batchUpdateRecycleFlag(fileIds, "1");

        // 记录到回收站 - 直接通过文件ID查询
        for (Long fileId : fileIds) {
            FeFileManagerPO po = fileMapper.selectById(fileId);
            if (po != null) {
                FeFileManagerRecyclePO r = new FeFileManagerRecyclePO();
                r.setFileId(po.getId());
                r.setFileName(po.getFileName());
                r.setFileSize(po.getFileSize());
                r.setFileType(po.getFileType());
                r.setFileHref(po.getFileHref());
                r.setFileFloor(po.getFileFloor());
                r.setFilePath(po.getFilePath());
                r.setRecycleTime(LocalDateTime.now());
                r.setDeleteBy(userId);
                recycleMapper.insert(r);
            }
        }
        return true;
    }

    /**
     * 20260401-从回收站还原文件
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean restoreFromRecycle(List<Long> fileIds, String userId) {
        if (fileIds == null || fileIds.isEmpty()) {
            return false;
        }
        fileMapper.batchUpdateRecycleFlag(fileIds, "0");
        for (Long fileId : fileIds) {
            recycleMapper.deleteByFileId(fileId);
        }
        return true;
    }

    /**
     * 20260603-批量还原回收站文件
     * @param fileIds 文件ID列表
     * @param userId 操作者ID
     * @param userName 操作者用户名
     * @return 还原结果列表
     */
    @Transactional(rollbackFor = Exception.class)
    public List<BatchRestoreResultDTO> batchRestore(List<Long> fileIds, String userId, String userName) {
        List<BatchRestoreResultDTO> results = new ArrayList<>();

        if (fileIds == null || fileIds.isEmpty()) {
            log.warn("[BatchRestore] 文件ID列表为空");
            return results;
        }

        int successCount = 0;
        int failCount = 0;

        for (Long fileId : fileIds) {
            BatchRestoreResultDTO result = new BatchRestoreResultDTO();
            result.setFileId(fileId);

            try {
                // 1. 从回收站表查询文件信息
                FeFileManagerRecyclePO recycleRecord = recycleMapper.selectByFileId(fileId);
                if (recycleRecord == null) {
                    result.setSuccess(false);
                    result.setErrorMessage("回收站记录不存在");
                    failCount++;
                    log.warn("[BatchRestore] 回收站记录不存在: fileId={}", fileId);
                } else {
                    result.setFileName(recycleRecord.getFileName());
                    result.setFileType(recycleRecord.getFileType());

                    // 2. 从主表查询文件信息（用于验证）
                    FeFileManagerPO fileRecord = fileMapper.selectById(fileId);
                    if (fileRecord == null) {
                        result.setSuccess(false);
                        result.setErrorMessage("文件记录不存在");
                        failCount++;
                        log.warn("[BatchRestore] 文件记录不存在: fileId={}", fileId);
                    } else {
                        // 3. 更新主表 recycle_flag 为 '0'
                        fileMapper.batchUpdateRecycleFlag(List.of(fileId), "0");

                        // 4. 从回收站表删除记录
                        recycleMapper.deleteByFileId(fileId);

                        result.setSuccess(true);
                        result.setRestoreTime(LocalDateTime.now());
                        successCount++;

                        log.info("[BatchRestore] 还原成功: fileId={}, fileName={}, operator={}",
                                fileId, recycleRecord.getFileName(), userName);
                    }
                }
            } catch (Exception e) {
                result.setSuccess(false);
                result.setErrorMessage("还原失败: " + e.getMessage());
                failCount++;
                log.error("[BatchRestore] 还原异常: fileId={}, error={}", fileId, e.getMessage(), e);
            }

            results.add(result);
        }

        log.info("[BatchRestore] 批量还原完成: total={}, success={}, fail={}, operator={}",
                fileIds.size(), successCount, failCount, userName);

        return results;
    }

    /**
     * 20260401-彻底删除文件（从回收站）
     * ✅ 20260902-修复：彻底删除前先清理物理文件，避免磁盘残留堆积。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean permanentDelete(List<Long> fileIds, String userId) {
        if (fileIds == null || fileIds.isEmpty()) {
            return false;
        }
        for (Long fileId : fileIds) {
            // 删除记录前先取 filePath 清理物理文件
            FeFileManagerPO po = fileMapper.selectById(fileId);
            if (po != null && po.getFilePath() != null && !po.getFilePath().isEmpty()) {
                deletePhysicalFile(po.getFilePath());
            }
            fileMapper.deleteById(fileId);
            authMapper.deleteByFileId(fileId);
            recycleMapper.deleteByFileId(fileId);
        }
        return true;
    }

    /**
     * 20260401-移动文件到指定目录
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean moveFile(Long fileId, Long targetParentId, String userId) {
        FeFileManagerPO po = new FeFileManagerPO();
        po.setId(fileId);
        po.setFileParentId(targetParentId);
        po.setFileFloor(targetParentId == null ? 0 : 1);
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        fileMapper.updateById(po);
        return true;
    }

    /**
     * 20260401-重命名文件
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean renameFile(Long fileId, String newName, String userId) {
        FeFileManagerPO po = new FeFileManagerPO();
        po.setId(fileId);
        po.setFileName(newName);
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        fileMapper.updateById(po);
        return true;
    }

    // ==================== 20260428 新增方法 ====================

    private static final String DOC_TEMPLATE_DIR = "/tmp/flowengine/templates/";

    /**
     * 20260428-创建Office文档
     * @param request 创建文档请求
     * @param userId 用户ID
     * @param userName 用户名
     * @return 新创建的文件ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createOfficeDocument(CreateDocRequest request, String userId, String userName) {
        String fileName = request.getFileName();
        String fileType = request.getFileType();
        Long parentId = request.getParentId();

        // 验证文件名合法性
        if (fileName == null || fileName.trim().isEmpty()) {
            throw new IllegalArgumentException("文件名不能为空");
        }
        // 移除非法字符
        fileName = fileName.replaceAll("[/\\\\:*?\"<>|]", "").trim();
        if (fileName.isEmpty()) {
            throw new IllegalArgumentException("文件名包含非法字符");
        }

        // 验证文件类型
        if (fileType == null || fileType.trim().isEmpty()) {
            throw new IllegalArgumentException("文件类型不能为空");
        }
        String suffix = fileType.startsWith(".") ? fileType.substring(1) : fileType;
        suffix = suffix.toLowerCase();
        if (!suffix.matches("^(docx|xlsx|pptx|txt)$")) {
            throw new IllegalArgumentException("不支持的文件类型，仅支持docx/xlsx/pptx/txt");
        }

        // 完整文件名
        String fullFileName = fileName + "." + suffix;

        // 创建保存目录
        String dateDir = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String saveDir = DOC_TEMPLATE_DIR + dateDir + "/";
        try {
            Files.createDirectories(Paths.get(saveDir));
        } catch (IOException e) {
            throw new RuntimeException("创建目录失败: " + e.getMessage(), e);
        }

        // 生成物理文件名（防止重名）
        String physicalFileName = System.currentTimeMillis() + "_" + (int)(Math.random() * 10000) + "." + suffix;
        String savePath = saveDir + physicalFileName;

        // 复制模板文件
        boolean copied = copyTemplate(suffix, savePath);
        if (!copied) {
            throw new RuntimeException("复制模板失败");
        }

        // 获取文件大小
        long fileSize = 0;
        try {
            fileSize = Files.size(Paths.get(savePath));
        } catch (IOException e) {
            log.warn("获取文件大小失败: {}", savePath, e);
        }

        // 生成文件访问路径
        String fileHref = "/fe/file/download/" + dateDir + "/" + physicalFileName;

        // 解析文件类型
        String docFileType = switch (suffix) {
            case "docx" -> "word";
            case "xlsx" -> "excel";
            case "pptx" -> "ppt";
            default -> "text";
        };

        // 保存到数据库
        FeFileManagerPO po = new FeFileManagerPO();
        po.setFileName(fullFileName);
        po.setFileSize(fileSize);
        po.setFileType(docFileType);
        po.setFileSuffix(suffix);
        po.setFileHref(fileHref);
        po.setFilePath(savePath);
        po.setFileParentId(parentId);
        po.setFileFloor(parentId == null ? 0 : 1);
        po.setVersionNum(1);
        po.setRecycleFlag("0");
        po.setFileNum(generateFileNum());
        po.setIsPublic("0");
        po.setDelFlag("0");
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        fileMapper.insert(po);

        // 创建者自动拥有所有权限
        FeFileManagerAuthPO auth = createOwnerAuth(po.getId(), userId, userName);
        authMapper.insert(auth);

        log.info("[CreateDoc] 创建文档成功: id={}, name={}, type={}, parentId={}", po.getId(), fullFileName, suffix, parentId);
        return po.getId();
    }

    /**
     * 20260428-复制模板文件到目标路径
     */
    private boolean copyTemplate(String templateType, String targetPath) {
        InputStream inputStream = null;
        FileOutputStream outputStream = null;
        try {
            // 优先从classpath读取模板
            String templateResource = "sample/onlyoffice/sample." + templateType;
            ClassPathResource resource = new ClassPathResource(templateResource);
            
            if (resource.exists()) {
                inputStream = resource.getInputStream();
            } else {
                // 如果classpath没有模板，则使用POI创建空白文档
                return createBlankDocument(templateType, targetPath);
            }

            outputStream = new FileOutputStream(targetPath);
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }
            outputStream.flush();
            return true;
        } catch (IOException e) {
            log.warn("[CopyTemplate] 复制模板失败，使用POI创建空白文档: template={}, error={}", templateType, e.getMessage());
            return createBlankDocument(templateType, targetPath);
        } finally {
            try { if (inputStream != null) inputStream.close(); } catch (IOException ignored) {}
            try { if (outputStream != null) outputStream.close(); } catch (IOException ignored) {}
        }
    }

    /**
     * 20260428-使用Apache POI创建空白Office文档
     */
    private boolean createBlankDocument(String fileType, String targetPath) {
        try {
            switch (fileType.toLowerCase()) {
                case "docx" -> {
                    org.apache.poi.xwpf.usermodel.XWPFDocument document = new org.apache.poi.xwpf.usermodel.XWPFDocument();
                    try (FileOutputStream out = new FileOutputStream(targetPath)) {
                        document.write(out);
                    }
                }
                case "xlsx" -> {
                    org.apache.poi.ss.usermodel.Workbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook();
                    workbook.createSheet("Sheet1");
                    try (FileOutputStream out = new FileOutputStream(targetPath)) {
                        workbook.write(out);
                    }
                    workbook.close();
                }
                case "pptx" -> {
                    org.apache.poi.xslf.usermodel.XMLSlideShow ppt = new org.apache.poi.xslf.usermodel.XMLSlideShow();
                    ppt.createSlide();
                    try (FileOutputStream out = new FileOutputStream(targetPath)) {
                        ppt.write(out);
                    }
                    ppt.close();
                }
                case "txt" -> {
                    Files.createFile(Paths.get(targetPath));
                }
                default -> {
                    log.error("[CreateBlankDoc] 不支持的文件类型: {}", fileType);
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            log.error("[CreateBlankDoc] 创建空白文档失败: type={}, path={}", fileType, targetPath, e);
            return false;
        }
    }

    /**
     * 20260428-复制文件
     * @param request 复制请求
     * @param userId 用户ID
     * @param userName 用户名
     * @return 复制结果列表
     */
    @Transactional(rollbackFor = Exception.class)
    public List<CopyFileResultDTO> copyFiles(CopyFileRequest request, String userId, String userName) {
        List<CopyFileResultDTO> results = new ArrayList<>();
        List<Long> sourceIds = request.getSourceIds();
        Long targetParentId = request.getTargetParentId();

        if (sourceIds == null || sourceIds.isEmpty()) {
            throw new IllegalArgumentException("源文件ID列表不能为空");
        }

        // 验证目标目录存在
        FeFileManagerPO targetParent = fileMapper.selectById(targetParentId);
        if (targetParent == null) {
            throw new IllegalArgumentException("目标目录不存在");
        }
        if (!"folder".equals(targetParent.getFileType())) {
            throw new IllegalArgumentException("目标必须是文件夹");
        }

        for (Long sourceId : sourceIds) {
            CopyFileResultDTO result = new CopyFileResultDTO();
            result.setSourceFileId(sourceId);
            
            try {
                FeFileManagerPO sourceFile = fileMapper.selectById(sourceId);
                if (sourceFile == null) {
                    result.setSuccess(false);
                    result.setErrorMessage("源文件不存在");
                    results.add(result);
                    continue;
                }

                // 复制物理文件
                String newFilePath = copyPhysicalFile(sourceFile.getFilePath());
                if (newFilePath == null) {
                    result.setSuccess(false);
                    result.setErrorMessage("复制物理文件失败");
                    results.add(result);
                    continue;
                }

                // 生成新的文件名（解决重名问题）
                String newFileName = resolveFileNameConflict(targetParentId, sourceFile.getFileName());

                // 生成访问路径
                String dateDir = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
                String physicalName = Paths.get(newFilePath).getFileName().toString();
                String fileHref = "/fe/file/download/" + dateDir + "/" + physicalName;

                // 获取文件大小
                long fileSize = 0;
                try {
                    fileSize = Files.size(Paths.get(newFilePath));
                } catch (IOException e) {
                    log.warn("获取文件大小失败: {}", newFilePath, e);
                }

                // 创建新文件记录
                FeFileManagerPO newFile = new FeFileManagerPO();
                newFile.setFileName(newFileName);
                newFile.setFileSize(fileSize);
                newFile.setFileType(sourceFile.getFileType());
                newFile.setFileSuffix(sourceFile.getFileSuffix());
                newFile.setFileHref(fileHref);
                newFile.setFilePath(newFilePath);
                newFile.setFileParentId(targetParentId);
                newFile.setFileFloor(1);
                newFile.setVersionNum(1);
                newFile.setRecycleFlag("0");
                newFile.setFileNum(generateFileNum());
                newFile.setIsPublic(sourceFile.getIsPublic());
                newFile.setDescription(sourceFile.getDescription());
                newFile.setTags(sourceFile.getTags());
                newFile.setDelFlag("0");
                newFile.setCreateBy(userId);
                newFile.setCreateTime(LocalDateTime.now());
                newFile.setUpdateBy(userId);
                newFile.setUpdateTime(LocalDateTime.now());
                fileMapper.insert(newFile);

                // 创建者自动拥有所有权限
                FeFileManagerAuthPO auth = createOwnerAuth(newFile.getId(), userId, userName);
                authMapper.insert(auth);

                // 复制权限（可选：如果需要保留原权限）
                copyAuthRecords(sourceFile.getId(), newFile.getId());

                result.setSuccess(true);
                result.setNewFileId(newFile.getId());
                result.setNewFileName(newFileName);
                result.setFileType(sourceFile.getFileType());
                result.setFileSize(fileSize);
                result.setCreateTime(newFile.getCreateTime());

                log.info("[CopyFile] 复制成功: sourceId={}, newId={}, name={}", sourceId, newFile.getId(), newFileName);
            } catch (Exception e) {
                log.error("[CopyFile] 复制文件失败: sourceId={}", sourceId, e);
                result.setSuccess(false);
                result.setErrorMessage("复制失败: " + e.getMessage());
            }
            results.add(result);
        }

        return results;
    }

    /**
     * 20260428-复制物理文件到新位置
     */
    private String copyPhysicalFile(String sourcePath) {
        if (sourcePath == null || sourcePath.isEmpty()) {
            return null;
        }

        java.io.File sourceFile = new java.io.File(sourcePath);
        if (!sourceFile.exists()) {
            log.warn("[CopyPhysicalFile] 源文件不存在: {}", sourcePath);
            return null;
        }

        // 创建保存目录
        String dateDir = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String saveDir = DOC_TEMPLATE_DIR + dateDir + "/";
        try {
            Files.createDirectories(Paths.get(saveDir));
        } catch (IOException e) {
            log.error("[CopyPhysicalFile] 创建目录失败: {}", saveDir, e);
            return null;
        }

        // 生成新文件名
        String originalName = sourceFile.getName();
        String extension = "";
        int dotIndex = originalName.lastIndexOf('.');
        if (dotIndex > 0) {
            extension = originalName.substring(dotIndex);
        }
        String newFileName = System.currentTimeMillis() + "_" + (int)(Math.random() * 10000) + extension;
        String targetPath = saveDir + newFileName;

        // 复制文件
        try {
            Files.copy(sourceFile.toPath(), Paths.get(targetPath));
            return targetPath;
        } catch (IOException e) {
            log.error("[CopyPhysicalFile] 复制文件失败: {} -> {}", sourcePath, targetPath, e);
            return null;
        }
    }

    /**
     * 20260428-解决文件名冲突
     */
    private String resolveFileNameConflict(Long parentId, String originalName) {
        String baseName = originalName;
        String extension = "";
        int dotIndex = originalName.lastIndexOf('.');
        if (dotIndex > 0) {
            baseName = originalName.substring(0, dotIndex);
            extension = originalName.substring(dotIndex);
        }

        String newName = originalName;
        int counter = 1;
        while (isFileNameExists(parentId, newName)) {
            newName = baseName + "(" + counter + ")" + extension;
            counter++;
            if (counter > 100) {
                // 防止无限循环
                newName = baseName + "_" + System.currentTimeMillis() + extension;
                break;
            }
        }
        return newName;
    }

    /**
     * 20260428-检查文件名是否已存在
     */
    private boolean isFileNameExists(Long parentId, String fileName) {
        List<Map<String, Object>> existingFiles = fileMapper.selectChildFiles(parentId, null, "0");
        for (Map<String, Object> file : existingFiles) {
            String name = (String) file.get("file_name");
            if (fileName.equals(name)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 20260428-复制权限记录
     */
    private void copyAuthRecords(Long sourceFileId, Long newFileId) {
        // 这里可以实现从源文件复制权限到新文件的逻辑
        // 目前只给创建者添加权限，其他权限暂不复制
    }

    // ==================== 私有工具方法 ====================

    private FeFileManagerAuthPO createOwnerAuth(Long fileId, String userId, String userName) {
        FeFileManagerAuthPO auth = new FeFileManagerAuthPO();
        auth.setFileId(fileId);
        auth.setAuthType("1");
        auth.setAuthObjId(userId);
        auth.setAuthObjName(userName);
        auth.setAuthObjType("user");
        auth.setReadAuth("1");
        auth.setDownAuth("1");
        auth.setEditAuth("1");
        auth.setDelAuth("1");
        auth.setCreateAuth("1");
        auth.setOwnerAuth("1");
        auth.setCreateTime(LocalDateTime.now());
        return auth;
    }

    private FeFileManagerAuthPO createAuthFromGrant(Long fileId,
            org.flowengine.filemanager.application.filemanager.dto.FeFileAuthGrantDTO g) {
        FeFileManagerAuthPO a = new FeFileManagerAuthPO();
        a.setFileId(fileId);
        a.setAuthType("1");
        a.setAuthObjId(g.getAuthObjId());
        a.setAuthObjName(g.getAuthObjName());
        a.setAuthObjType(g.getAuthObjType());
        a.setReadAuth(g.getReadAuth());
        a.setDownAuth(g.getDownAuth());
        a.setEditAuth(g.getEditAuth());
        a.setDelAuth(g.getDelAuth());
        a.setCreateAuth(g.getCreateAuth());
        a.setOwnerAuth(g.getOwnerAuth());
        a.setCreateTime(LocalDateTime.now());
        return a;
    }

    private FeFileManagerRecyclePO createRecycleRecord(Map<String, Object> f, String userId) {
        FeFileManagerRecyclePO r = new FeFileManagerRecyclePO();
        r.setFileId(f.get("id") != null ? ((Number) f.get("id")).longValue() : null);
        r.setFileName((String) f.get("file_name"));
        r.setFileSize(f.get("file_size") != null ? ((Number) f.get("file_size")).longValue() : null);
        r.setFileType((String) f.get("file_type"));
        r.setFileHref((String) f.get("file_href"));
        r.setFileFloor(f.get("file_floor") != null ? ((Number) f.get("file_floor")).intValue() : null);
        r.setFilePath((String) f.get("file_path"));
        r.setRecycleTime(LocalDateTime.now());
        r.setExpireTime(LocalDateTime.now().plusDays(30));
        r.setDeleteBy(userId);
        return r;
    }

    private String generateFileNum() {
        return "FE" + System.currentTimeMillis() + IdUtil.fastSimpleUUID().substring(0, 6).toUpperCase();
    }

    // ==================== 20260428 文件管理扩展接口 ====================

    /**
     * 20260428-更新文件置顶状态
     * @param fileId 文件ID
     * @param isTop 是否置顶 (0=取消置顶, 1=置顶)
     * @param userId 操作者ID
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateFileTop(Long fileId, String isTop, String userId) {
        if (fileId == null) {
            throw new IllegalArgumentException("文件ID不能为空");
        }
        if (!"0".equals(isTop) && !"1".equals(isTop)) {
            throw new IllegalArgumentException("isTop参数无效，只支持0或1");
        }

        FeFileManagerPO file = fileMapper.selectById(fileId);
        if (file == null) {
            throw new IllegalArgumentException("文件不存在");
        }

        int rows = fileMapper.updateFileTop(fileId, isTop, userId);
        log.info("[UpdateTop] 更新置顶状态: fileId={}, isTop={}, rows={}", fileId, isTop, rows);
        return rows > 0;
    }

    /**
     * 20260428-增加文件下载次数
     * @param fileId 文件ID
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean incrementDownloadCount(Long fileId) {
        if (fileId == null) {
            throw new IllegalArgumentException("文件ID不能为空");
        }

        FeFileManagerPO file = fileMapper.selectById(fileId);
        if (file == null) {
            throw new IllegalArgumentException("文件不存在");
        }

        int rows = fileMapper.incrementDownloadCount(fileId);
        log.info("[UpdateDownload] 增加下载次数: fileId={}, rows={}", fileId, rows);
        return rows > 0;
    }

    /**
     * 20260428-更新文件版本号
     * @param fileId 文件ID
     * @param userId 操作者ID
     * @return 新的版本号
     */
    @Transactional(rollbackFor = Exception.class)
    public Integer iterationFileVersionNum(Long fileId, String userId) {
        if (fileId == null) {
            throw new IllegalArgumentException("文件ID不能为空");
        }

        FeFileManagerPO file = fileMapper.selectById(fileId);
        if (file == null) {
            throw new IllegalArgumentException("文件不存在");
        }

        int currentVersion = file.getVersionNum() != null ? file.getVersionNum() : 0;
        int newVersion = currentVersion + 1;

        fileMapper.updateVersionNum(fileId, newVersion, userId);
        log.info("[UpdateVersion] 迭代版本号: fileId={}, oldVersion={}, newVersion={}", fileId, currentVersion, newVersion);
        return newVersion;
    }

    /**
     * 20260603-清空回收站（一键清空当前用户删除的文件）
     * @param userId 用户ID
     * @param isAdmin 是否为管理员（管理员可清空所有用户的回收站）
     * @return 清空的文件数量
     */
    @Transactional(rollbackFor = Exception.class)
    public int emptyRecycle(String userId, boolean isAdmin) {
        // 1. 查询回收站中的所有文件
        List<FeFileManagerRecyclePO> recycleList = isAdmin
            ? recycleMapper.selectAllRecycleRecords()
            : recycleMapper.selectRecycleListByUser(userId, 0, Integer.MAX_VALUE);

        if (recycleList == null || recycleList.isEmpty()) {
            log.info("[EmptyRecycle] 回收站为空，无需清空: userId={}, isAdmin={}", userId, isAdmin);
            return 0;
        }

        // 2. 批量删除物理文件
        int deletedPhysicalCount = 0;
        for (FeFileManagerRecyclePO recycle : recycleList) {
            String filePath = recycle.getFilePath();
            if (filePath != null && !filePath.isEmpty()) {
                boolean deleted = deletePhysicalFile(filePath);
                if (deleted) {
                    deletedPhysicalCount++;
                }
            }
        }

        // 3. 收集所有文件ID
        List<Long> fileIds = recycleList.stream()
            .map(FeFileManagerRecyclePO::getFileId)
            .filter(id -> id != null)
            .toList();

        // 4. 从文件表中批量删除记录
        if (!fileIds.isEmpty()) {
            fileMapper.batchDeleteByIds(fileIds);
        }

        // 5. 清空回收站表（按用户或全部）
        if (isAdmin) {
            recycleMapper.deleteAllRecycleRecords();
        } else {
            recycleMapper.deleteAllByUserId(userId);
        }

        log.info("[EmptyRecycle] 清空回收站完成: userId={}, isAdmin={}, 物理文件数={}, 数据库记录数={}",
            userId, isAdmin, deletedPhysicalCount, recycleList.size());

        return recycleList.size();
    }

    /**
     * 20260603-删除物理文件
     * @param filePath 物理文件路径
     * @return 是否删除成功
     */
    private boolean deletePhysicalFile(String filePath) {
        try {
            java.io.File file = new java.io.File(filePath);
            if (file.exists()) {
                boolean deleted = file.delete();
                if (deleted) {
                    log.debug("[DeletePhysicalFile] 删除物理文件成功: {}", filePath);
                } else {
                    log.warn("[DeletePhysicalFile] 删除物理文件失败（可能被其他进程占用）: {}", filePath);
                }
                return deleted;
            } else {
                log.debug("[DeletePhysicalFile] 物理文件不存在（可能已被删除）: {}", filePath);
                return true;
            }
        } catch (Exception e) {
            log.error("[DeletePhysicalFile] 删除物理文件异常: {}", filePath, e);
            return false;
        }
    }

    /**
     * 20260428-获取文件信息用于预览
     * @param fileId 文件ID
     * @return 文件信息 (filePath, fileName, fileSuffix, fileType)
     */
    public FeFileManagerPO getFileForPreview(Long fileId) {
        if (fileId == null) {
            throw new IllegalArgumentException("文件ID不能为空");
        }
        return fileMapper.selectById(fileId);
    }

    // ==================== 20260603 删除进度查询（完整版） ====================

    /**
     * 20260603-获取删除任务进度（完整版）
     * 对应j系统 getDeleteProgress()
     *
     * @param taskId 任务ID
     * @return 任务信息，包含进度详情
     */
    public FeAsyncTaskPO getDeleteProgress(String taskId) {
        if (taskId == null || taskId.isEmpty()) {
            log.warn("[getDeleteProgress] taskId为空");
            return null;
        }
        FeAsyncTaskPO task = asyncTaskMapper.selectByTaskId(taskId);
        if (task == null) {
            log.warn("[getDeleteProgress] 任务不存在: taskId={}", taskId);
        }
        return task;
    }

    /**
     * 20260603-取消删除任务
     * 只能取消pending状态的任务
     *
     * @param taskId 任务ID
     * @return 是否取消成功
     */
    public boolean cancelDeleteTask(String taskId) {
        if (taskId == null || taskId.isEmpty()) {
            log.warn("[cancelDeleteTask] taskId为空");
            return false;
        }

        FeAsyncTaskPO task = asyncTaskMapper.selectByTaskId(taskId);
        if (task == null) {
            log.warn("[cancelDeleteTask] 任务不存在: taskId={}", taskId);
            return false;
        }

        // 只能取消pending状态的任务
        if (!"pending".equals(task.getStatus())) {
            log.warn("[cancelDeleteTask] 任务无法取消（非pending状态）: taskId={}, status={}", taskId, task.getStatus());
            return false;
        }

        int updated = asyncTaskMapper.updateStatus(taskId, "cancelled");
        if (updated > 0) {
            log.info("[cancelDeleteTask] 任务已取消: taskId={}", taskId);
            return true;
        }
        return false;
    }

    // ==================== 20260603 异步删除任务（对应对j系统 asyncDelToRecycle） ====================

    /**
     * 20260603-创建异步删除任务
     * 对应j系统 AsyncDeleteService.createDeleteTask()
     *
     * @param paths 文件路径列表
     * @return 任务ID
     */
    public String createAsyncDeleteTask(List<String> paths) throws com.fasterxml.jackson.core.JsonProcessingException {
        // 生成唯一任务ID
        String taskId = "task_delete_" + System.currentTimeMillis() + "_" + IdUtil.fastSimpleUUID().substring(0, 8);

        // 创建任务记录
        FeAsyncTaskPO task = new FeAsyncTaskPO();
        task.setTaskId(taskId);
        task.setTaskType("delete");
        task.setTaskName("异步删除任务");
        task.setStatus("pending");
        task.setTotalCount(paths.size());
        task.setProcessedCount(0);
        task.setFailedCount(0);
        task.setParams(objectMapper.writeValueAsString(paths));
        task.setCreateBy("system");
        task.setCreateTime(java.time.LocalDateTime.now());

        asyncTaskMapper.insert(task);

        log.info("[createAsyncDeleteTask] 创建异步删除任务: taskId={}, 文件数量={}", taskId, paths.size());

        // 异步执行删除任务
        executeAsyncDeleteTask(taskId, paths);

        return taskId;
    }

    /**
     * 20260603-异步执行删除任务（对应对j系统 executeDeleteTaskAsync）
     * 根据文件数量动态调整批量大小和休眠时间
     *
     * @param taskId 任务ID
     * @param paths 文件路径列表
     */
    @org.springframework.scheduling.annotation.Async("fileManagerTaskExecutor")
    public void executeAsyncDeleteTask(String taskId, List<String> paths) {
        try {
            // 更新状态为处理中
            asyncTaskMapper.updateStatus(taskId, "processing");
            asyncTaskMapper.updateProgress(taskId, 0, 0);
            log.info("[executeAsyncDeleteTask] 开始执行异步删除任务: taskId={}", taskId);

            int totalCount = paths.size();
            int processedCount = 0;
            int failedCount = 0;

            // 根据文件数量动态调整批量大小和休眠时间
            int batchSize;
            int sleepTime;
            if (totalCount >= 1000) {
                batchSize = 100;
                sleepTime = 80;
            } else if (totalCount >= 500) {
                batchSize = 80;
                sleepTime = 100;
            } else if (totalCount >= 100) {
                batchSize = 50;
                sleepTime = 120;
            } else {
                batchSize = 30;
                sleepTime = 150;
            }

            log.info("[executeAsyncDeleteTask] 删除任务配置: 文件数={}, 批量大小={}, 休眠时间={}ms",
                    totalCount, batchSize, sleepTime);

            // 分批处理
            for (int i = 0; i < totalCount; i += batchSize) {
                int endIndex = Math.min(i + batchSize, totalCount);
                List<String> batch = paths.subList(i, endIndex);

                try {
                    // 批量删除到回收站（这里通过文件ID批量处理）
                    for (String path : batch) {
                        try {
                            moveFileToRecycleByPath(path);
                            processedCount++;
                        } catch (Exception e) {
                            failedCount++;
                            log.error("[executeAsyncDeleteTask] 删除文件失败: path={}, error={}", path, e.getMessage());
                        }
                    }
                } catch (Exception e) {
                    failedCount += batch.size();
                    log.error("[executeAsyncDeleteTask] 批次删除失败: taskId={}, error={}", taskId, e.getMessage());
                }

                // 更新进度
                asyncTaskMapper.updateProgress(taskId, processedCount, failedCount);

                // 动态休眠，避免占用过多资源
                if (i + batchSize < totalCount) {
                    try {
                        Thread.sleep(sleepTime);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        log.warn("[executeAsyncDeleteTask] 任务被中断: taskId={}", taskId);
                        break;
                    }
                }
            }

            // 标记完成
            asyncTaskMapper.updateStatus(taskId, "completed");
            log.info("[executeAsyncDeleteTask] 异步删除任务完成: taskId={}, 成功={}, 失败={}",
                    taskId, processedCount, failedCount);

        } catch (Exception e) {
            // 标记失败
            asyncTaskMapper.updateStatus(taskId, "failed");
            asyncTaskMapper.updateErrorMsg(taskId, e.getMessage());
            log.error("[executeAsyncDeleteTask] 异步删除任务失败: taskId={}, error={}", taskId, e.getMessage(), e);
        }
    }

    /**
     * 20260603-根据文件路径移动文件到回收站
     *
     * @param path 文件路径
     */
    private void moveFileToRecycleByPath(String path) {
        if (StrUtil.isEmpty(path)) {
            return;
        }
        // 根据文件路径查找文件ID，然后移动到回收站
        FeFileManagerPO file = fileMapper.selectByFileHref(path);
        if (file != null && !"1".equals(file.getRecycleFlag())) {
            moveToRecycle(List.of(file.getId()), file.getCreateBy());
        }
    }
}
