package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeDataSelectorLogService;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeDataSelectorUserPO;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260603-数据选择器日志和用户管理 Controller
 * 对应j系统 HaoFileDataSelectorLogsController
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/data-selector")
public class FeDataSelectorLogController {

    private final FeDataSelectorLogService logService;

    public FeDataSelectorLogController(FeDataSelectorLogService logService) {
        this.logService = logService;
    }

    // ==================== 日志管理 ====================

    /**
     * 20260603-获取日志列表
     * GET /fe/file/data-selector/logs
     */
    @GetMapping("/logs")
    public R<Map<String, Object>> getLogsList(
            @RequestParam(required = false) Long selectorId,
            @RequestParam(required = false) String queryUserId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        try {
            Map<String, Object> result = logService.getLogsList(selectorId, queryUserId, keyword, startDate, endDate, pageNo, pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取日志列表失败", e);
            return R.fail("获取日志列表失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-删除日志
     * DELETE /fe/file/data-selector/logs/{logId}
     */
    @DeleteMapping("/logs/{logId}")
    public R<Boolean> deleteLog(@PathVariable Long logId) {
        try {
            boolean success = logService.deleteLog(logId);
            return R.ok(success);
        } catch (Exception e) {
            log.error("删除日志失败", e);
            return R.fail("删除日志失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-删除选择器的所有日志
     * DELETE /fe/file/data-selector/logs/selector/{selectorId}
     */
    @DeleteMapping("/logs/selector/{selectorId}")
    public R<Integer> deleteLogsBySelector(@PathVariable Long selectorId) {
        try {
            int count = logService.deleteLogsBySelector(selectorId);
            return R.ok(count);
        } catch (Exception e) {
            log.error("删除选择器日志失败", e);
            return R.fail("删除日志失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-清理过期日志
     * DELETE /fe/file/data-selector/logs/clean
     */
    @DeleteMapping("/logs/clean")
    public R<Integer> cleanOldLogs(@RequestParam(defaultValue = "30") int days) {
        try {
            int count = logService.cleanOldLogs(days);
            return R.ok(count);
        } catch (Exception e) {
            log.error("清理过期日志失败", e);
            return R.fail("清理失败: " + e.getMessage());
        }
    }

    // ==================== 用户授权管理 ====================

    /**
     * 20260603-获取选择器的授权用户列表
     * GET /fe/file/data-selector/users/{selectorId}
     */
    @GetMapping("/users/{selectorId}")
    public R<List<FeDataSelectorUserPO>> getUsersBySelector(@PathVariable Long selectorId) {
        try {
            List<FeDataSelectorUserPO> users = logService.getUsersBySelector(selectorId);
            return R.ok(users);
        } catch (Exception e) {
            log.error("获取授权用户列表失败", e);
            return R.fail("获取用户列表失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-查询用户有权限的选择器
     * GET /fe/file/data-selector/my-permissions
     */
    @GetMapping("/my-permissions")
    public R<List<Long>> getMyPermissions() {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            List<Long> selectors = logService.getSelectorsByUser(userId);
            return R.ok(selectors);
        } catch (Exception e) {
            log.error("获取权限列表失败", e);
            return R.fail("获取权限失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-检查用户是否有权限
     * GET /fe/file/data-selector/check-permission
     */
    @GetMapping("/check-permission")
    public R<Boolean> checkPermission(@RequestParam Long selectorId,
                                     @RequestParam(required = false) String userId) {
        try {
            String targetUserId = userId != null ? userId : String.valueOf(LoginHelper.getUserId());
            boolean hasPermission = logService.hasPermission(selectorId, targetUserId);
            return R.ok(hasPermission);
        } catch (Exception e) {
            log.error("检查权限失败", e);
            return R.fail("检查权限失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-添加授权用户
     * POST /fe/file/data-selector/users
     */
    @PostMapping("/users")
    public R<Long> addUser(@RequestBody Map<String, Object> params) {
        try {
            Long selectorId = Long.parseLong(params.get("selectorId").toString());
            String userId = params.get("userId").toString();
            String name = params.get("userName") != null ? params.get("userName").toString() : "";
            String deptId = params.get("deptId") != null ? params.get("deptId").toString() : "";
            String deptName = params.get("deptName") != null ? params.get("deptName").toString() : "";
            String autoAssign = params.get("autoAssign") != null ? params.get("autoAssign").toString() : "0";
            String createBy = LoginHelper.getUsername();

            FeDataSelectorUserPO result = logService.addUser(selectorId, userId, name, deptId, deptName, autoAssign, createBy);
            return R.ok(result.getId());
        } catch (Exception e) {
            log.error("添加授权用户失败", e);
            return R.fail("添加失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-批量添加授权用户
     * POST /fe/file/data-selector/users/batch
     */
    @PostMapping("/users/batch")
    public R<Integer> batchAddUsers(@RequestBody Map<String, Object> params) {
        try {
            Long selectorId = Long.parseLong(params.get("selectorId").toString());
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> usersList = (List<Map<String, Object>>) params.get("users");
            String userName = LoginHelper.getUsername();

            List<FeDataSelectorUserPO> users = usersList.stream()
                .map(m -> {
                    FeDataSelectorUserPO po = new FeDataSelectorUserPO();
                    po.setUserId(m.get("userId") != null ? m.get("userId").toString() : "");
                    po.setUserName(m.get("userName") != null ? m.get("userName").toString() : "");
                    po.setDeptId(m.get("deptId") != null ? m.get("deptId").toString() : "");
                    po.setDeptName(m.get("deptName") != null ? m.get("deptName").toString() : "");
                    po.setAutoAssign(m.get("autoAssign") != null ? m.get("autoAssign").toString() : "0");
                    return po;
                })
                .toList();

            int count = logService.batchAddUsers(selectorId, users, userName);
            return R.ok(count);
        } catch (Exception e) {
            log.error("批量添加授权用户失败", e);
            return R.fail("批量添加失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-删除授权用户
     * DELETE /fe/file/data-selector/users/{userRelId}
     */
    @DeleteMapping("/users/{userRelId}")
    public R<Boolean> deleteUser(@PathVariable Long userRelId) {
        try {
            boolean success = logService.deleteUser(userRelId);
            return R.ok(success);
        } catch (Exception e) {
            log.error("删除授权用户失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-删除选择器的所有授权用户
     * DELETE /fe/file/data-selector/users/selector/{selectorId}
     */
    @DeleteMapping("/users/selector/{selectorId}")
    public R<Integer> deleteUsersBySelector(@PathVariable Long selectorId) {
        try {
            int count = logService.deleteUsersBySelector(selectorId);
            return R.ok(count);
        } catch (Exception e) {
            log.error("删除授权用户失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }
}
