package org.flowengine.filemanager.web.admin;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.dto.FeFileAuthGrantDTO;
import org.flowengine.filemanager.application.filemanager.dto.FeFileShareDTO;
import org.flowengine.filemanager.application.filemanager.service.FeFileAuthShareService;
import org.flowengine.filemanager.application.filemanager.service.FeFileOperationService;
import org.flowengine.filemanager.application.filemanager.service.FeFileQueryService;
import org.flowengine.filemanager.application.filemanager.service.FeLibraryService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;

/**
 * 20260407-文件管理兼容Controller
 * 
 * 兼容j前端API路径：/admin/file_manager/*
 * 
 * 将旧API映射到新的Service层：
 * - FeFileQueryService     : 文件查询服务
 * - FeFileOperationService : 文件操作服务
 * - FeFileAuthShareService : 权限与分享服务
 * - FeLibraryService       : 文库管理服务
 */
@Slf4j
@RestController
@RequestMapping("/admin/file_manager")
public class AdminFileManagerController {

    private final FeFileQueryService queryService;
    private final FeFileOperationService operationService;
    private final FeFileAuthShareService authShareService;
    private final FeLibraryService libraryService;

    public AdminFileManagerController(FeFileQueryService queryService,
                                    FeFileOperationService operationService,
                                    FeFileAuthShareService authShareService,
                                    FeLibraryService libraryService) {
        this.queryService = queryService;
        this.operationService = operationService;
        this.authShareService = authShareService;
        this.libraryService = libraryService;
    }

    // ==================== 文件查询 ====================

