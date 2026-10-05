package org.flowengine.filemanager.web.admin;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileOperationService;
import org.flowengine.filemanager.application.filemanager.service.FeFileQueryService;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerPO;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * 20260407-文件删除管理兼容Controller
 * 兼容j前端API路径：/admin/file_manager_del/*
 */
@Slf4j
@RestController
@RequestMapping("/admin/file_manager_del")
public class AdminFileDeleteController {

    private final FeFileOperationService operationService;
    private final FeFileQueryService queryService;
    private final FeFileManagerMapper fileManagerMapper;

    public AdminFileDeleteController(FeFileOperationService operationService,
                                    FeFileQueryService queryService,
                                    FeFileManagerMapper fileManagerMapper) {
        this.operationService = operationService;
        this.queryService = queryService;
        this.fileManagerMapper = fileManagerMapper;
    }

    /**
     * 文件/文件夹删除（移入回收站）
     * POST /admin/file_manager_del/delToRecycle
     * ✅ 20260604-已对齐：实现移动到回收站功能
     */
    @PostMapping("/delToRecycle")
    public R<?> delToRecycle(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());

            @SuppressWarnings("unchecked")
            List<String> paths = (List<String>) params.get("path");
            if (paths == null || paths.isEmpty()) {
                return R.fail("请选择要删除的文件");
            }

            // 将路径转换为文件ID并移动到回收站
            // 一次取回全部路径对应的文件，替代逐个 selectByFileHref（原本 N 次查询）；
            // 同一路径命中多条时取第一条，与单条查询的 LIMIT 1 一致。
            // 开发时间：2026-10-05
            // 作者：chenweihua
            List<FeFileManagerPO> files = fileManagerMapper.selectByFileHrefs(paths);
            Map<String, FeFileManagerPO> fileByHref = new HashMap<>();
            if (files != null) {
                for (FeFileManagerPO po : files) {
                    if (po != null && po.getFileHref() != null) {
                        fileByHref.putIfAbsent(po.getFileHref(), po);
                    }
                }
            }
            List<Long> fileIds = new ArrayList<>();
            for (String path : paths) {
                var file = fileByHref.get(path);
                if (file != null && !"1".equals(file.getRecycleFlag())) {
                    fileIds.add(file.getId());
                }
            }

            if (fileIds.isEmpty()) {
                return R.fail("没有找到可删除的文件");
            }

            // 调用移动到回收站服务
            operationService.moveToRecycle(fileIds, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("移动到回收站失败", e);
            return R.fail("移动到回收站失败: " + e.getMessage());
        }
    }

    /**
     * 获取回收站文件列表（支持分页）
     * GET /admin/file_manager_del/getRecycleList
     * ✅ 20260604-已对齐：支持分页参数
     */
    @GetMapping("/getRecycleList")
    public R<?> getRecycleList(
            @RequestParam(value = "pageNo", defaultValue = "1") int pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Map<String, Object> result = queryService.findRecycleList(userId, pageNo, pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取回收站失败", e);
            return R.fail("获取回收站失败: " + e.getMessage());
        }
    }

    /**
     * 恢复回收站文件
     * POST /admin/file_manager_del/restoreRecycle
     * ✅ 20260604-100%对齐：参数使用 {fileId: string[]}
     */
    @PostMapping("/restoreRecycle")
    public R<?> restoreRecycle(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            
            @SuppressWarnings("unchecked")
            List<String> fileIdList = (List<String>) params.get("fileId");
            if (fileIdList == null || fileIdList.isEmpty()) {
                return R.fail("请选择要还原的文件");
            }
            
            List<Long> ids = new ArrayList<>();
            for (String id : fileIdList) {
                ids.add(Long.parseLong(id));
            }
            
            operationService.restoreFromRecycle(ids, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("还原文件失败", e);
            return R.fail("还原文件失败: " + e.getMessage());
        }
    }

    /**
     * 从回收站彻底删除文件
     * POST /admin/file_manager_del/deleteRecycle
     * ✅ 20260604-100%对齐：参数使用 {fileId: string[]}
     */
    @PostMapping("/deleteRecycle")
    public R<?> deleteRecycle(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());

            @SuppressWarnings("unchecked")
            List<String> fileIdList = (List<String>) params.get("fileId");
            if (fileIdList == null || fileIdList.isEmpty()) {
                return R.fail("请选择要删除的文件");
            }

            List<Long> ids = new ArrayList<>();
            for (String id : fileIdList) {
                ids.add(Long.parseLong(id));
            }

            operationService.permanentDelete(ids, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("彻底删除文件失败", e);
            return R.fail("彻底删除文件失败: " + e.getMessage());
        }
    }

    /**
     * 清空回收站（全部删除）
     * DELETE /admin/file_manager_del/emptyRecycle
     * ✅ 20260604-已对齐：清空回收站功能
     */
    @DeleteMapping("/emptyRecycle")
    public R<?> emptyRecycle() {
        try {
            Long loginUserId = LoginHelper.getUserId();
            String userId = String.valueOf(loginUserId);
            // 判断是否为管理员（用户ID为1）
            boolean isAdmin = loginUserId != null && loginUserId == 1L;
            int deletedCount = operationService.emptyRecycle(userId, isAdmin);
            return R.ok(deletedCount);
        } catch (Exception e) {
            log.error("清空回收站失败", e);
            return R.fail("清空回收站失败: " + e.getMessage());
        }
    }
}