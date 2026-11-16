package org.flowengine.filemanager.web.filemanager;

import cn.dev33.satoken.annotation.SaIgnore;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.security.FileSecurityValidator;
import org.flowengine.common.core.utils.SecurityPathUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.dto.BatchMoveRequest;
import org.flowengine.filemanager.application.filemanager.dto.BatchRestoreResultDTO;
import org.flowengine.filemanager.application.filemanager.dto.FeFileQueryDTO;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeAsyncTaskPO;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerSharePO;
import org.flowengine.filemanager.application.filemanager.dto.FeFileUploadDTO;
import org.flowengine.filemanager.application.filemanager.dto.FeFileAuthGrantDTO;
import org.flowengine.filemanager.application.filemanager.dto.FeFileShareDTO;
import org.flowengine.filemanager.application.filemanager.dto.FeFileFavoriteDTO;
import org.flowengine.filemanager.application.filemanager.dto.FeFileVersionDTO;
import org.flowengine.filemanager.application.filemanager.service.FeFileQueryService;
import org.flowengine.filemanager.application.filemanager.service.FeFileOperationService;
import org.flowengine.filemanager.application.filemanager.service.FeFileAuthShareService;
import org.flowengine.filemanager.application.filemanager.service.FeFileManagerEnhancedService;
import org.flowengine.filemanager.application.filemanager.service.FeFileLogService;
import org.flowengine.filemanager.application.filemanager.service.FeFilePreviewService;

import static org.flowengine.filemanager.application.filemanager.service.FeFileLogService.*;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * 20260401-文件管理 Controller (高性能重构版)
 * 
 * 高性能拆分：按业务域拆分，原代码已拆分为以下独立Service：
 * - FeFileQueryService     : 文件查询服务
 * - FeFileOperationService : 文件操作服务
 * - FeFileAuthShareService : 权限与分享服务
 * - FeFileLogService       : 文件日志服务
 * 
 * 本Controller保持向后兼容，实际业务委托给拆分后的Service
 */
@Slf4j
@RestController
@RequestMapping("/fe/file-manager")
public class FeFileManagerController {

    private final FeFileQueryService queryService;
    private final FeFileOperationService operationService;
    private final FeFileAuthShareService authShareService;
    private final FeFileManagerEnhancedService enhancedService;
    private final FeFilePreviewService previewService;
    // ✅ 20260604-已对齐：注入日志服务
    private final org.flowengine.filemanager.application.filemanager.service.FeFileLogService logService;
    // ✅ 20260910-陈伟华：注入用户记录服务
    private final org.flowengine.filemanager.application.filemanager.service.FeFileUserRecordService userRecordService;
    // ✅ 20260910-陈伟华：注入文件管理仓储
    private final org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository fileManagerRepository;
    // 20261005-chenweihua：注入文件存储端口（存储抽象），所有文件读写/路径解析统一收口
    private final org.flowengine.filemanager.domain.service.filemanager.FileStorage fileStorage;

    public FeFileManagerController(FeFileQueryService queryService,
                                 FeFileOperationService operationService,
                                 FeFileAuthShareService authShareService,
                                 FeFileManagerEnhancedService enhancedService,
                                 FeFilePreviewService previewService,
                                 // ✅ 20260604-已对齐：日志服务注入
                                 org.flowengine.filemanager.application.filemanager.service.FeFileLogService logService,
                                 // ✅ 20260910-陈伟华：用户记录服务注入
                                 org.flowengine.filemanager.application.filemanager.service.FeFileUserRecordService userRecordService,
                                 // ✅ 20260910-陈伟华：文件管理仓储注入
                                 org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository fileManagerRepository,
                                 // 20261005-chenweihua：文件存储端口注入
                                 org.flowengine.filemanager.domain.service.filemanager.FileStorage fileStorage) {
        this.queryService = queryService;
        this.operationService = operationService;
        this.authShareService = authShareService;
        this.enhancedService = enhancedService;
        this.previewService = previewService;
        this.logService = logService;
        this.userRecordService = userRecordService;
        this.fileManagerRepository = fileManagerRepository;
        this.fileStorage = fileStorage;
    }

    /**
     * ✅ 20261005-陈伟华：审计日志为旁路行为，写失败绝不回滚业务结果、不外抛。
     * 原因：业务（如 moveToRecycle/upload）已在独立事务中提交，日志失败仅应告警，
     * 否则前端会收到"失败"而数据实际已变更，造成体验与数据不一致。
     */
    private void safeLog(String action, Runnable logAction) {
        try {
            logAction.run();
        } catch (Exception e) {
            log.warn("[审计日志] {}记录失败（不影响业务结果）: {}", action, e.getMessage());
        }
    }

    // ==================== 文件查询 ====================

