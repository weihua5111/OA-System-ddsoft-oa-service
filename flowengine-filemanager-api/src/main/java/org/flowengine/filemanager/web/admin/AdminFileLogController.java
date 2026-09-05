package org.flowengine.filemanager.web.admin;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileLogService;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileRecordPO;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * ✅ 20260604-100%对齐：文件日志管理兼容Controller
 * 与j系统API路径和返回结构100%一致
 *
 * j系统API路径：
 * - GET /admin/file_manager_log/getFileLog - 获取文件日志
 * - GET /admin/file_manager_log/getFolderLog - 获取目录日志
 *
 * j系统返回结构：直接返回数组 [{id, fileId, operationUser, operationType, operationDate, operationDetail}, ...]
 *
 * ✅ 20260604-100%对齐：日志类型标签
 * | type | 旧标签 | 新标签 |
 * | 1 | 读取/访问 | view |
 * | 2 | 下载 | download |
 * | 3 | 创建 | upload |
 * | 4 | 编辑 | edit |
 * | 5 | 更新/权限更新 | permission |
 * | 6 | 粘贴 | move |
 * | 7 | 删除 | delete |
 */
@Slf4j
@RestController
@RequestMapping("/admin/file_manager_log")
public class AdminFileLogController {

    private final FeFileLogService logService;

    public AdminFileLogController(FeFileLogService logService) {
        this.logService = logService;
    }

    /**
     * ✅ 20260604-100%对齐：查看日志文件
     * j系统API: GET /admin/file_manager_log/getFileLog
     * j系统参数: { fileId, type, pageSize: 100, pageNo: 1 }
     * j系统返回: 直接返回数组（不分页结构）
     */
    @GetMapping("/getFileLog")
    public R<?> getFileLog(@RequestParam String fileId,
                           @RequestParam(required = false) Integer type,
                           // ✅ 20260604-100%对齐：默认pageSize改为100（与j系统一致）
                           @RequestParam(required = false, defaultValue = "100") Integer pageSize,
                           @RequestParam(required = false, defaultValue = "1") Integer pageNo) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            // ✅ 20260604-100%对齐：传递type参数进行过滤
            List<Map<String, Object>> logs = logService.findFileLogs(Long.parseLong(fileId), userId, type, pageNo, pageSize);

            // ✅ 20260604-100%对齐：直接返回数组（与j系统一致，不返回分页结构）
            return R.ok(logs);
        } catch (Exception e) {
            log.error("获取文件日志失败", e);
            return R.fail("获取文件日志失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：获取文件夹层级日志
     * j系统API: GET /admin/file_manager_log/getFolderLog
     * j系统参数: { fileId?, type? }（fileId可为空，查询根目录）
     * j系统返回: 直接返回数组
     */
    @GetMapping("/getFolderLog")
    public R<?> getFolderLog(@RequestParam(required = false) String fileId,
                             // ✅ 20260604-100%对齐：添加type参数支持
                             @RequestParam(required = false) Integer type) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());

            List<Map<String, Object>> logs;
            if (fileId == null || fileId.isEmpty()) {
                // ✅ 20260604-100%对齐：查询根目录日志
                logs = logService.findRootLogs(type, userId);
            } else {
                logs = logService.findFolderLogs(Long.parseLong(fileId), type, userId);
            }

            // ✅ 20260604-100%对齐：直接返回数组（与j系统一致）
            return R.ok(logs);
        } catch (Exception e) {
            log.error("获取文件夹日志失败", e);
            return R.fail("获取文件夹日志失败: " + e.getMessage());
        }
    }

    /**
     * 添加文件日志
     * GET /admin/file_manager_log/addLogByFileId
     */
    @GetMapping("/addLogByFileId")
    public R<?>  addLogByFileId(@RequestParam String fileId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            String userName = LoginHelper.getUsername();
            logService.addLog(Long.parseLong(fileId), userId, userName, "查看", "用户查看了文件");
            return R.ok(true);
        } catch (Exception e) {
            log.error("添加日志失败", e);
            return R.fail("添加日志失败: " + e.getMessage());
        }
    }
}