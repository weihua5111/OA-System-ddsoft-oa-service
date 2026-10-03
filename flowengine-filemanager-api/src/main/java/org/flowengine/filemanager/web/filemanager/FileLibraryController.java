package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeLibraryService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 20260401-文库管理 Controller
 * 实现：知识库管理、栏目管理
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/library")
public class FileLibraryController {

    private final FeLibraryService libraryService;

    public FileLibraryController(FeLibraryService libraryService) {
        this.libraryService = libraryService;
    }

    // ==================== 文库管理 ====================

    /**
     * 20260401-创建文库
     */
    @PostMapping("/create")
    public R<?> createLibrary(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            String userName = LoginHelper.getUsername();
            String libraryName = (String) params.get("libraryName");
            String description = (String) params.getOrDefault("description", "");
            
            // ✅ 20260604-100%对齐：提取扩展配置参数
            @SuppressWarnings("unchecked")
            Map<String, Object> extraSettings = (Map<String, Object>) params.get("extraSettings");
            
            Long id = libraryService.createLibrary(libraryName, description, userId, userName, extraSettings);
            return R.ok(id);
        } catch (Exception e) {
            log.error("创建文库失败", e);
            return R.fail("创建失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-查询文库列表
     */
    @GetMapping("/list")
    public R<?>  getLibraryList() {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            List<Map<String, Object>> libraries = libraryService.findLibraryList(userId);
            return R.ok(libraries);
        } catch (Exception e) {
            log.error("查询文库列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-查询文库详情
     */
    @GetMapping("/detail")
    public R<?>  getLibraryDetail(@RequestParam Long libraryId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Map<String, Object> detail = libraryService.findLibraryDetail(libraryId, userId);
            return R.ok(detail);
        } catch (Exception e) {
            log.error("查询文库详情失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-更新文库
     */
    @PutMapping("/update")
    public R<?> updateLibrary(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Long libraryId = ((Number) params.get("libraryId")).longValue();
            String libraryName = (String) params.get("libraryName");
            String description = (String) params.getOrDefault("description", "");
            
            // ✅ 20260604-100%对齐：提取扩展配置参数
            @SuppressWarnings("unchecked")
            Map<String, Object> extraSettings = (Map<String, Object>) params.get("extraSettings");
            
            boolean success = libraryService.updateLibrary(libraryId, libraryName, description, userId, extraSettings);
            return R.ok(success);
        } catch (Exception e) {
            log.error("更新文库失败", e);
            return R.fail("更新失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-删除文库
     */
    @DeleteMapping("/delete")
    public R<?>  deleteLibrary(@RequestParam Long libraryId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            boolean success = libraryService.deleteLibrary(libraryId, userId);
            return R.ok(success);
        } catch (Exception e) {
            log.error("删除文库失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-获取文库完整信息（聚合）
     */
    @GetMapping("/full-info")
    public R<?>  getLibraryFullInfo(@RequestParam Long libraryId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Map<String, Object> fullInfo = libraryService.getLibraryFullInfo(libraryId, userId);
            return R.ok(fullInfo);
        } catch (Exception e) {
            log.error("获取文库完整信息失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-获取所有文库完整信息
     */
    @GetMapping("/all-full-info")
    public R<?>  getAllLibraryFullInfo() {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            List<Map<String, Object>> fullInfoList = libraryService.getAllLibraryFullInfo(userId);
            return R.ok(fullInfoList);
        } catch (Exception e) {
            log.error("获取所有文库完整信息失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    // ==================== 栏目管理 ====================

    /**
     * 20260401-创建栏目
     */
    @PostMapping("/column/create")
    public R<?>  createColumn(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            String userName = LoginHelper.getUsername();
            Long libraryId = ((Number) params.get("libraryId")).longValue();
            String columnName = (String) params.get("columnName");
            
            Long id = libraryService.createColumn(libraryId, columnName, userId, userName);
            return R.ok(id);
        } catch (Exception e) {
            log.error("创建栏目失败", e);
            return R.fail("创建失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-查询栏目列表
     */
    @GetMapping("/column/list")
    public R<?>  getColumnList(@RequestParam Long libraryId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            List<Map<String, Object>> columns = libraryService.findColumnList(libraryId, userId);
            return R.ok(columns);
        } catch (Exception e) {
            log.error("查询栏目列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-更新栏目
     */
    @PutMapping("/column/update")
    public R<?>  updateColumn(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Long columnId = ((Number) params.get("columnId")).longValue();
            String columnName = (String) params.get("columnName");
            
            boolean success = libraryService.updateColumn(columnId, columnName, userId);
            return R.ok(success);
        } catch (Exception e) {
            log.error("更新栏目失败", e);
            return R.fail("更新失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-删除栏目
     */
    @DeleteMapping("/column/delete")
    public R<?>  deleteColumn(@RequestParam Long columnId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            boolean success = libraryService.deleteColumn(columnId, userId);
            return R.ok(success);
        } catch (Exception e) {
            log.error("删除栏目失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    // ==================== 文库文件管理 (20260604-新增) ====================

    /**
     * ✅ 20260604-已对齐：文库内搜索文件
     * ✅ 20261002-陈伟华：删除方法级多余的 /library 前缀（类级已有 /fe/file/library），
     * 否则实际路由为 /fe/file/library/library/search，前端按 /fe/file/library/search 调用会 404。
     */
    @GetMapping("/search")
    public R<?> searchInLibrary(@RequestParam Long libraryId, @RequestParam String fileName) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            List<Map<String, Object>> results = libraryService.searchFilesInLibrary(libraryId, fileName, userId);
            return R.ok(results);
        } catch (Exception e) {
            log.error("搜索文库文件失败", e);
            return R.fail("搜索失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-已对齐：获取文库文件预览信息
     * ✅ 20261002-陈伟华：删除多余 /library 前缀（详见 search 处注释）
     */
    @GetMapping("/file/preview")
    public R<?> getFilePreview(@RequestParam Long fileId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Map<String, Object> previewInfo = libraryService.getFilePreviewInfo(fileId, userId);
            return R.ok(previewInfo);
        } catch (Exception e) {
            log.error("获取文件预览信息失败", e);
            return R.fail("获取预览信息失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-已对齐：删除文库文件
     * ✅ 20261002-陈伟华：删除多余 /library 前缀（详见 search 处注释）
     */
    @DeleteMapping("/file/delete")
    public R<?> deleteLibraryFiles(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            List<?> fileIdList = (List<?>) params.get("fileIds");
            List<Long> fileIds = fileIdList.stream()
                    .map(id -> ((Number) id).longValue())
                    .collect(Collectors.toList());
            int count = libraryService.deleteLibraryFiles(fileIds, userId);
            return R.ok(count);
        } catch (Exception e) {
            log.error("删除文库文件失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    // ==================== 文库权限管理 (20260604-新增) ====================

    /**
     * ✅ 20260604-已对齐：获取文库权限列表
     * ✅ 20261002-陈伟华：删除多余 /library 前缀（详见 search 处注释）
     */
    @GetMapping("/auth/list")
    public R<?> getLibraryAuthList(@RequestParam Long libraryId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            List<Map<String, Object>> authList = libraryService.getLibraryAuthList(libraryId, userId);
            return R.ok(authList);
        } catch (Exception e) {
            log.error("获取文库权限列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-已对齐：设置文库权限
     * ✅ 20261002-陈伟华：删除多余 /library 前缀（详见 search 处注释）
     */
    @PostMapping("/auth/grant")
    public R<?> grantLibraryAuth(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Long libraryId = ((Number) params.get("libraryId")).longValue();
            String authType = (String) params.get("authType");
            String targetId = String.valueOf(params.get("targetId"));
            String permission = (String) params.get("permission");
            boolean granted = Boolean.TRUE.equals(params.get("granted"));

            boolean success = libraryService.grantLibraryAuth(libraryId, authType, targetId, permission, granted, userId);
            return R.ok(success);
        } catch (Exception e) {
            log.error("设置文库权限失败", e);
            return R.fail("设置失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-已对齐：批量设置文库权限
     * ✅ 20261002-陈伟华：删除多余 /library 前缀（详见 search 处注释）
     */
    @PostMapping("/auth/batch-grant")
    public R<?> batchGrantLibraryAuth(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Long libraryId = ((Number) params.get("libraryId")).longValue();
            List<String> authTypes = (List<String>) params.get("authTypes");
            List<String> targetIds = (List<String>) params.get("targetIds");
            List<String> permissions = (List<String>) params.get("permissions");
            boolean granted = Boolean.TRUE.equals(params.get("granted"));

            int count = libraryService.batchGrantLibraryAuth(libraryId, authTypes, targetIds, permissions, granted, userId);
            return R.ok(count);
        } catch (Exception e) {
            log.error("批量设置文库权限失败", e);
            return R.fail("设置失败: " + e.getMessage());
        }
    }
}
