package org.flowengine.filemanager.web.admin;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeLibraryService;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * 20260407-文库设置兼容Controller
 * 20260604-100%对齐：兼容j系统前端API路径
 * j系统路径：/admin/file_manager/haoFileManagerSetting/*
 * 注意：已修改为 /admin/file_library 避免与 AdminFileManagerController 路径冲突
 */
@Slf4j
@RestController
@RequestMapping("/admin/file_library")
public class AdminFileLibrarySettingController {

    private final FeLibraryService libraryService;

    public AdminFileLibrarySettingController(FeLibraryService libraryService) {
        this.libraryService = libraryService;
    }

    // ==================== 文库设置 API (100%对齐j系统) ====================

    /**
     * ✅ 20260604-100%对齐：创建/编辑文库设置
     * j系统：POST /admin/file_manager/haoFileManagerSetting/add
     */
    @PostMapping("/haoFileManagerSetting/add")
    public R<?> saveLibrary(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            String userName = LoginHelper.getUsername();

            // ✅ 20260604-100%对齐：解析j系统14个参数
            String libraryName = (String) params.get("libraryName");
            String description = (String) params.get("description");
            Object libraryIdObj = params.get("haoFileManagerId");

            // ✅ 20260604-100%对齐：扩展参数支持
            String libraryCategory = (String) params.get("libraryCategory");
            String cover = (String) params.get("cover");
            String title = (String) params.get("title");
            String color = (String) params.get("color");
            Object fontSize = params.get("fontSize");
            String titleBackground = (String) params.get("titleBackground");
            String backgroundColor = (String) params.get("backgroundColor");
            String backgroundImageUrl = (String) params.get("backgroundImageUrl");
            String layout = (String) params.get("layout");
            Object tabNum = params.get("tabNum");

            Map<String, Object> extraSettings = new HashMap<>();
            if (libraryCategory != null) extraSettings.put("libraryCategory", libraryCategory);
            if (cover != null) extraSettings.put("cover", cover);
            if (title != null) extraSettings.put("title", title);
            if (color != null) extraSettings.put("color", color);
            if (fontSize != null) extraSettings.put("fontSize", fontSize);
            if (titleBackground != null) extraSettings.put("titleBackground", titleBackground);
            if (backgroundColor != null) extraSettings.put("backgroundColor", backgroundColor);
            if (backgroundImageUrl != null) extraSettings.put("backgroundImageUrl", backgroundImageUrl);
            if (layout != null) extraSettings.put("layout", layout);
            if (tabNum != null) extraSettings.put("tabNum", tabNum);

            if (libraryIdObj != null && !"0".equals(String.valueOf(libraryIdObj)) && !"".equals(String.valueOf(libraryIdObj))) {
                // ✅ 20260604-100%对齐：更新文库（使用 haoFileManagerId）
                Long libraryId = Long.parseLong(String.valueOf(libraryIdObj));
                libraryService.updateLibrary(libraryId, libraryName, description, userId, extraSettings);
            } else {
                // ✅ 20260604-100%对齐：创建文库
                Long newId = libraryService.createLibrary(libraryName, description, userId, userName, extraSettings);
                log.info("创建文库成功: id={}, name={}", newId, libraryName);
            }

            return R.ok(true);
        } catch (Exception e) {
            log.error("保存文件库失败", e);
            return R.fail("保存文件库失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20261002-chenweihua：获取文库列表（分页）
     * 前端 fetchGetFileLibraryList 调用 GET /admin/file_manager/haoFileManagerSetting/list，
     * 原来后端缺失该端点导致前端文件库管理页列表 404；此处补齐并映射为前端 FileLibraryItem 字段。
     */
    @GetMapping("/haoFileManagerSetting/list")
    public R<?> listLibrary(@RequestParam(required = false) Integer pageNum,
                            @RequestParam(required = false) Integer pageSize,
                            @RequestParam(required = false) String libraryName) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            List<Map<String, Object>> all = libraryService.findLibraryList(userId);
            if (all == null) {
                all = new ArrayList<>();
            }

            // ✅ 20261002-chenweihua：名称模糊过滤（分页前在内存过滤，文库数量级小，避免额外SQL）
            if (libraryName != null && !libraryName.isBlank()) {
                String kw = libraryName.trim().toLowerCase();
                all = all.stream()
                    .filter(lib -> {
                        Object name = firstValue(lib, "libraryName", "libraryname", "fileName", "filename", "file_name");
                        return name != null && String.valueOf(name).toLowerCase().contains(kw);
                    })
                    .collect(java.util.stream.Collectors.toList());
            }

            // ✅ 20261002-chenweihua：内存分页，与前端 pagination 对齐
            int total = all.size();
            int pageNo = (pageNum == null || pageNum < 1) ? 1 : pageNum;
            int pageSizeNum = (pageSize == null || pageSize < 1) ? 10 : pageSize;
            int from = Math.min((pageNo - 1) * pageSizeNum, total);
            int to = Math.min(from + pageSizeNum, total);
            List<Map<String, Object>> pageRows = from >= to ? new ArrayList<>() : new ArrayList<>(all.subList(from, to));

            // ✅ 20261002-chenweihua：映射 selectLibraryList 的 Map 到前端 FileLibraryItem 字段
            // PG 未加引号别名会被折叠为小写（filename/createtime/coverurl），故用兼容取值
            List<Map<String, Object>> rows = new ArrayList<>(pageRows.size());
            for (Map<String, Object> lib : pageRows) {
                Map<String, Object> row = new HashMap<>();
                Object id = firstValue(lib, "id");
                row.put("id", id);
                row.put("haoFileManagerId", id);
                row.put("libraryName", firstValue(lib, "fileName", "filename", "file_name", "libraryName"));
                row.put("libraryCategory", firstValue(lib, "libraryCategory", "librarycategory", "library_type"));
                row.put("cover", firstValue(lib, "coverUrl", "coverurl", "cover_url", "cover"));
                row.put("coverUrl", firstValue(lib, "coverUrl", "coverurl", "cover_url"));
                row.put("color", firstValue(lib, "color"));
                row.put("layout", firstValue(lib, "layout", "libraryType", "librarytype"));
                row.put("description", firstValue(lib, "description"));
                row.put("createTime", firstValue(lib, "createTime", "createtime", "create_time"));
                row.put("updateTime", firstValue(lib, "updateTime", "updatetime", "update_time"));
                rows.add(row);
            }

            Map<String, Object> result = new HashMap<>();
            result.put("rows", rows);
            result.put("total", total);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取文库列表失败", e);
            return R.fail("获取文库列表失败: " + e.getMessage());
        }
    }