    /**
     * 获取根目录文件信息
     * GET /admin/file_manager/
     */
    @GetMapping("/")
    public R<?> getRoot() {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = new HashMap<>();
            
            // 获取根目录文件列表
            List<Map<String, Object>> rootFiles = queryService.findRootFiles(userId, "0");
            result.put("fileDatas", rootFiles);
            result.put("rootPath", "/");
            
            // ✅ 20260902-修复：authRel 由硬编码 true 改为真实权限判断。
            // 根目录为页面级权限，管理员拥有全部权限；普通用户默认只读（新建/删除等需要单独授权）。
            result.put("authRel", buildRootAuthRel(LoginHelper.isAdmin()));
            
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取根目录失败", e);
            return R.fail("获取根目录失败: " + e.getMessage());
        }
    }

    /**
     * 根据ID获取文件夹/文件信息
     * GET /admin/file_manager/getFileInfoById
     */
    @GetMapping("/getFileInfoById")
    public R<?> getFileInfoById(@RequestParam String fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = new HashMap<>();
            
            Long id = Long.parseLong(fileId);
            List<Map<String, Object>> files = queryService.findChildFiles(id, userId, "0");
            result.put("fileDatas", files);
            
            // ✅ 20260902-修复：authRel 由硬编码 true 改为查真实文件权限。
            // 优先查当前用户在该文件夹上的授权；无记录时管理员默认全权限，否则只读。
            result.put("authRel", buildFileAuthRel(id, userId));
            
            // 获取父路径
            Map<String, Object> detail = queryService.findById(id);
            if (detail != null) {
                result.put("allParents", detail.get("parents") != null ? detail.get("parents") : new ArrayList<>());
            }
            
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取文件信息失败", e);
            return R.fail("获取文件信息失败: " + e.getMessage());
        }
    }

    /**
     * 文件重命名
     * POST /admin/file_manager/rename
     */
    @PostMapping("/rename")
    public R<?>  rename(@RequestParam String fileId, @RequestParam String newName) {
        try {
            String userId = LoginHelper.getUserIdStr();
            operationService.renameFile(Long.parseLong(fileId), newName, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("重命名失败", e);
            return R.fail("重命名失败: " + e.getMessage());
        }
    }

    /**
     * 创建新文件夹
     * POST /admin/file_manager/createFile
     */
    @PostMapping("/createFile")
    public R<?>  createFile(@RequestParam String name,
                                             @RequestParam(required = false) String parentId,
                                             @RequestParam(required = false) String parentPath) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            Long parentIdLong = parentId != null && !parentId.isEmpty() ? Long.parseLong(parentId) : null;
            
            Long fileId = operationService.createFolder(name, parentIdLong, userId, userName);
            
            Map<String, Object> result = new HashMap<>();
            result.put("id", fileId);
            result.put("name", name);
            return R.ok(result);
        } catch (Exception e) {
            log.error("创建文件夹失败", e);
            return R.fail("创建文件夹失败: " + e.getMessage());
        }
    }

    /**
     * 获取我分享的文件
     * GET /admin/file_manager/private/getMeShareFile
     */
    @GetMapping("/private/getMeShareFile")
    public R<?>  getMeShareFile() {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> shares = authShareService.findMyShareList(userId, 1, 100);
            
            Map<String, Object> result = new HashMap<>();
            result.put("fileDatas", shares.get("list") != null ? shares.get("list") : new ArrayList<>());
            result.put("hasUnRead", "false");
            
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取我分享的文件失败", e);
            return R.fail("获取我分享的文件失败: " + e.getMessage());
        }
    }

    /**
     * 获取分享给我的文件
     * GET /admin/file_manager/private/getToMeShare
     */
    @GetMapping("/private/getToMeShare")
    public R<?>  getToMeShare() {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> shares = authShareService.findToMeShareList(userId, 1, 100);
            
            Map<String, Object> result = new HashMap<>();
            result.put("fileDatas", shares.get("list") != null ? shares.get("list") : new ArrayList<>());
            result.put("hasUnRead", shares.get("hasUnRead") != null ? shares.get("hasUnRead") : "false");
            
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取分享给我的文件失败", e);
            return R.fail("获取分享给我的文件失败: " + e.getMessage());
        }
    }

    /**
     * 清除分享给我的文件未读标记
     * GET /admin/file_manager/private/readShareDir
     */
    @GetMapping("/private/readShareDir")
    public R<?>  readShareDir(@RequestParam String shareId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            authShareService.markShareRead(Long.parseLong(shareId), userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("标记已读失败", e);
            return R.fail("标记已读失败: " + e.getMessage());
        }
    }

    /**
     * 把文件分享给其他用户
     * POST /admin/file_manager/private/shareToUser
     */
    @PostMapping("/private/shareToUser")
    public R<?>  shareToUser(@RequestBody Map<String, Object> params) {
        try {
            String userId = LoginHelper.getUserIdStr();
            
            FeFileShareDTO dto = new FeFileShareDTO();
            dto.setFileId(Long.parseLong(String.valueOf(params.get("fileId"))));
            
            @SuppressWarnings("unchecked")
            List<String> users = (List<String>) params.get("users");
            dto.setShareType("user");
            dto.setShareValue(String.join(",", users));
            
            authShareService.createShare(dto, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("分享失败", e);
            return R.fail("分享失败: " + e.getMessage());
        }
    }

    /**
     * 文件/文件夹粘贴（复制或移动）
     * POST /admin/file_manager/paste
     */
    @PostMapping("/paste")
    public R<?>  paste(@RequestBody Map<String, Object> params) {
        try {
            String userId = LoginHelper.getUserIdStr();
            
            @SuppressWarnings("unchecked")
            List<String> sourcePaths = (List<String>) params.get("copyOrMoveSourcePath");
            String targetPath = (String) params.get("copyOrMoveDescPath");
            String operType = (String) params.get("fileOperType");
            
            // TODO: 实现复制/移动逻辑
            log.info("paste: source={}, target={}, type={}", sourcePaths, targetPath, operType);
            
            return R.ok(true);
        } catch (Exception e) {
            log.error("粘贴失败", e);
            return R.fail("粘贴失败: " + e.getMessage());
        }
    }

    /**
     * 创建新文档类型文件
     * POST /admin/file_manager/createFileDoc
     */
    @PostMapping("/createFileDoc")
    public R<?>  createFileDoc(@RequestBody Map<String, Object> params) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            
            String fileName = (String) params.get("fileName");
            String fileType = (String) params.get("fileType");
            String parentPath = (String) params.get("parentPath");
            String content = (String) params.get("ueditorTemplateContent");
            
            // TODO: 实现创建文档逻辑
            
            Map<String, Object> result = new HashMap<>();
            result.put("id", System.currentTimeMillis());
            result.put("fileName", fileName);
            
            return R.ok(result);
        } catch (Exception e) {
            log.error("创建文档失败", e);
            return R.fail("创建文档失败: " + e.getMessage());
        }
    }

    // ==================== 回收站 ====================
    // ✅ 20260902-清理：以下 getRecycleList/restoreRecycle/deleteRecycle 三个方法为死代码。
    // 前端实际调用的路径是 /admin/file_manager_del/*（见 AdminFileDeleteController），
    // 这里 /admin/file_manager/del/* 路径与前端不一致，无人调用，已删除避免误导维护者。

    // ==================== 最近、常用、收藏 ====================

    /**
     * 获取最近文件
     * GET /admin/file_manager/getFileUserRecently
     */
    @GetMapping("/getFileUserRecently")
    public R<?>  getFileUserRecently() {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = queryService.findRecentFiles(userId, 1, 20);
            return R.ok(result.get("list") != null ? (List<Map<String, Object>>) result.get("list") : new ArrayList<Map<String, Object>>());
        } catch (Exception e) {
            log.error("获取最近文件失败", e);
            return R.fail("获取最近文件失败: " + e.getMessage());
        }
    }

    /**
     * 添加最近使用的文件
     * GET /admin/file_manager/addFileUserRecently
     */
    @GetMapping("/addFileUserRecently")
    public R<?>  addFileUserRecently(@RequestParam String fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            queryService.recordRecentAccess(userId, Long.parseLong(fileId));
            return R.ok(true);
        } catch (Exception e) {
            log.error("添加最近文件失败", e);
            return R.fail("添加最近文件失败: " + e.getMessage());
        }
    }

    /**
     * 获取常用的文件
     * GET /admin/file_manager/getFileInCommonUse
     */
    @GetMapping("/getFileInCommonUse")
    public R<?>  getFileInCommonUse() {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = queryService.findFavoriteFiles(userId, 1, 20);
            return R.ok(result.get("list") != null ? (List<Map<String, Object>>) result.get("list") : new ArrayList<Map<String, Object>>());
        } catch (Exception e) {
            log.error("获取常用文件失败", e);
            return R.fail("获取常用文件失败: " + e.getMessage());
        }
    }

    /**
     * 添加常用的文件
     * GET /admin/file_manager/addFileInCommonUse
     */
    @GetMapping("/addFileInCommonUse")
    public R<?>  addFileInCommonUse(@RequestParam String fileId, @RequestParam String type) {
        try {
            String userId = LoginHelper.getUserIdStr();
            authShareService.toggleFavorite(userId, Long.parseLong(fileId), Integer.parseInt(type));
            return R.ok(true);
        } catch (Exception e) {
            log.error("添加常用文件失败", e);
            return R.fail("添加常用文件失败: " + e.getMessage());
        }
    }

    /**
     * 获取收藏的文件
     * GET /admin/file_manager/getFileInCollect
     */
    @GetMapping("/getFileInCollect")
    public R<?>  getFileInCollect() {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = queryService.findFavoriteFiles(userId, 1, 20);
            return R.ok(result.get("list") != null ? (List<Map<String, Object>>) result.get("list") : new ArrayList<Map<String, Object>>());
        } catch (Exception e) {
            log.error("获取收藏文件失败", e);
            return R.fail("获取收藏文件失败: " + e.getMessage());
        }
    }

    /**
     * 添加收藏的文件
     * GET /admin/file_manager/addFileInCollect
     */
    @GetMapping("/addFileInCollect")
    public R<?>  addFileInCollect(@RequestParam String fileId, @RequestParam String type) {
        try {
            String userId = LoginHelper.getUserIdStr();
            authShareService.toggleFavorite(userId, Long.parseLong(fileId), Integer.parseInt(type));
            return R.ok(true);
        } catch (Exception e) {
            log.error("添加收藏失败", e);
            return R.fail("添加收藏失败: " + e.getMessage());
        }
    }

    // ==================== 其他 ====================

    /**
     * 修改ueditor文档类型文件
     * POST /admin/file_manager/updateFileTemplate
     */
    @PostMapping("/updateFileTemplate")
    public R<?>  updateFileTemplate(@RequestBody Map<String, Object> params) {
        try {
            String userId = LoginHelper.getUserIdStr();
            
            String fileName = (String) params.get("fileName");
            Long id = Long.parseLong(String.valueOf(params.get("id")));
            String content = (String) params.get("ueditorTemplateContent");
            
            // TODO: 实现更新文档内容逻辑
            
            return R.ok(true);
        } catch (Exception e) {
            log.error("更新文档失败", e);
            return R.fail("更新文档失败: " + e.getMessage());
        }
    }

    /**
     * 获取文件夹树状目录
     * POST /admin/file_manager/getTreeCatalog
     */
    @PostMapping("/getTreeCatalog")
    public R<?> getTreeCatalog(@RequestBody Map<String, Object> params) {
        try {
            String userId = LoginHelper.getUserIdStr();
            List<Map<String, Object>> folders = queryService.findAllFolders(userId);
            return R.ok(folders);
        } catch (Exception e) {
            log.error("获取文件夹树失败", e);
            return R.fail("获取文件夹树失败: " + e.getMessage());
        }
    }

    /**
     * 获取文件夹树（fa-app-setting.vue 选择器数据源）
     * GET /admin/file_manager/getFolderTree
     * 20261002-补齐：原 404 接口，复用 findAllFolders 真实查库
     */
    @GetMapping("/getFolderTree")
    public R<?> getFolderTree() {
        try {
            String userId = LoginHelper.getUserIdStr();
            List<Map<String, Object>> folders = queryService.findAllFolders(userId);
            return R.ok(folders);
        } catch (Exception e) {
            log.error("获取文件夹树失败", e);
            return R.fail("获取文件夹树失败: " + e.getMessage());
        }
    }

    /**
     * 获取文库完整信息（聚合）
     * POST /admin/file_manager/getLibraryFullInfo
     */
    @PostMapping("/getLibraryFullInfo")
    public R<?> getLibraryFullInfo(@RequestParam String haoFileManagerId,
                                                     @RequestParam(required = false, defaultValue = "12") Integer tabPageSize,
                                                     @RequestParam(required = false, defaultValue = "false") Boolean needCovers) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> fullInfo = libraryService.getLibraryFullInfo(Long.parseLong(haoFileManagerId), userId);
            return R.ok(fullInfo);
        } catch (Exception e) {
            log.error("获取文库完整信息失败", e);
            return R.fail("获取文库完整信息失败: " + e.getMessage());
        }
    }

    /**
     * 获取子文件夹内的文件列表
     * GET /admin/file_manager/getFileChildLevelFileInfoById
     */
    @GetMapping("/getFileChildLevelFileInfoById")
    public R<?> getFileChildLevelFileInfoById(@RequestParam String fileId,
                                                                 @RequestParam(required = false, defaultValue = "1") Integer pageNo,
                                                                 @RequestParam(required = false, defaultValue = "12") Integer pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            List<Map<String, Object>> files = queryService.findChildFiles(Long.parseLong(fileId), userId, "0");
            
            Map<String, Object> result = new HashMap<>();
            result.put("data", files);
            result.put("pageNo", pageNo);
            result.put("totalCount", files != null ? files.size() : 0);
            
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取子文件列表失败", e);
            return R.fail("获取子文件列表失败: " + e.getMessage());
        }
    }

    /**
     * 获取子文件夹列表
     * GET /admin/file_manager/getFileChildLevelInfoById
     */
    @GetMapping("/getFileChildLevelInfoById")
    public R<?> getFileChildLevelInfoById(@RequestParam String fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            List<Map<String, Object>> folders = queryService.findChildFolders(Long.parseLong(fileId), userId);
            return R.ok(folders);
        } catch (Exception e) {
            log.error("获取子文件夹列表失败", e);
            return R.fail("获取子文件夹列表失败: " + e.getMessage());
        }
    }

    /**
     * 文件库内搜索
     * GET /admin/file_manager/seleteFileChildLevelFileInfoByIdAndName
     */
    @GetMapping("/seleteFileChildLevelFileInfoByIdAndName")
    public R<?> searchFileInLibrary(@RequestParam String fileName,
                                                              @RequestParam String haoFileManagerId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            List<Map<String, Object>> results = queryService.searchFilesInLibrary(Long.parseLong(haoFileManagerId), fileName, userId);
            return R.ok(results);
        } catch (Exception e) {
            log.error("搜索文件失败", e);
            return R.fail("搜索文件失败: " + e.getMessage());
        }
    }

    /**
     * 获取文件详情（用于预览）
     * GET /admin/file_manager/getFileInfoToById
     */
    @GetMapping("/getFileInfoToById")
    public R<?> getFileInfoToById(@RequestParam String fileId) {
        try {
            Long fileIdLong = Long.parseLong(fileId);
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> detail = queryService.findById(fileIdLong);
            if (detail == null) {
                return R.fail("文件不存在");
            }
            // ✅ R2-C 审计 C-04：补可见性校验（所有者 / 公开 / 显式读授权），杜绝凭 fileId 直读他人文件详情
            boolean isOwner = userId.equals(String.valueOf(detail.get("createBy")));
            boolean isPublic = "1".equals(String.valueOf(detail.get("isPublic")));
            boolean hasRead = "1".equals(authShareService.checkFileAuth(fileIdLong, userId).get("read"));
            if (!isOwner && !isPublic && !hasRead) {
                return R.fail("无权查看该文件");
            }
            return R.ok(detail);
        } catch (Exception e) {
            log.error("获取文件详情失败", e);
            return R.fail("获取文件详情失败: " + e.getMessage());
        }
    }

    /**
     * 获取系统配置
     * POST /admin/config/findData
     */
    @PostMapping("/config/findData")
    public R<?>  getSystemConfig() {
        try {
            // TODO: 返回系统配置
            List<Map<String, Object>> config = new ArrayList<>();
            Map<String, Object> previewConfig = new HashMap<>();
            previewConfig.put("previewIp", "127.0.0.1");
            previewConfig.put("previewPost", "8080");
            previewConfig.put("previewSource", "");
            config.add(previewConfig);

            return R.ok(config);
        } catch (Exception e) {
            log.error("获取系统配置失败", e);
            return R.fail("获取系统配置失败: " + e.getMessage());
        }
    }

    // ==================== 20260428 文件管理扩展接口 ====================

    /**
     * 20260428-更新文件权重/置顶状态
     * GET /admin/file_manager/updateFileWeight
     * @param fileId 文件ID
     * @param isTop 是否置顶 (0=取消置顶, 1=置顶)
     */
    @GetMapping("/updateFileWeight")
    @Operation(summary = "更新文件置顶状态", description = "设置文件是否置顶显示")
    public R<?>  updateFileWeight(
            @Parameter(description = "文件ID", required = true) @RequestParam String fileId,
            @Parameter(description = "是否置顶 (0=取消置顶, 1=置顶)", required = true) @RequestParam String isTop) {
        try {
            String userId = LoginHelper.getUserIdStr();
            boolean result = operationService.updateFileTop(Long.parseLong(fileId), isTop, userId);
            log.info("[updateFileWeight] fileId={}, isTop={}, result={}", fileId, isTop, result);
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            log.warn("[updateFileWeight] 参数验证失败: {}", e.getMessage());
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("更新置顶状态失败", e);
            return R.fail("更新置顶状态失败: " + e.getMessage());
        }
    }

    /**
     * 20260428-更新下载计数
     * GET /admin/file_manager/updateDownload
     * @param fileId 文件ID
     */
    @GetMapping("/updateDownload")
    @Operation(summary = "更新下载计数", description = "每次下载时增加文件的下载计数")
    public R<?>  updateDownload(
            @Parameter(description = "文件ID", required = true) @RequestParam String fileId) {
        try {
            boolean result = operationService.incrementDownloadCount(Long.parseLong(fileId));
            log.info("[updateDownload] fileId={}, result={}", fileId, result);
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            log.warn("[updateDownload] 参数验证失败: {}", e.getMessage());
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("更新下载计数失败", e);
            return R.fail("更新下载计数失败: " + e.getMessage());
        }
    }

    /**
     * 20260428-迭代文件版本号
     * GET /admin/file_manager/iterationFileVersionNum
     * @param fileId 文件ID
     */
    @GetMapping("/iterationFileVersionNum")
    @Operation(summary = "迭代文件版本号", description = "更新文件的版本号，用于文件版本管理")
    public R<?>  iterationFileVersionNum(
            @Parameter(description = "文件ID", required = true) @RequestParam String fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Integer newVersion = operationService.iterationFileVersionNum(Long.parseLong(fileId), userId);
            log.info("[iterationFileVersionNum] fileId={}, newVersion={}", fileId, newVersion);
            return R.ok((Object) newVersion);
        } catch (IllegalArgumentException e) {
            log.warn("[iterationFileVersionNum] 参数验证失败: {}", e.getMessage());
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("迭代版本号失败", e);
            return R.fail("迭代版本号失败: " + e.getMessage());
        }
    }

    /**
     * 20260428-智能预览文件
     * GET /admin/file_manager/smartPreview
     * 根据文件类型智能选择预览方式，直接返回文件流
     * @param fileId 文件ID
     */
    @GetMapping("/smartPreview")
    @Operation(summary = "智能预览文件", description = "根据文件类型智能选择预览方式，直接返回文件流")
    public void smartPreview(
            @Parameter(description = "文件ID", required = true) @RequestParam String fileId,
            jakarta.servlet.http.HttpServletRequest request,
            jakarta.servlet.http.HttpServletResponse response) {
        InputStream inputStream = null;
        try {
            Long fileIdLong = Long.parseLong(fileId);

            // ✅ R2-C 审计 C-01（高危 IDOR 读）：预览前先校验当前用户对该文件有下载/预览权限
            // （所有者 / 显式授权 / 有效分享），杜绝按 fileId 直打他人文件流
            String userId = LoginHelper.getUserIdStr();
            if (!authShareService.canDownload(fileIdLong, userId)) {
                response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_FORBIDDEN);
                response.getWriter().write("无权预览该文件");
                return;
            }

            // 获取文件信息
            Map<String, Object> fileInfo = operationService.getFileForPreview(fileIdLong);
            if (fileInfo == null || fileInfo.get("filePath") == null) {
                response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_NOT_FOUND);
                response.getWriter().write("文件不存在");
                return;
            }

            String filePath = (String) fileInfo.get("filePath");
            java.io.File physicalFile = new java.io.File(filePath);
            if (!physicalFile.exists()) {
                response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_NOT_FOUND);
                response.getWriter().write("物理文件不存在");
                return;
            }

            // 根据文件类型设置 Content-Type
            String fileSuffix = (String) fileInfo.get("fileSuffix");
            String fileTypeStr = (String) fileInfo.get("fileType");
            String contentType = getContentType(fileSuffix, fileTypeStr);
            String fileName = fileInfo.get("fileName") != null ? (String) fileInfo.get("fileName") : "unknown";

            // 设置响应头
            response.setContentType(contentType);
            response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "inline;filename*=utf-8''" + java.net.URLEncoder.encode(fileName, "UTF-8"));
            response.setHeader(HttpHeaders.CONTENT_LENGTH, String.valueOf(physicalFile.length()));
            response.setCharacterEncoding("UTF-8");

            // 写入文件流
            inputStream = Files.newInputStream(physicalFile.toPath());
            OutputStream outputStream = response.getOutputStream();
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }
            outputStream.flush();

            log.info("[smartPreview] fileId={}, fileName={}, contentType={}", fileId, fileName, contentType);

        } catch (IllegalArgumentException e) {
            log.warn("[smartPreview] 参数验证失败: {}", e.getMessage());
            try {
                response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write(e.getMessage());
            } catch (Exception ignored) {}
        } catch (Exception e) {
            log.error("智能预览文件失败: fileId={}", fileId, e);
            try {
                response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                response.getWriter().write("预览失败: " + e.getMessage());
            } catch (Exception ignored) {}
        } finally {
            if (inputStream != null) {
                try { inputStream.close(); } catch (Exception ignored) {}
            }
        }
    }

    /**
     * 20260902-构建根目录页面级权限（authRel）。
     * 根目录不绑定具体 file_id，权限属于「页面级」能力：
     * 管理员拥有全部权限，普通用户默认只读（新建/删除/下载等需在具体文件上授权）。
     */
    private Map<String, Object> buildRootAuthRel(boolean isAdmin) {
        Map<String, Object> authRel = new HashMap<>();
        authRel.put("readAuth", true);
        authRel.put("downAuth", isAdmin);
        authRel.put("editAuth", isAdmin);
        authRel.put("delAuth", isAdmin);
        authRel.put("createAuth", isAdmin);
        authRel.put("ownerAuth", isAdmin);
        authRel.put("loggerAuth", isAdmin);
        return authRel;
    }

    /**
     * 20260902-构建文件夹页面级权限（authRel），查真实授权记录。
     * 优先用 authShareService.checkFileAuth 查当前用户在该文件夹上的权限；
     * 无授权记录时，管理员兜底全权限，普通用户兜底只读。
     */
    private Map<String, Object> buildFileAuthRel(Long fileId, String userId) {
        Map<String, Object> authRel = new HashMap<>();
        boolean isAdmin = LoginHelper.isAdmin();
        Map<String, String> auth = authShareService.checkFileAuth(fileId, userId);
        boolean hasAuth = auth != null && auth.values().stream().anyMatch("1"::equals);
        // 有真实授权记录时按记录返回；否则管理员全权限、普通用户只读
        authRel.put("readAuth", hasAuth ? "1".equals(auth.get("read")) : true);
        authRel.put("downAuth", hasAuth ? "1".equals(auth.get("down")) : isAdmin);
        authRel.put("editAuth", hasAuth ? "1".equals(auth.get("edit")) : isAdmin);
        authRel.put("delAuth", hasAuth ? "1".equals(auth.get("del")) : isAdmin);
        authRel.put("createAuth", hasAuth ? "1".equals(auth.get("create")) : isAdmin);
        authRel.put("ownerAuth", hasAuth ? "1".equals(auth.get("owner")) : isAdmin);
        authRel.put("loggerAuth", isAdmin);
        return authRel;
    }

    /**
     * 20260428-根据文件扩展名和类型获取 Content-Type
     */
    private String getContentType(String fileSuffix, String fileType) {
        if (fileSuffix == null) {
            fileSuffix = "";
        }
        String suffix = fileSuffix.toLowerCase();

        return switch (suffix) {
            // 图片
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            case "bmp" -> "image/bmp";
            case "webp" -> "image/webp";
            case "svg" -> "image/svg+xml";
            case "ico" -> "image/x-icon";
            // PDF
            case "pdf" -> "application/pdf";
            // Office 文档 (Word)
            case "doc" -> "application/msword";
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            // Office 文档 (Excel)
            case "xls" -> "application/vnd.ms-excel";
            case "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            // Office 文档 (PowerPoint)
            case "ppt" -> "application/vnd.ms-powerpoint";
            case "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation";
            // 文本
            case "txt" -> "text/plain";
            case "html", "htm" -> "text/html";
            case "css" -> "text/css";
            case "js" -> "application/javascript";
            case "json" -> "application/json";
            case "xml" -> "application/xml";
            case "md" -> "text/markdown";
            // 压缩文件
            case "zip" -> "application/zip";
            case "rar" -> "application/vnd.rar";
            case "7z" -> "application/x-7z-compressed";
            case "tar" -> "application/x-tar";
            case "gz" -> "application/gzip";
            // 音视频
            case "mp3" -> "audio/mpeg";
            case "wav" -> "audio/wav";
            case "mp4" -> "video/mp4";
            case "webm" -> "video/webm";
            case "avi" -> "video/x-msvideo";
            default -> "application/octet-stream";
        };
    }
}