    @PostMapping("/list")
    public R<?>  getFileList(@RequestBody FeFileQueryDTO query) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = queryService.findFileList(
                query.getFileName(), query.getFileType(), query.getRecycleFlag(),
                userId, query.getLibraryId(), query.getFileParentId(),
                query.getPageNo() != null ? query.getPageNo() : 1,
                query.getPageSize() != null ? query.getPageSize() : 20);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询文件列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/root")
    public R<?>  getRootFiles(
            @RequestParam(required = false, defaultValue = "0") String recycleFlag,
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(queryService.findRootFiles(userId, recycleFlag, pageNo, pageSize));
        } catch (Exception e) {
            log.error("查询根目录文件失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/children")
    public R<?>  getChildFiles(
            @RequestParam Long parentId,
            @RequestParam(required = false, defaultValue = "0") String recycleFlag,
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(queryService.findChildFiles(parentId, userId, recycleFlag, pageNo, pageSize));
        } catch (Exception e) {
            log.error("查询子目录文件失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20261116-chenweihua：性能优化——深度查询文件夹下所有层级的文档（不含文件夹）。
     * 帮文库首页/分类页原先由前端逐文件夹 BFS 调 /children 形成请求瀑布，
     * 改为后端单条递归 SQL 一次返回，前端每个文件夹只需这一个请求。
     * limit 默认 200（首页展示上限），Service 层另有 1~500 兜底。
     */
    @GetMapping("/children/deep")
    public R<?> getDescendantFiles(
            @RequestParam Long parentId,
            @RequestParam(required = false, defaultValue = "200") int limit) {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(queryService.findDescendantFiles(parentId, userId, limit));
        } catch (Exception e) {
            log.error("深度查询文件夹文档失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/detail")
    public R<?> getFileDetail(@RequestParam Long fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> detail = queryService.findById(fileId);
            if (detail == null) {
                return R.fail("文件不存在");
            }
            // ✅ 20261005-陈伟华：详情接口补读权限校验（原实现任意登录用户可凭 fileId 取他人文件详情）
            boolean isOwner = userId.equals(String.valueOf(detail.get("createBy")));
            boolean isPublic = "1".equals(String.valueOf(detail.get("isPublic")));
            boolean hasRead = "1".equals(authShareService.checkFileAuth(fileId, userId).get("read"));
            if (!isOwner && !isPublic && !hasRead) {
                return R.fail("无权查看该文件详情");
            }
            // ✅ 20261005-陈伟华：剔除服务器物理路径，避免目录结构泄露（副本拷贝，不污染缓存对象）
            Map<String, Object> safeDetail = new HashMap<>(detail);
            safeDetail.remove("filePath");
            return R.ok(safeDetail);
        } catch (Exception e) {
            log.error("查询文件详情失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/folders")
    public R<?>  getAllFolders() {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(queryService.findAllFolders(userId));
        } catch (Exception e) {
            log.error("查询文件夹失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20261114-chenweihua：侧栏「全部文件」目录树的文件节点（扁平列表）。
     * 与 /folders 同一权限口径（本人创建 / 公开 / 显式授权），前端把两份扁平列表
     * 合起来本地构树，因此只返回树渲染需要的最小字段，不做文件存在性检查。
     */
    @GetMapping("/tree-files")
    public R<?>  getTreeFiles() {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(queryService.findAllTreeFiles(userId));
        } catch (Exception e) {
            log.error("查询目录树文件失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    // ==================== 全局文件搜索 ====================

    /**
     * 20260603-全局搜索文件
     * 支持按文件名、文件描述、标签、后缀搜索
     * 支持按文件类型筛选
     *
     * 20261115-chenweihua：P1-10 高级筛选——新增时间/大小区间与服务端排序参数，全部可选，
     * 不传时行为与旧版完全一致（置顶优先 + 创建时间倒序），旧前端零改动可用。
     *
     * @param keyword         搜索关键字
     * @param fileType        文件类型（可选，如：folder, image, video, audio, pdf, word, excel, ppt, text, zip, other）
     * @param createTimeStart 创建时间下限（可选，yyyy-MM-dd HH:mm:ss，含）
     * @param createTimeEnd   创建时间上限（可选，yyyy-MM-dd HH:mm:ss，含）
     * @param sizeMin         文件大小下限（可选，字节，含）
     * @param sizeMax         文件大小上限（可选，字节，含）
     * @param sortField       排序字段（可选，白名单 name/size/createTime，非法值按 createTime）
     * @param sortOrder       排序方向（可选，asc/desc，非法值按 desc）
     * @param pageNo          页码，默认1
     * @param pageSize        每页条数，默认20
     */
    @GetMapping("/search")
    public R<?>  searchAllFiles(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String fileType,
            @RequestParam(required = false) String createTimeStart,
            @RequestParam(required = false) String createTimeEnd,
            @RequestParam(required = false) Long sizeMin,
            @RequestParam(required = false) Long sizeMax,
            @RequestParam(required = false) String sortField,
            @RequestParam(required = false) String sortOrder,
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            // 20261115-chenweihua：Controller 只做参数绑定转发；userId 取自登录态而非请求参数，ACL 口径不变
            org.flowengine.filemanager.domain.model.filemanager.value.FileSearchQuery query =
                    new org.flowengine.filemanager.domain.model.filemanager.value.FileSearchQuery();
            query.setKeyword(keyword);
            query.setFileType(fileType);
            query.setCreateTimeStart(createTimeStart);
            query.setCreateTimeEnd(createTimeEnd);
            query.setSizeMin(sizeMin);
            query.setSizeMax(sizeMax);
            query.setSortField(sortField);
            query.setSortOrder(sortOrder);
            Map<String, Object> result = queryService.searchAllFiles(query, userId, pageNo, pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("全局文件搜索失败", e);
            return R.fail("搜索失败: " + e.getMessage());
        }
    }

    @GetMapping("/recycle/list")
    public R<?>  getRecycleList(
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(queryService.findRecycleList(userId, pageNo, pageSize));
        } catch (Exception e) {
            log.error("查询回收站失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    // ==================== 文件操作 ====================

    @PostMapping("/folder/create")
    public R<?> createFolder(@RequestParam String folderName,
                             @RequestParam(required = false) Long parentId) {
        try {
            Long loginUserId = LoginHelper.getUserId();
            if (loginUserId == null) {
                return R.fail("用户未登录");
            }
            String userId = String.valueOf(loginUserId);
            String userName = LoginHelper.getUsername();
            Long newFolderId = operationService.createFolder(folderName, parentId, userId, userName);
            // ✅ 20261005-陈伟华：P1 审计日志——创建文件夹落 CREATE 日志（旁路，失败不阻塞）
            if (newFolderId != null) {
                safeLog("创建文件夹", () -> logService.addLog(newFolderId, LOG_TYPE_CREATE, userId, userName,
                        LoginHelper.getIpaddr(), LoginHelper.getDeviceType(), "创建文件夹：" + folderName));
            }
            return R.ok(newFolderId);
        } catch (Exception e) {
            log.error("创建文件夹失败", e);
            return R.fail("创建失败: " + e.getMessage());
        }
    }

    @PostMapping("/upload")
    public R<?>  uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) Long parentId,
            @RequestParam(required = false) Long libraryId,
            @RequestParam(required = false, defaultValue = "0") String isPublic,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) String tags) {
        // ✅ 20261005-陈伟华：savePath 在 try 外声明，供 catch 回滚清理孤儿物理文件
        String savePath = null;
        try {
            // ⚠️ 安全验证：检查文件类型和内容
            FileSecurityValidator.ValidationResult validation = FileSecurityValidator.validate(file);
            if (!validation.isValid()) {
                log.warn("[文件上传] 安全验证失败: {}, filename={}", 
                    validation.getMessage(), validation.getOriginalName());
                return R.fail(validation.getMessage());
            }

            // 20261018-chenweihua-安全整改（H-8）：validate() 的黑名单只覆盖可执行/脚本类，
            // html/svg/xml 不在其中，而本模块落盘目录被 WebMvcConfig 以静态资源映射、
            // 且 application.yml 的 security.excludes 含 /**/*.html（Sa-Token 拦截器不执行）。
            // 两者叠加：上传 .html 后 URL 匿名可访问且以 text/html 返回 → 同源存储型 XSS。
            // IM 上传已加同一道判定（ImMessageController），此处补齐，口径保持一致。
            String originalFilename = file.getOriginalFilename();
            String suffix = extractSuffix(originalFilename);
            if (FileSecurityValidator.XSS_CAPABLE_EXTENSIONS.contains(suffix)) {
                log.warn("[Security] 文件上传命中可执行脚本后缀: filename={}, suffix={}",
                    originalFilename, suffix);
                return R.fail("不支持的文件类型: ." + suffix);
            }

            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();

            // 保存文件到上传目录（按模块+年月分类）
            String saveDir = fileStorage.ensureDirectory(FileStorage.MODULE_FILEMANAGER);
            String savedName = UUID.randomUUID() + "." + suffix;
            savePath = saveDir + savedName;
            // 20261005-chenweihua：写入统一走 FileStorage 端口（本地实现等价于原 transferTo）
            try (InputStream uploadIn = file.getInputStream()) {
                fileStorage.write(uploadIn, savePath);
            }

            // 生成访问URL（使用相对路径）
            String fileHref = fileStorage.buildRelativePath(FileStorage.MODULE_FILEMANAGER, savedName);
            String fileType = guessFileType(suffix);

            FeFileUploadDTO dto = new FeFileUploadDTO();
            dto.setFileName(originalFilename);
            dto.setFileSize(file.getSize());
            dto.setFileType(fileType);
            dto.setFileSuffix(suffix);
            dto.setFileParentId(parentId);
            dto.setLibraryId(libraryId);
            dto.setIsPublic(isPublic);
            dto.setDescription(description);
            dto.setTags(tags);

            log.info("[文件上传] 成功: filename={}, size={}, type={}, userId={}",
                originalFilename, file.getSize(), suffix, userId);
            Long savedFileId = operationService.saveFile(dto, fileHref, savePath, userId, userName);
            // ✅ 20261005-陈伟华：P1 审计日志——上传成功落 CREATE 日志（旁路，失败不阻塞）
            if (savedFileId != null) {
                safeLog("上传文件", () -> logService.addLog(savedFileId, LOG_TYPE_CREATE, userId, userName,
                        LoginHelper.getIpaddr(), LoginHelper.getDeviceType(), "上传文件：" + originalFilename));
            }
            // ✅ 20261005-陈伟华-P1-3：图片上传后立即预热缩略图，保证列表缩略图首次访问即有缓存；
            // 失败仅告警，不影响上传结果
            if (savedFileId != null && "image".equals(fileType)) {
                try {
                    previewService.generateThumbnail(savePath, suffix);
                } catch (Exception thumbEx) {
                    log.warn("[文件上传] 缩略图预热失败(不影响上传): fileId={}, error={}",
                            savedFileId, thumbEx.getMessage());
                }
            }
            return R.ok(savedFileId);
        } catch (Exception e) {
            // ✅ 20261005-陈伟华：DB 落库失败时删除已写入的物理文件，避免孤儿文件与磁盘泄漏
            if (savePath != null) {
                try {
                    fileStorage.delete(savePath);
                } catch (Exception cleanupEx) {
                    log.warn("[文件上传] 清理失败文件 {} 异常: {}", savePath, cleanupEx.getMessage());
                }
            }
            log.error("[文件上传] 失败: filename={}", file.getOriginalFilename(), e);
            return R.fail("上传失败: " + e.getMessage());
        }
    }

    @PostMapping("/recycle")
    public R<?>  moveToRecycle(@RequestBody List<Long> fileIds) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            operationService.moveToRecycle(fileIds, userId);
            // ✅ 20261005-陈伟华：P1 审计日志——移入回收站落 DELETE 日志（旁路，失败不阻塞）
            safeLog("移入回收站", () -> logService.batchAddLog(fileIds, LOG_TYPE_DELETE, userId, userName,
                    LoginHelper.getIpaddr(), LoginHelper.getDeviceType(), "移入回收站"));
            return R.ok(true);
        } catch (Exception e) {
            log.error("移动到回收站失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-异步删除文件或文件夹到回收站
     * 对应j系统 asyncDelToRecycle()
     * 适用于大量文件，立即返回任务ID，前端可轮询查询进度
     *
     * @param dataMap 包含path数组的Map
     * @return 包含taskId的结果
     */
    @PostMapping("/asyncDelToRecycle")
    public R<?> asyncDelToRecycle(@RequestBody Map<String, Object> dataMap) {
        try {
            @SuppressWarnings("unchecked")
            List<String> pathArr = (List<String>) dataMap.get("path");

            if (pathArr == null || pathArr.isEmpty()) {
                return R.fail("文件路径不能为空");
            }

            // 20260603-创建异步删除任务
            String taskId = operationService.createAsyncDeleteTask(pathArr);

            // 20260603-返回任务ID
            Map<String, String> result = new HashMap<>();
            result.put("taskId", taskId);
            result.put("message", "删除任务已创建，请查询进度");

            return R.ok(result);
        } catch (Exception e) {
            log.error("创建异步删除任务失败", e);
            return R.fail("创建任务失败: " + e.getMessage());
        }
    }

    @PostMapping("/restore")
    public R<?>  restoreFromRecycle(@RequestBody List<Long> fileIds) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            operationService.restoreFromRecycle(fileIds, userId);
            // ✅ 20261005-陈伟华：P1 审计日志——还原落 EDIT 日志（旁路，失败不阻塞）
            safeLog("还原文件", () -> logService.batchAddLog(fileIds, LOG_TYPE_EDIT, userId, userName,
                    LoginHelper.getIpaddr(), LoginHelper.getDeviceType(), "从回收站还原"));
            return R.ok(true);
        } catch (Exception e) {
            log.error("还原文件失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-批量还原回收站文件
     */
    @PostMapping("/recycle/restore/batch")
    public R<?>  batchRestore(@RequestBody List<Long> fileIds) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            List<BatchRestoreResultDTO> results = operationService.batchRestore(fileIds, userId, userName);
            return R.ok(results);
        } catch (Exception e) {
            log.error("批量还原文件失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    @PostMapping("/delete")
    public R<?>  permanentDelete(@RequestBody List<Long> fileIds) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            // ✅ 20261005-陈伟华：P1 审计日志——永久删除需在物理删除前记录，失败不阻塞后续删除（旁路）
            safeLog("彻底删除", () -> logService.batchAddLog(fileIds, LOG_TYPE_DELETE, userId, userName,
                    LoginHelper.getIpaddr(), LoginHelper.getDeviceType(), "彻底删除"));
            operationService.permanentDelete(fileIds, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("彻底删除失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    // ==================== 20260603 删除进度查询（完整版） ====================

    /**
     * 20260603-查询异步删除任务进度（完整版）
     * 对应j系统 getDeleteProgress()，返回完整进度信息
     *
     * @param taskId 任务ID
     * @return 任务进度信息
     */
    @GetMapping("/delete/progress")
    public R<?> getDeleteProgress(@RequestParam String taskId) {
        try {
            Map<String, Object> task = operationService.getDeleteProgress(taskId);

            if (task == null) {
                return R.fail("任务不存在");
            }

            Map<String, Object> result = new HashMap<>();
            result.put("taskId", task.get("taskId"));
            result.put("status", task.get("status"));
            result.put("total", task.get("totalCount"));
            result.put("processed", task.get("processedCount"));
            result.put("failed", task.get("failedCount"));
            result.put("startTime", task.get("startTime"));
            result.put("endTime", task.get("endTime"));
            result.put("errorMsg", task.get("errorMsg"));

            // 计算预计剩余时间
            if ("processing".equals(task.get("status")) && task.get("processedCount") != null && ((Number) task.get("processedCount")).intValue() > 0) {
                if (task.get("startTime") != null && task.get("totalCount") != null) {
                    Object startTimeObj = task.get("startTime");
                    long startTimeMillis = startTimeObj instanceof java.time.LocalDateTime ?
                        ((java.time.LocalDateTime) startTimeObj).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() :
                        System.currentTimeMillis();
                    long elapsed = System.currentTimeMillis() - startTimeMillis;
                    int remaining = ((Number) task.get("totalCount")).intValue() - ((Number) task.get("processedCount")).intValue();
                    if (remaining > 0 && ((Number) task.get("processedCount")).intValue() > 0) {
                        long estimatedTime = (elapsed / ((Number) task.get("processedCount")).intValue()) * remaining / 1000;
                        result.put("estimatedTime", estimatedTime);
                    }
                }
            }

            return R.ok(result);
        } catch (Exception e) {
            log.error("查询删除进度失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-取消异步删除任务
     * 只能取消pending状态的任务
     *
     * @param taskId 任务ID
     * @return 操作结果
     */
    @PostMapping("/delete/cancel")
    public R<?> cancelDeleteTask(@RequestParam String taskId) {
        try {
            boolean success = operationService.cancelDeleteTask(taskId);
            if (success) {
                return R.ok("任务已取消");
            } else {
                return R.fail("任务无法取消（可能已在执行中或已完成）");
            }
        } catch (Exception e) {
            log.error("取消删除任务失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-一键清空回收站
     * 普通用户：清空自己的回收站
     * 管理员：清空所有用户的回收站
     */
    @DeleteMapping("/recycle/empty")
    public R<?>  emptyRecycle() {
        try {
            String userId = LoginHelper.getUserIdStr();
            // ✅ 20261005-陈伟华：管理员判定由「userId==1 硬编码」改为统一 LoginHelper.isAdmin()
            //（与前端 superadmin/admin 角色判断同源，避免依赖特定用户ID）
            boolean isAdmin = LoginHelper.isAdmin();
            int deletedCount = operationService.emptyRecycle(userId, isAdmin);
            log.info("[EmptyRecycle] 用户 {} 清空回收站，删除 {} 条记录", userId, deletedCount);
            return R.ok(deletedCount);
        } catch (Exception e) {
            log.error("清空回收站失败", e);
            return R.fail("清空失败: " + e.getMessage());
        }
    }

    @PostMapping("/move")
    public R<?>  moveFile(@RequestParam Long fileId, @RequestParam(required = false) Long targetParentId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            operationService.moveFile(fileId, targetParentId, userId);
            // ✅ 20261005-陈伟华：P1 审计日志——移动落 MOVE 日志（旁路，失败不阻塞）
            safeLog("移动文件", () -> logService.addLog(fileId, LOG_TYPE_MOVE, userId, userName,
                    LoginHelper.getIpaddr(), LoginHelper.getDeviceType(), "移动文件"
                    + (targetParentId != null ? "至目录 " + targetParentId : "至根目录")));
            return R.ok(true);
        } catch (Exception e) {
            log.error("移动文件失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 20261115-chenweihua：P3-10 批量移动。
     * 前端原先 Promise.all 逐个调 /move，部分失败无法整体回滚；
     * 收口为单端点单事务，去重/判空/上限校验在应用层，任一失败整体回滚。
     */
    @PostMapping("/move/batch")
    public R<?>  batchMoveFiles(@RequestBody BatchMoveRequest request) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            Long targetParentId = request.getTargetParentId();
            operationService.batchMove(request.getFileIds(), targetParentId, userId);
            // 审计日志逐文件落 MOVE（与 /move 同口径，旁路失败不阻塞）；去重避免重复日志
            request.getFileIds().stream().filter(Objects::nonNull).distinct().forEach(fileId ->
                    safeLog("批量移动文件", () -> logService.addLog(fileId, LOG_TYPE_MOVE, userId, userName,
                            LoginHelper.getIpaddr(), LoginHelper.getDeviceType(), "批量移动文件"
                            + (targetParentId != null ? "至目录 " + targetParentId : "至根目录"))));
            return R.ok(true);
        } catch (Exception e) {
            log.error("批量移动文件失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    @PostMapping("/rename")
    public R<?>  renameFile(@RequestParam Long fileId, @RequestParam String newName) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            operationService.renameFile(fileId, newName, userId);
            // ✅ 20261005-陈伟华：P1 审计日志——重命名落 EDIT 日志（旁路，失败不阻塞）
            safeLog("重命名", () -> logService.addLog(fileId, LOG_TYPE_EDIT, userId, userName,
                    LoginHelper.getIpaddr(), LoginHelper.getDeviceType(), "重命名为：" + newName));
            return R.ok(true);
        } catch (Exception e) {
            log.error("重命名失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 20261109-chenweihua-复制文件（另存一份独立副本）。
     *
     * <p>供流程步骤配置「在线文档→选择模板」使用：模板必须是原文件的<b>独立副本</b>，
     * 这样原文件以后在文件管理里被删除，模板仍然可用；流程侧保存返回的新 fileId。</p>
     *
     * <p>权限口径：复制自己<b>有权下载</b>的文件即可（公开文件 / owner / 授了 read 或 down 权限 /
     * 有效分享），<b>不要求</b>调用者是原文件 owner（模板场景下用户可能选自己共享目录里的文件）；
     * 但必须校验文件存在、不是文件夹、物理文件可读。</p>
     *
     * @param fileId   源文件ID
     * @param parentId 副本所在父目录ID（可空 = 根目录）
     * @return 新建副本的文件ID
     */
    @PostMapping("/copy")
    public R<?>  copyFile(@RequestParam Long fileId,
                          @RequestParam(required = false) Long parentId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            var fileOpt = fileManagerRepository.findById(fileId);
            if (fileOpt.isEmpty()) {
                return R.fail("文件不存在");
            }
            var file = fileOpt.get();
            // 20261109-chenweihua：目录有两种历史取值 —— 现在存 'folder'，旧系统遗留数据存 'dir'，
            // 只认一种的话另一种目录会被当成普通文件复制出去
            String fileType = file.getFileType();
            if ("folder".equals(fileType) || "dir".equals(fileType)) {
                return R.fail("文件夹不支持复制");
            }
            // 20261109-chenweihua：回收站里 / 逻辑删除的文件不允许复制。
            // 物理文件可能还留在磁盘上（回收站只是标记），复制出去等于绕过"删除"语义把内容复活。
            if ("1".equals(String.valueOf(file.getRecycleFlag()))
                    || "1".equals(String.valueOf(file.getDelFlag()))) {
                return R.fail("文件已删除，无法复制");
            }
            // 20261109-chenweihua：访问权校验——公开文件 / 有下载权，四者任一即放行。
            //
            // 【为什么不再单独判断 findFileAuths 里"指向我"的记录】：
            // 那一段只看 auth_obj_id 命中我，不看 read/down/owner 授权位，
            // 等于"被授了权但一个权限位都没给"的记录也能复制文件 —— 越权。
            // canDownload() 内部口径已经完整且更严：
            //   ① owner（fe_file_manager.create_by = 我）
            //   ② user 授权且 read/down 位为 1，或 owner 授权位为 1
            //   ③ 未删除未过期的有效分享（public 直接放行 / specific 命中我）
            // 复制本质等价于"把文件内容拿走一份"，用下载口径判定是恰当的。
            boolean isPublic = "1".equals(String.valueOf(file.getIsPublic()));
            if (!isPublic && !authShareService.canDownload(fileId, userId)) {
                return R.fail("无权复制该文件");
            }
            Long newFileId = operationService.copyFile(fileId, parentId, userId, userName);
            // ✅ 审计日志——复制落 MOVE 日志（旁路，失败不阻塞）
            safeLog("复制文件", () -> logService.addLog(newFileId, LOG_TYPE_MOVE, userId, userName,
                    LoginHelper.getIpaddr(), LoginHelper.getDeviceType(), "复制文件：" + file.getFileName()));
            return R.ok(newFileId);
        } catch (Exception e) {
            log.error("复制文件失败: fileId={}", fileId, e);
            return R.fail("复制失败: " + e.getMessage());
        }
    }

    // ==================== 文件下载 ====================

    /**
     * ✅ 20261005-陈伟华-P1：列表图片缩略图端点（P1-3 缩略图 + P1-4 防盗链预留访问控制）
     * 仅服务 fe_file_manager.fileType 为图片的记录；生成/复用预览服务缩略图后流式返回；
     * 访问控制与下载一致（canDownload），防止遍历 fileId 拉取他人图片缩略图。
     * 与 FeFileQueryService 附加的 thumbHref（/fe/file-manager/thumbnail/{fileId}）对应。
     */
    @GetMapping("/thumbnail/{fileId}")
    public void thumbnail(@PathVariable Long fileId, HttpServletResponse response) {
        var fileOpt = fileManagerRepository.findById(fileId);
        if (fileOpt.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        var file = fileOpt.get();
        String suffix = file.getFileSuffix();
        if (suffix == null || !isImageSuffix(suffix)) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        // 与下载一致的最小权限校验：非归属/授权用户无权拉取缩略图
        String userId = LoginHelper.getUserIdStr();
        if (!authShareService.canDownload(fileId, userId)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String thumbPath = previewService.getThumbnailPath(fileId);
        if (thumbPath == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        try {
            java.io.File thumbFile = new java.io.File(thumbPath);
            if (!thumbFile.exists()) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            response.setContentType("image/jpeg");
            response.setHeader("Cache-Control", "public, max-age=3600");
            response.setHeader("Content-Length", String.valueOf(thumbFile.length()));
            try (InputStream is = Files.newInputStream(thumbFile.toPath());
                 OutputStream os = response.getOutputStream()) {
                byte[] buffer = new byte[8192];
                int n;
                while ((n = is.read(buffer)) != -1) {
                    os.write(buffer, 0, n);
                }
                os.flush();
            }
        } catch (Exception e) {
            log.error("缩略图输出失败: fileId={}", fileId, e);
        }
    }

    /** 20261005-陈伟华-P1：判断后缀是否为图片（与 FeFileQueryService.isImageSuffix 清单一致） */
    private static boolean isImageSuffix(String suffix) {
        if (suffix == null) {
            return false;
        }
        return switch (suffix.toLowerCase()) {
            case "jpg", "jpeg", "png", "gif", "bmp", "webp", "svg" -> true;
            default -> false;
        };
    }

    @GetMapping("/download/byId/{fileId}")
    public void downloadFileById(@PathVariable Long fileId,
                                 HttpServletRequest request,
                                 HttpServletResponse response) {
        var fileOpt = fileManagerRepository.findById(fileId);
        if (fileOpt.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        // ✅ 20261005-chenweihua：P0-3 越权修复——下载前校验归属/授权/有效分享，
        // 防止任意登录用户通过 fileId 越权下载他人文件（原实现仅校验文件存在）。
        String userId = LoginHelper.getUserIdStr();
        if (!authShareService.canDownload(fileId, userId)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        var file = fileOpt.get();
        String physicalPath = fileStorage.resolvePhysicalPath(
            file.getFilePath(), file.getFileHref());
        if (physicalPath == null || !fileStorage.exists(physicalPath)) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        // ✅ 20261005-陈伟华：HTTP Range 支持（断点续传 / 多线程分段下载，企业级大文件下载基础能力）
        long fileLen = fileStorage.size(physicalPath);
        long start = 0;
        long end = fileLen - 1;
        boolean partial = false;
        String rangeHeader = request.getHeader("Range");
        if (rangeHeader != null && rangeHeader.startsWith("bytes=") && fileLen > 0) {
            String range = rangeHeader.substring(6).trim();
            int dash = range.indexOf('-');
            if (dash >= 0) {
                try {
                    if (dash > 0) {
                        start = Long.parseLong(range.substring(0, dash));
                        if (dash + 1 < range.length()) {
                            end = Long.parseLong(range.substring(dash + 1));
                        }
                    } else if (range.length() > dash + 1) {
                        // 后缀区间：bytes=-N 表示最后 N 字节
                        long suffix = Long.parseLong(range.substring(dash + 1));
                        start = Math.max(fileLen - suffix, 0);
                    }
                    if (start >= fileLen || start > end) {
                        response.setStatus(HttpServletResponse.SC_REQUESTED_RANGE_NOT_SATISFIABLE); // 416
                        response.setHeader("Content-Range", "bytes */" + fileLen);
                        return;
                    }
                    end = Math.min(end, fileLen - 1);
                    partial = true;
                } catch (NumberFormatException ignored) {
                    // 非法 Range 头：忽略并按整文件下载
                }
            }
        }
        long length = end - start + 1;
        response.setHeader("Accept-Ranges", "bytes");
        if (partial) {
            response.setStatus(HttpServletResponse.SC_PARTIAL_CONTENT); // 206
            response.setHeader("Content-Range", "bytes " + start + "-" + end + "/" + fileLen);
        } else {
            response.setStatus(HttpServletResponse.SC_OK);
        }
        try {
            // 导出文件名优先取原始文件名，保证中文名/扩展名正确展示
            String exportName = file.getFileName();
            if (exportName == null || exportName.isEmpty()) {
                exportName = new File(physicalPath).getName();
            }
            response.setContentType("application/octet-stream");
            response.setHeader("Content-Disposition", "attachment;filename*=utf-8''"
                + java.net.URLEncoder.encode(exportName, "UTF-8"));
            response.setHeader("Content-Length", String.valueOf(length));
            try (InputStream is = fileStorage.open(physicalPath);
                 OutputStream os = response.getOutputStream()) {
                if (start > 0 && is.skip(start) < start) {
                    // 文件偏移无法跳过（文件被截断），按缺数据处理
                    return;
                }
                long remaining = length;
                byte[] buffer = new byte[8192];
                while (remaining > 0) {
                    int bytesRead = is.read(buffer, 0, (int) Math.min(buffer.length, remaining));
                    if (bytesRead == -1) {
                        break;
                    }
                    os.write(buffer, 0, bytesRead);
                    remaining -= bytesRead;
                }
                os.flush();
            }
        } catch (Exception e) {
            log.error("文件下载失败: fileId={}", fileId, e);
        }
    }

    @GetMapping("/download/{yearMonth}/{fileName}")
    public void downloadFile(@PathVariable String yearMonth,
                             @PathVariable String fileName,
                             HttpServletRequest request,
                             HttpServletResponse response) {
        try {
            // 安全加固（Semgrep CUSTOM_INJECTION-2）：路径片段白名单校验 + 归一化根内校验，
            // 阻断 ../、绝对路径越权下载（支持 filemanager/2026-06/xxx.png 格式）。
            SecurityPathUtils.validateSegment(yearMonth, "yearMonth");
            SecurityPathUtils.validateSegment(fileName, "fileName");
            String relativePath = FileStorage.MODULE_FILEMANAGER + "/" + yearMonth + "/" + fileName;
            String filePath = SecurityPathUtils.resolveWithinRoot(fileStorage.basePath(), relativePath);
            if (!fileStorage.exists(filePath)) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                return;
            }

            // ✅ R2-C 审计 C-27：路径式下载对「已登记到文件库」的文件补归属/授权校验；
            // 未登记记录（静态资源/历史外链）维持原放行，避免误伤公开附件。
            String userId = LoginHelper.getUserIdStr();
            for (String candidate : new String[] {
                    "/" + FileStorage.MODULE_FILEMANAGER + "/" + yearMonth + "/" + fileName,
                    FileStorage.MODULE_FILEMANAGER + "/" + yearMonth + "/" + fileName }) {
                var matched = fileManagerRepository.selectByFileHref(candidate);
                if (matched.isPresent() && !authShareService.canDownload(matched.get().getId(), userId)) {
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    return;
                }
            }

            // 20261115-chenweihua：P1-14 路径式下载补 HTTP Range（断点续传/分段下载），与 byId 端点同口径。
            long fileLen = fileStorage.size(filePath);
            long start = 0;
            long end = fileLen - 1;
            boolean partial = false;
            String rangeHeader = request.getHeader("Range");
            if (rangeHeader != null && rangeHeader.startsWith("bytes=") && fileLen > 0) {
                String range = rangeHeader.substring(6).trim();
                int dash = range.indexOf('-');
                if (dash >= 0) {
                    try {
                        if (dash > 0) {
                            start = Long.parseLong(range.substring(0, dash));
                            if (dash + 1 < range.length()) {
                                end = Long.parseLong(range.substring(dash + 1));
                            }
                        } else if (range.length() > dash + 1) {
                            long suffix = Long.parseLong(range.substring(dash + 1));
                            start = Math.max(fileLen - suffix, 0);
                        }
                        if (start >= fileLen || start > end) {
                            response.setStatus(HttpServletResponse.SC_REQUESTED_RANGE_NOT_SATISFIABLE);
                            response.setHeader("Content-Range", "bytes */" + fileLen);
                            return;
                        }
                        end = Math.min(end, fileLen - 1);
                        partial = true;
                    } catch (NumberFormatException ignored) {
                        // 非法 Range 头：忽略并按整文件下载
                    }
                }
            }

            response.setContentType("application/octet-stream");
            response.setHeader("Content-Disposition", "attachment;filename*=utf-8''" + java.net.URLEncoder.encode(fileName, "UTF-8"));
            response.setHeader("Accept-Ranges", "bytes");
            long contentLen = end - start + 1;
            if (partial) {
                response.setStatus(HttpServletResponse.SC_PARTIAL_CONTENT);
                response.setHeader("Content-Range", "bytes " + start + "-" + end + "/" + fileLen);
            }
            response.setHeader("Content-Length", String.valueOf(contentLen));
            try (InputStream is = fileStorage.open(filePath);
                 OutputStream os = response.getOutputStream()) {
                if (start > 0) {
                    long skipped = 0;
                    while (skipped < start) {
                        long n = is.skip(start - skipped);
                        if (n <= 0) {
                            break;
                        }
                        skipped += n;
                    }
                }
                byte[] buffer = new byte[8192];
                long remaining = contentLen;
                int bytesRead;
                while (remaining > 0 && (bytesRead = is.read(buffer, 0, (int) Math.min(buffer.length, remaining))) != -1) {
                    os.write(buffer, 0, bytesRead);
                    remaining -= bytesRead;
                }
                os.flush();
            }
        } catch (Exception e) {
            log.error("文件下载失败", e);
        }
    }

    // ==================== 文件权限 ====================

    @GetMapping("/auth")
    public R<?> getFileAuth(@RequestParam Long fileId) {
        try {
            // ✅ R2-C 审计 C-08：仅文件所有者或持有读授权的用户可查看该文件的权限列表
            String userId = LoginHelper.getUserIdStr();
            if (!authShareService.canDownload(fileId, userId)) {
                return R.fail("无权查看该文件权限");
            }
            return R.ok(authShareService.findFileAuths(fileId));
        } catch (Exception e) {
            log.error("查询文件权限失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    // ==================== 文件预览 ====================

    /**
     * 获取文件预览URL
     * @param fileId 文件ID
     * @return 预览结果，包含预览URL、类型等信息
     */
    @GetMapping("/preview")
    public R<?> getFilePreview(@RequestParam Long fileId) {
        try {
            // ✅ R2-C 审计 C-07：获取预览 URL 前校验归属/授权，杜绝按 fileId 取他人预览地址
            String userId = LoginHelper.getUserIdStr();
            if (!authShareService.canDownload(fileId, userId)) {
                return R.fail("无权预览该文件");
            }
            return R.ok(previewService.getPreviewUrl(fileId));
        } catch (Exception e) {
            log.error("获取文件预览失败", e);
            return R.fail("获取预览失败: " + e.getMessage());
        }
    }

    @GetMapping("/auth/check")
    public R<?>  checkFileAuth(@RequestParam Long fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(authShareService.checkFileAuth(fileId, userId));
        } catch (Exception e) {
            log.error("检查权限失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20261115-chenweihua：P1-09 批量查询当前用户在多个文件上的权限位。
     * 列表页一次取回整页文件权限，消除逐文件 fileAuth 的 N+1 请求（规范 §3.1）。
     */
    @PostMapping("/auth/check/batch")
    public R<?> checkFileAuthBatch(@RequestBody java.util.List<Long> fileIds) {
        try {
            String userId = LoginHelper.getUserIdStr();
            // 分页带上限，禁止无界批量（规范 §3.1）
            if (fileIds != null && fileIds.size() > 500) {
                return R.fail("单次批量权限查询不能超过 500 个文件");
            }
            return R.ok(authShareService.checkFileAuthBatch(fileIds, userId));
        } catch (Exception e) {
            log.error("批量检查权限失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @PostMapping("/auth/grant")
    public R<?>  grantFileAuth(@RequestParam Long fileId,
                                     @RequestBody List<FeFileAuthGrantDTO> grants) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            authShareService.grantFileAuth(fileId, grants, userId);
            // ✅ 20261005-陈伟华：P1 审计日志——授权变更落 UPDATE_PERMISSION 日志（旁路，失败不阻塞）
            safeLog("授权变更", () -> logService.addLog(fileId, LOG_TYPE_UPDATE_PERMISSION, userId, userName,
                    LoginHelper.getIpaddr(), LoginHelper.getDeviceType(),
                    "更新权限，授权对象数：" + (grants == null ? 0 : grants.size())));
            return R.ok(true);
        } catch (Exception e) {
            log.error("授权失败", e);
            return R.fail("授权失败: " + e.getMessage());
        }
    }

    // ==================== 文件分享 ====================

    @PostMapping("/share/create")
    public R<?>  createShare(@RequestBody FeFileShareDTO dto) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            // 20261111-chenweihua：内部分享要给接收人发通知，通知文案里的分享人姓名一并传入
            String shareCode = authShareService.createShare(dto, userId, userName);
            // ✅ 20261005-陈伟华：P1 审计日志——创建分享落 UPDATE_PERMISSION 日志（旁路，失败不阻塞）
            // 分享支持单文件(fileId)与多文件(fileIds)两种入参，均尝试记录
            if (shareCode != null) {
                if (dto.getFileId() != null) {
                    safeLog("创建分享", () -> logService.addLog(dto.getFileId(), LOG_TYPE_UPDATE_PERMISSION, userId, userName,
                            LoginHelper.getIpaddr(), LoginHelper.getDeviceType(), "创建分享：" + shareCode));
                } else if (dto.getFileIds() != null) {
                    safeLog("创建分享", () -> logService.batchAddLog(dto.getFileIds(), LOG_TYPE_UPDATE_PERMISSION, userId, userName,
                            LoginHelper.getIpaddr(), LoginHelper.getDeviceType(), "创建分享：" + shareCode));
                }
            }
            return R.ok(shareCode);
        } catch (Exception e) {
            log.error("创建分享失败", e);
            return R.fail("创建失败: " + e.getMessage());
        }
    }

    @GetMapping("/share/get")
    public R<?> getShare(@RequestParam String shareCode,
                         @RequestParam(required = false) String password) {
        try {
            FeFileManagerSharePO share = authShareService.findShareByCode(shareCode);
            if (share == null) {
                return R.fail("分享不存在或已过期");
            }
            // 20261005-chenweihua-P0-7：口令已改为 BCrypt 哈希存储，校验用 matches 而非明文 equals；
            //   空口令（未设密码）直接放行，兼容旧数据明文与空串两种形态。
            if (share.getPassword() != null && !share.getPassword().isEmpty()) {
                boolean matched = (share.getPassword().startsWith("$2"))
                    ? cn.hutool.crypto.digest.BCrypt.checkpw(
                            password == null ? "" : password, share.getPassword())
                    : share.getPassword().equals(password);
                if (!matched) {
                    return R.fail("密码错误");
                }
            }
            List<Map<String, Object>> files = authShareService.findShareFiles(shareCode);
            Map<String, Object> result = new HashMap<>();
            // 20261019-安全整改：隐藏口令，与 FileShareController#getShare 同因同解。
            // 调用方已自行传入 password 并通过比对，响应回显没有任何用途，
            // 却会把哈希（BCrypt）或兼容旧数据的明文口令带进浏览器历史、代理日志与埋点。
            share.setPassword(null);
            result.put("share", share);
            result.put("files", files);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取分享失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/share/my")
    public R<?>  getMyShareList(
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(authShareService.findMyShareList(userId, pageNo, pageSize));
        } catch (Exception e) {
            log.error("查询我的分享失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/share/toMe")
    public R<?>  getToMeShareList(
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(authShareService.findToMeShareList(userId, pageNo, pageSize));
        } catch (Exception e) {
            log.error("查询发给我的分享失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @PostMapping("/share/read")
    public R<?>  markShareRead(@RequestParam Long shareId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            authShareService.markShareRead(shareId, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("标记已读失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    @PostMapping("/share/delete")
    public R<?>  deleteShare(@RequestParam String shareCode) {
        try {
            // ✅ R2-C 审计 C-09：传登录态，Service 内校验仅分享创建本人可删除
            String userId = LoginHelper.getUserIdStr();
            authShareService.deleteShare(shareCode, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("删除分享失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    // ==================== 20261111-chenweihua：外部免登录分享访问 ====================
    // 三个端点全部方法级 @SaIgnore 放行（不新增 security.excludes 前缀排除，
    // 已在 docs/WhitelistEndpoints.md 登记）。准入口径只有一份，
    // 即 FeFileAuthShareService#checkAnonShare：分享码有效 + share_type='2'（外部分享）
    // + 已过生效时间 + 提取密码正确；内部分享即使分享码被猜到也不会匿名放行。

    /**
     * 免登录打开分享链接的首屏数据。
     * <p>分享设了提取密码而访客还没输入时，返回 {@code {needPassword: true}} 而非报错，
     * 前端据此渲染密码输入框；密码错误才走失败分支。</p>
     */
    @SaIgnore
    @GetMapping("/share/anon/info")
    public R<?> anonShareInfo(@RequestParam String shareCode,
                               @RequestParam(required = false) String password) {
        try {
            return R.ok(authShareService.getAnonShareInfo(shareCode, password));
        } catch (Exception e) {
            // 免登录端点不抛 500：链接无效/未开放/密码错误统一转业务失败，
            // 前端按 msg 渲染「链接不可用」，异常栈里也不会带出内部实现细节
            log.warn("免登录分享详情失败: shareCode={}, msg={}", shareCode, e.getMessage());
            return R.fail(e.getMessage());
        }
    }

    /**
     * 免登录展开分享目录的下一层（parentId 必须落在分享范围内，否则拒绝）。
     */
    @SaIgnore
    @GetMapping("/share/anon/children")
    public R<?> anonShareChildren(@RequestParam String shareCode,
                                   @RequestParam(required = false) String password,
                                   @RequestParam Long parentId) {
        try {
            return R.ok(authShareService.listAnonShareChildren(shareCode, password, parentId));
        } catch (Exception e) {
            log.warn("免登录分享列目录失败: shareCode={}, parentId={}, msg={}", shareCode, parentId, e.getMessage());
            return R.fail(e.getMessage());
        }
    }

    /**
     * 免登录下载：分享记录开了「允许下载」且文件在分享范围内才写出字节流。
     * <p>不支持 Range——匿名链路只做整文件下载，避免为低频路径重复一份区间逻辑。
     * 校验失败时还没写出任何字节，可以正常回 403；写出中途异常则响应已提交，仅记日志。</p>
     */
    @SaIgnore
    @GetMapping("/share/anon/download")
    public void anonShareDownload(@RequestParam String shareCode,
                                   @RequestParam(required = false) String password,
                                   @RequestParam Long fileId,
                                   HttpServletResponse response) {
        try {
            var file = authShareService.resolveAnonDownloadFile(shareCode, password, fileId);
            String physicalPath = fileStorage.resolvePhysicalPath(file.getFilePath(), file.getFileHref());
            if (physicalPath == null || !fileStorage.exists(physicalPath)) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            // 导出文件名优先取原始文件名，缺失时回落到物理文件名
            String exportName = file.getFileName();
            if (exportName == null || exportName.isEmpty()) {
                exportName = new File(physicalPath).getName();
            }
            response.setStatus(HttpServletResponse.SC_OK);
            response.setContentType("application/octet-stream");
            response.setHeader("Content-Disposition", "attachment;filename*=utf-8''"
                + java.net.URLEncoder.encode(exportName, "UTF-8"));
            response.setHeader("Content-Length", String.valueOf(fileStorage.size(physicalPath)));
            try (InputStream is = fileStorage.open(physicalPath);
                 OutputStream os = response.getOutputStream()) {
                byte[] buffer = new byte[8192];
                int bytesRead;
                while ((bytesRead = is.read(buffer)) != -1) {
                    os.write(buffer, 0, bytesRead);
                }
                os.flush();
            }
        } catch (Exception e) {
            log.warn("免登录分享下载失败: shareCode={}, fileId={}, msg={}", shareCode, fileId, e.getMessage());
            if (!response.isCommitted()) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            }
        }
    }

    // ==================== 常用文件/收藏/最近访问 ====================

    @GetMapping("/recent")
    public R<?>  getRecentAccessList(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(queryService.findRecentFiles(userId, pageNo, pageSize));
        } catch (Exception e) {
            log.error("获取最近访问列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @PostMapping("/recent/access")
    public R<?>  recordRecentAccess(@RequestParam Long fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            queryService.recordRecentAccess(userId, fileId);
            return R.ok();
        } catch (Exception e) {
            log.error("记录最近访问失败", e);
            return R.fail("记录失败: " + e.getMessage());
        }
    }

    // ==================== 20260603 文件浏览次数统计 ====================

    /**
     * 20260603-增加文件浏览次数
     */
    @PostMapping("/browse/increment")
    public R<?>  incrementBrowseCount(@RequestParam Long fileId) {
        try {
            fileManagerRepository.incrementBrowseCount(fileId);
            return R.ok();
        } catch (Exception e) {
            log.error("增加浏览次数失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取文件浏览次数
     */
    @GetMapping("/browse/count")
    public R<?>  getBrowseCount(@RequestParam Long fileId) {
        try {
            Integer count = fileManagerRepository.getBrowseCount(fileId);
            return R.ok(count != null ? count : 0);
        } catch (Exception e) {
            log.error("获取浏览次数失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取热门文件列表（按浏览次数排序）
     */
    @GetMapping("/browse/hot")
    public R<?>  getHotFiles(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        try {
            int offset = (pageNo - 1) * pageSize;
            List<Map<String, Object>> list = fileManagerRepository.getHotFiles(offset, pageSize);
            return R.ok(list);
        } catch (Exception e) {
            log.error("获取热门文件失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-重置文件浏览次数
     */
    @PostMapping("/browse/reset")
    public R<?>  resetBrowseCount(@RequestParam Long fileId) {
        try {
            fileManagerRepository.resetBrowseCount(fileId);
            return R.ok();
        } catch (Exception e) {
            log.error("重置浏览次数失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    @GetMapping("/common-use")
    public R<?>  getCommonUseFiles(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(userRecordService.findCommonUseFiles(userId, pageNo, pageSize));
        } catch (Exception e) {
            log.error("获取常用文件失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    // ✅ 20260604-已对齐：添加常用文件移除接口
    @PostMapping("/common-use/remove")
    public R<?>  removeFromCommonUse(@RequestParam Long fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            userRecordService.removeFromCommonUse(userId, fileId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("从常用文件移除失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    @PostMapping("/common-use/batch-remove")
    public R<?>  batchRemoveFromCommonUse(@RequestBody List<Long> fileIds) {
        try {
            String userId = LoginHelper.getUserIdStr();
            userRecordService.batchRemoveFromCommonUse(userId, fileIds);
            return R.ok(true);
        } catch (Exception e) {
            log.error("批量从常用文件移除失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    @PostMapping("/common-use/add")
    public R<?>  addToCommonUse(@RequestParam Long fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            userRecordService.addToCommonUse(userId, fileId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("添加到常用文件失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    @GetMapping("/common-use/check")
    public R<?>  checkCommonUse(@RequestParam Long fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(userRecordService.isCommonUse(userId, fileId));
        } catch (Exception e) {
            log.error("检查常用文件状态失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    // ✅ 20260604-已对齐：添加获取收藏文件ID列表接口
    @GetMapping("/favorite/ids")
    public R<?>  getFavoriteIds() {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(userRecordService.findFavoriteFileIds(userId));
        } catch (Exception e) {
            log.error("获取收藏文件ID列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/favorite")
    public R<?>  getFavoriteList(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(userRecordService.findFavoriteFiles(userId, pageNo, pageSize));
        } catch (Exception e) {
            log.error("获取收藏列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @PostMapping("/favorite/add")
    public R<?>  addToFavorite(@RequestParam Long fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            userRecordService.addToFavorite(userId, fileId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("添加收藏失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    @PostMapping("/favorite/remove")
    public R<?>  removeFromFavorite(@RequestParam Long fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            userRecordService.removeFromFavorite(userId, fileId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("取消收藏失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    @GetMapping("/favorite/check")
    public R<?>  checkFavorite(@RequestParam Long fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(userRecordService.isFavorite(userId, fileId));
        } catch (Exception e) {
            log.error("检查收藏状态失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    // ==================== 工具方法 ====================

    /** 20261018-chenweihua-安全整改（L-4）：收敛到公共实现，原私有副本会返回带路径分隔符的「后缀」 */
    private String extractSuffix(String filename) {
        return FileSecurityValidator.extractSuffix(filename);
    }

    private String guessFileType(String suffix) {
        return switch (suffix.toLowerCase()) {
            case "folder" -> "folder";
            case "jpg", "jpeg", "png", "gif", "bmp", "webp", "svg" -> "image";
            case "mp4", "avi", "mov", "wmv", "flv", "mkv", "webm" -> "video";
            case "mp3", "wav", "flac", "aac", "ogg", "wma" -> "audio";
            case "pdf" -> "pdf";
            case "doc", "docx" -> "word";
            case "xls", "xlsx" -> "excel";
            case "ppt", "pptx" -> "ppt";
            case "txt", "md", "json", "xml", "yaml", "yml" -> "text";
            case "zip", "rar", "7z", "tar", "gz" -> "zip";
            default -> "other";
        };
    }

    // ==================== ✅ 20260604-已对齐：文件日志管理 ====================

    /**
     * ✅ 20260604-已对齐：获取文件夹及子文件日志（支持根目录）
     * 当 fileId 为空时查询根目录日志
     *
     * @param fileId   文件夹ID（可选，为空时查询根目录）
     * @param type     日志类型（可选：1-访问 2-下载 3-创建 4-编辑 5-更新权限 6-移动 7-删除）
     * @param pageNo   页码，默认1
     * @param pageSize 每页条数，默认20
     */
    @GetMapping("/log/folder")
    public R<?> getFolderLog(
            @RequestParam(required = false) Long fileId,
            @RequestParam(required = false) Integer type,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result;
            if (fileId == null) {
                // ✅ 20260604-已对齐：查询根目录日志
                result = logService.getFolderLogsPage(null, type, userId, pageNo, pageSize);
            } else {
                result = logService.getFolderLogsPage(fileId, type, userId, pageNo, pageSize);
            }
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取文件夹日志失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-已对齐：获取单个文件日志
     *
     * @param fileId   文件ID
     * @param type     日志类型（可选）
     * @param pageNo   页码，默认1
     * @param pageSize 每页条数，默认20
     */
    @GetMapping("/log/file")
    public R<?> getFileLog(
            @RequestParam Long fileId,
            @RequestParam(required = false) Integer type,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = logService.getLogsPage(fileId, type, pageNo, pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取文件日志失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-已对齐：分页查询日志
     *
     * @param fileId   文件ID（可选）
     * @param logType  日志类型（可选）
     * @param pageNo   页码
     * @param pageSize 每页条数
     */
    @GetMapping("/log/page")
    public R<?> getLogsPage(
            @RequestParam(required = false) Long fileId,
            @RequestParam(required = false) Integer logType,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            if (fileId != null) {
                Map<String, Object> result = logService.getLogsPage(fileId, logType, pageNo, pageSize);
                return R.ok(result);
            } else {
                // ✅ 20260604-已对齐：根目录日志分页查询
                Map<String, Object> result = logService.getRootLogsPage(logType, userId, pageNo, pageSize);
                return R.ok(result);
            }
        } catch (Exception e) {
            log.error("分页查询日志失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-已对齐：获取日志统计信息
     *
     * @param fileId    文件ID（可选）
     * @param startTime 开始时间（可选）
     * @param endTime   结束时间（可选）
     */
    @GetMapping("/log/statistics")
    public R<?> getLogStatistics(
            @RequestParam(required = false) Long fileId,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime) {
        try {
            java.time.LocalDateTime start = startTime != null ?
                    java.time.LocalDateTime.parse(startTime, java.time.format.DateTimeFormatter.ISO_LOCAL_DATE_TIME) : null;
            java.time.LocalDateTime end = endTime != null ?
                    java.time.LocalDateTime.parse(endTime, java.time.format.DateTimeFormatter.ISO_LOCAL_DATE_TIME) : null;

            Map<String, Object> stats;
            if (fileId != null) {
                stats = logService.getLogStatistics(fileId, start, end);
            } else {
                stats = logService.getRootLogStatistics(start, end);
            }
            return R.ok(stats);
        } catch (Exception e) {
            log.error("获取日志统计失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-已对齐：获取热门文件（按访问量排序）
     *
     * @param limit     返回数量，默认10
     * @param startTime 开始时间（可选）
     * @param endTime   结束时间（可选）
     */
    @GetMapping("/log/hot-files")
    public R<?> getHotFiles(
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime) {
        try {
            java.time.LocalDateTime start = startTime != null ?
                    java.time.LocalDateTime.parse(startTime, java.time.format.DateTimeFormatter.ISO_LOCAL_DATE_TIME) : null;
            java.time.LocalDateTime end = endTime != null ?
                    java.time.LocalDateTime.parse(endTime, java.time.format.DateTimeFormatter.ISO_LOCAL_DATE_TIME) : null;

            List<?> hotFiles = logService.getHotFiles(limit, start, end);
            return R.ok(hotFiles);
        } catch (Exception e) {
            log.error("获取热门文件失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-已对齐：检查日志读取权限
     *
     * @param fileId 文件ID
     */
    @GetMapping("/log/permission")
    public R<?> checkLogPermission(@RequestParam Long fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            boolean hasPermission = logService.checkLogPermission(fileId, userId);
            return R.ok(hasPermission);
        } catch (Exception e) {
            log.error("检查日志权限失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-已对齐：获取日志类型列表
     */
    @GetMapping("/log/types")
    public R<?> getLogTypes() {
        try {
            Map<Integer, String> types = logService.getLogTypesMap();
            return R.ok(types);
        } catch (Exception e) {
            log.error("获取日志类型失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-已对齐：添加文件操作日志
     *
     * @param data 包含 fileId, logType, description, ip, device
     */
    @PostMapping("/log/add")
    public R<?> addFileLog(@RequestBody Map<String, Object> data) {
        try {
            Long fileId = Long.valueOf(data.get("fileId").toString());
            Integer logType = Integer.valueOf(data.get("logType").toString());
            String description = data.get("description") != null ? data.get("description").toString() : null;
            String ip = data.get("ip") != null ? data.get("ip").toString() : null;
            String device = data.get("device") != null ? data.get("device").toString() : null;

            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();

            Long logId = logService.addLog(fileId, logType, userId, userName, ip, device, description);
            return R.ok(logId);
        } catch (Exception e) {
            log.error("添加日志失败", e);
            return R.fail("添加失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-已对齐：标记日志已读
     *
     * @param logId 日志ID
     */
    @PostMapping("/log/mark-read")
    public R<?> markLogAsRead(@RequestParam Long logId) {
        try {
            logService.markLogAsRead(logId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("标记日志已读失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-已对齐：批量标记日志已读
     */
    @PostMapping("/log/batch-mark-read")
    public R<?> batchMarkLogAsRead(@RequestBody Map<String, Object> data) {
        try {
            @SuppressWarnings("unchecked")
            List<Long> logIds = (List<Long>) data.get("logIds");
            logService.batchMarkLogAsRead(logIds);
            return R.ok(true);
        } catch (Exception e) {
            log.error("批量标记日志已读失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-已对齐：获取文件完整显示路径
     *
     * @param fileId 文件ID
     */
    @GetMapping("/log/file-path")
    public R<?> getFileShowNameUrl(@RequestParam Long fileId) {
        try {
            String path = logService.getFileShowNameUrl(fileId);
            return R.ok(path);
        } catch (Exception e) {
            log.error("获取文件路径失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

/**
      * ✅ 20260910-扫描物理文件存在状态
      * 扫描所有文件的物理存在状态并更新数据库标记
      * ✅ 20261005-chenweihua：P1-1 越权修复——全库物理扫描属高风险管理操作，
      * 仅超管/租户管理员可触发（与前端 isAdmin 按钮展示口径一致），防止普通登录用户扫描全库。
      */
     @PostMapping("/scan-physical-files")
     public R<?> scanPhysicalFiles() {
         // ✅ 20261005-chenweihua：P1-1 管理权限校验（Sa-Token 注解体系未覆盖此接口，
         // 用 LoginHelper 管理员判定与前端角色口径保持一致）
         if (!LoginHelper.isAdmin() && !LoginHelper.isTenantAdmin()) {
             log.warn("[ScanPhysicalFiles] 越权尝试被拒绝: 非管理员触发全库扫描");
             return R.fail("无权限执行物理文件扫描（仅管理员可用）");
         }
         try {
             String userId = LoginHelper.getUserIdStr();
             String userName = LoginHelper.getUsername();
             
             // 防止 userName 为 null
             if (userName == null) {
                 userName = "system";
             }
             
             log.info("开始扫描物理文件，操作者: userId={}, userName={}", userId, userName);
             
             // 调用扫描服务
             Map<String, Object> result = enhancedService.scanPhysicalFiles(userId, userName);
             
             log.info("物理文件扫描完成: {}", result);
             return R.ok(result);
         } catch (Exception e) {
             log.error("扫描物理文件失败", e);
             return R.fail("扫描失败: " + e.getMessage());
         }
     }
 }
