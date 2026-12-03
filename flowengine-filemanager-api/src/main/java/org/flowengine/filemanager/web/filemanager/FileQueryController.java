package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileQueryService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 高性能拆分：使用独立FeFileQueryService
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/query")
@SaCheckLogin
public class FileQueryController {

    private final FeFileQueryService queryService;

    public FileQueryController(FeFileQueryService queryService) {
        this.queryService = queryService;
    }

    @PostMapping("/list")
    public R<?>  getFileList(
            @RequestParam(required = false) String fileName,
            @RequestParam(required = false) String fileType,
            @RequestParam(required = false, defaultValue = "0") String recycleFlag,
            @RequestParam(required = false) Long libraryId,
            @RequestParam(required = false) Long parentId,
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = queryService.findFileList(fileName, fileType, recycleFlag, userId, libraryId, parentId, pageNo, pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询文件列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/root")
    public R<?>  getRootFiles(
            @RequestParam(required = false, defaultValue = "0") String recycleFlag) {
        try {
            String userId = LoginHelper.getUserIdStr();
            List<Map<String, Object>> list = queryService.findRootFiles(userId, recycleFlag);
            return R.ok(list);
        } catch (Exception e) {
            log.error("查询根目录文件失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/children")
    public R<?>  getChildFiles(
            @RequestParam Long parentId,
            @RequestParam(required = false, defaultValue = "0") String recycleFlag) {
        try {
            String userId = LoginHelper.getUserIdStr();
            List<Map<String, Object>> list = queryService.findChildFiles(parentId, userId, recycleFlag);
            return R.ok(list);
        } catch (Exception e) {
            log.error("查询子目录文件失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/detail")
    public R<?>  getFileDetail(@RequestParam Long fileId) {
        try {
            Map<String, Object> detail = queryService.findById(fileId);
            if (detail == null) {
                return R.fail("文件不存在");
            }
            return R.ok(detail);
        } catch (Exception e) {
            log.error("查询文件详情失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/folders")
    public R<?>  getAllFolders() {
        try {
            String userId = LoginHelper.getUserIdStr();
            List<Map<String, Object>> list = queryService.findAllFolders(userId);
            return R.ok(list);
        } catch (Exception e) {
            log.error("查询文件夹失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/recycle/list")
    public R<?>  getRecycleList(
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = queryService.findRecycleList(userId, pageNo, pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询回收站失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 侧栏入口计数（全部文件/最近使用/收藏/常用/我分享的/分享给我/回收站）。
     * 独立接口而不是塞进列表响应：侧栏在切换目录、搜索、翻页时都不该重新拉计数。
     */
    @GetMapping("/sidebar-counts")
    public R<?> getSidebarCounts() {
        try {
            String userId = LoginHelper.getUserIdStr();
            return R.ok(queryService.findSidebarCounts(userId));
        } catch (Exception e) {
            log.error("查询侧栏计数失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }
}