    /** ✅ 20261002-chenweihua：按候选 key 顺序取第一个非 null 值，兼容 PG 大小写折叠与 snake/camel 两种命名 */
    private static Object firstValue(Map<String, Object> map, String... keys) {
        if (map != null) {
            for (String key : keys) {
                Object value = map.get(key);
                if (value != null) {
                    return value;
                }
            }
        }
        return null;
    }

    /**
     * ✅ 20260604-100%对齐：获取文库设置
     * j系统：GET /admin/file_manager/haoFileManagerSetting/queryByhaoFileManagerId
     */
    @GetMapping("/haoFileManagerSetting/queryByhaoFileManagerId")
    public R<?> getLibraryDetail(@RequestParam String haoFileManagerId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Map<String, Object> detail = libraryService.findLibraryDetail(Long.parseLong(haoFileManagerId), userId);
            return R.ok(detail);
        } catch (Exception e) {
            log.error("获取文件库详情失败", e);
            return R.fail("获取文件库详情失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：获取子文件夹列表（栏目）
     * j系统：GET /admin/file_manager/getFileChildLevelInfoById
     * 返回：{ rows: [{ id, fileName, fileType, fileHref, ... }] }
     */
    @GetMapping("/getFileChildLevelInfoById")
    public R<?> getChildDirs(@RequestParam String haoFileManagerId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Long libraryId = Long.parseLong(haoFileManagerId);

            // ✅ 20260604-100%对齐：获取栏目列表（dir 类型）
            List<Map<String, Object>> dirs = libraryService.findChildDirs(libraryId, userId);

            Map<String, Object> result = new HashMap<>();
            result.put("rows", dirs);
            result.put("total", dirs.size());

            return R.ok(result);
        } catch (Exception e) {
            log.error("获取子文件夹列表失败", e);
            return R.fail("获取子文件夹列表失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：获取子文件列表
     * j系统：GET /admin/file_manager/getFileChildLevelFileInfoById
     * 返回：{ rows: [{ id, fileName, fileType, fileHref, ... }] }
     */
    @GetMapping("/getFileChildLevelFileInfoById")
    public R<?> getChildFiles(@RequestParam String haoFileManagerId, @RequestParam(required = false) String columnId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Long libraryId = Long.parseLong(haoFileManagerId);
            Long colId = columnId != null && !"".equals(columnId) ? Long.parseLong(columnId) : null;

            // ✅ 20260604-100%对齐：获取文件列表（非 dir 类型）
            List<Map<String, Object>> files = libraryService.findChildFiles(libraryId, colId, userId);

            Map<String, Object> result = new HashMap<>();
            result.put("rows", files);
            result.put("total", files.size());

            return R.ok(result);
        } catch (Exception e) {
            log.error("获取子文件列表失败", e);
            return R.fail("获取子文件列表失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：文库文件搜索
     * j系统：GET /admin/file_manager/seleteFileChildLevelFileInfoByIdAndName
     * 返回：{ rows: [{ id, fileName, fileType, fileHref, ... }] }
     */
    @GetMapping("/seleteFileChildLevelFileInfoByIdAndName")
    public R<?> searchFiles(@RequestParam String haoFileManagerId, @RequestParam String fileName) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Long libraryId = Long.parseLong(haoFileManagerId);

            // ✅ 20260604-100%对齐：在文库中搜索文件
            List<Map<String, Object>> results = libraryService.searchFilesInLibrary(libraryId, fileName, userId);

            Map<String, Object> result = new HashMap<>();
            result.put("rows", results);
            result.put("total", results.size());

            return R.ok(result);
        } catch (Exception e) {
            log.error("搜索文库文件失败", e);
            return R.fail("搜索文库文件失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：获取文库完整信息（聚合接口）
     * j系统：POST /admin/file_manager/getLibraryFullInfo
     * 返回：{ dirs: [...], tabFiles: {...}, ...文库配置属性 }
     */
    @PostMapping("/getLibraryFullInfo")
    public R<?> getLibraryFullInfo(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Object libraryIdObj = params.get("haoFileManagerId");
            Object tabPageSizeObj = params.get("tabPageSize");
            Object needCoversObj = params.get("needCovers");

            if (libraryIdObj == null || "".equals(String.valueOf(libraryIdObj)) || "0".equals(String.valueOf(libraryIdObj))) {
                // ✅ 20260604-100%对齐：获取所有文库列表
                List<Map<String, Object>> allLibraries = libraryService.getAllLibraryFullInfo(userId);
                List<Map<String, Object>> dirs = new ArrayList<>();
                for (Map<String, Object> lib : allLibraries) {
                    // 收集所有文库作为 dirs
                    Map<String, Object> dir = new HashMap<>();
                    dir.put("id", lib.get("id"));
                    dir.put("fileName", lib.get("fileName"));
                    dir.put("fileType", "dir");
                    dir.put("description", lib.get("description"));
                    dir.put("createTime", lib.get("createTime"));
                    dirs.add(dir);
                }
                Map<String, Object> result = new HashMap<>();
                result.put("dirs", dirs);
                result.put("total", dirs.size());
                return R.ok(result);
            }

            Long libraryId = Long.parseLong(String.valueOf(libraryIdObj));
            int tabPageSize = tabPageSizeObj != null ? Integer.parseInt(String.valueOf(tabPageSizeObj)) : 12;
            boolean needCovers = needCoversObj != null && Boolean.TRUE.equals(needCoversObj);

            // ✅ 20260604-100%对齐：获取单个文库完整信息
            Map<String, Object> fullInfo = libraryService.getLibraryFullInfo(libraryId, userId, tabPageSize, needCovers);
            return R.ok(fullInfo);
        } catch (Exception e) {
            log.error("获取文库完整信息失败", e);
            return R.fail("获取文库完整信息失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：删除文库
     * j系统：DELETE /admin/file_manager/haoFileManagerSetting/{haoFileManagerId}
     */
    @DeleteMapping("/haoFileManagerSetting/{haoFileManagerId}")
    public R<?> deleteLibrary(@PathVariable String haoFileManagerId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            libraryService.deleteLibrary(Long.parseLong(haoFileManagerId), userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("删除文件库失败", e);
            return R.fail("删除文件库失败: " + e.getMessage());
        }
    }
}