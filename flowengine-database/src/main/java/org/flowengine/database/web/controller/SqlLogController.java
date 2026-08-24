package org.flowengine.database.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.database.domain.entity.SqlExecuteLog;
import org.flowengine.database.service.ISqlLogService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * SQL执行日志控制器
 *
 * <p>提供SQL执行日志的查询和清理功能。
 *
 * @author 陈伟华
 */
@Slf4j
@RestController
@RequestMapping("/database/log")
@RequiredArgsConstructor
public class SqlLogController {

    private final ISqlLogService sqlLogService;

    /**
     * 获取SQL执行历史
     */
    @SaCheckPermission("database:log:query")
    @GetMapping("/history")
    public R<List<SqlExecuteLog>> getHistory(@RequestParam(required = false) Long connectionId,
                                             @RequestParam(required = false) Integer limit) {
        try {
            List<SqlExecuteLog> history;
            if (connectionId != null) {
                history = sqlLogService.getByConnectionId(connectionId, limit);
            } else {
                history = sqlLogService.getRecent(limit);
            }
            return R.ok(history);
        } catch (Exception e) {
            log.error("获取历史记录失败: {}", e.getMessage());
            return R.fail("获取历史记录失败: " + e.getMessage());
        }
    }

    /**
     * 获取失败的执行记录
     */
    @SaCheckPermission("database:log:query")
    @GetMapping("/failed")
    public R<List<SqlExecuteLog>> getFailedHistory(@RequestParam(required = false) Integer limit) {
        try {
            return R.ok(sqlLogService.getFailed(limit));
        } catch (Exception e) {
            log.error("获取失败记录失败: {}", e.getMessage());
            return R.fail("获取失败记录失败: " + e.getMessage());
        }
    }

    /**
     * 获取用户执行历史
     */
    @SaCheckPermission("database:log:query")
    @GetMapping("/user/{userId}")
    public R<List<SqlExecuteLog>> getUserHistory(@PathVariable Long userId,
                                                   @RequestParam(required = false) Integer limit) {
        try {
            return R.ok(sqlLogService.getByUserId(userId, limit));
        } catch (Exception e) {
            log.error("获取用户历史记录失败: {}", e.getMessage());
            return R.fail("获取用户历史记录失败: " + e.getMessage());
        }
    }

    /**
     * 获取当前用户执行历史
     */
    @SaCheckPermission("database:log:query")
    @GetMapping("/user/current")
    public R<List<SqlExecuteLog>> getCurrentUserHistory(@RequestParam(required = false) Integer limit) {
        try {
            Long userId = getCurrentUserId();
            return R.ok(sqlLogService.getByUserId(userId, limit));
        } catch (Exception e) {
            log.error("获取用户历史记录失败: {}", e.getMessage());
            return R.fail("获取用户历史记录失败: " + e.getMessage());
        }
    }

    /**
     * 统计连接执行次数
     */
    @SaCheckPermission("database:log:query")
    @GetMapping("/count/{connectionId}")
    public R<Long> countExecutions(@PathVariable Long connectionId,
                                    @RequestParam(defaultValue = "30") Integer days) {
        try {
            return R.ok(sqlLogService.countByConnectionId(connectionId, days));
        } catch (Exception e) {
            log.error("统计执行次数失败: {}", e.getMessage());
            return R.fail("统计执行次数失败: " + e.getMessage());
        }
    }

    /**
     * 清理过期日志
     */
    @SaCheckPermission("database:log:remove")
    @DeleteMapping("/clean")
    public R<Void> cleanExpiredLogs(@RequestParam(required = false) Long connectionId,
                                     @RequestParam(defaultValue = "90") Integer days) {
        try {
            int deleted = sqlLogService.cleanExpired(connectionId, days);
            return R.ok("成功清理 " + deleted + " 条记录", null);
        } catch (Exception e) {
            log.error("清理过期日志失败: {}", e.getMessage());
            return R.fail("清理过期日志失败: " + e.getMessage());
        }
    }

    /**
     * 删除单条历史记录
     */
    @SaCheckPermission("database:log:remove")
    @DeleteMapping("/{id}")
    public R<Void> deleteHistory(@PathVariable Long id) {
        try {
            boolean result = sqlLogService.removeById(id);
            return result ? R.ok() : R.fail("删除失败");
        } catch (Exception e) {
            log.error("删除历史记录失败: {}", e.getMessage());
            return R.fail("删除历史记录失败: " + e.getMessage());
        }
    }

    /**
     * 获取当前用户ID
     */
    private Long getCurrentUserId() {
        try {
            Object loginId = cn.dev33.satoken.stp.StpUtil.getLoginId();
            if (loginId instanceof Long) {
                return (Long) loginId;
            }
            if (loginId instanceof Integer) {
                return ((Integer) loginId).longValue();
            }
            if (loginId instanceof String) {
                try {
                    return Long.parseLong((String) loginId);
                } catch (NumberFormatException e) {
                    return 0L;
                }
            }
            return 0L;
        } catch (Exception e) {
            return 0L;
        }
    }
}
