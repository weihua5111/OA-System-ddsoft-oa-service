package org.flowengine.filemanager.web.filemanager;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileReadingRecordService;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileReadingRecordPO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotNull;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20260603-文件阅读记录 Controller
 */
@Slf4j
@Validated
@Tag(name = "文件阅读记录", description = "文件阅读记录相关接口")
@RestController
@RequestMapping("/fe/file/read")
public class FeFileReadingRecordController {

    private final FeFileReadingRecordService readingRecordService;

    public FeFileReadingRecordController(FeFileReadingRecordService readingRecordService) {
        this.readingRecordService = readingRecordService;
    }

    // ==================== 开始/结束阅读 ====================

    /**
     * 20260603-开始阅读记录
     *
     * @param fileId 文件ID
     * @param request HTTP请求
     * @return 开始阅读结果
     */
    @Operation(summary = "开始阅读", description = "开始阅读文件，记录阅读开始时间")
    @PostMapping("/start")
    public R<?> startReading(
            @Parameter(description = "文件ID", required = true)
            @RequestParam @NotNull(message = "文件ID不能为空") Long fileId,
            HttpServletRequest request) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            String userName = LoginHelper.getUsername();
            String ipAddress = getClientIp(request);
            String deviceType = getDeviceType(request);

            log.info("[开始阅读] userId={}, userName={}, fileId={}", userId, userName, fileId);

            Map<String, Object> result = readingRecordService.startReading(
                    userId, userName, fileId, ipAddress, deviceType);

            if ((Boolean) result.get("success")) {
                return R.ok(result);
            } else {
                return R.fail(result.get("message").toString());
            }
        } catch (Exception e) {
            log.error("[开始阅读] 失败: fileId={}", fileId, e);
            return R.fail("开始阅读失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-结束阅读记录
     *
     * @param recordId 阅读记录ID
     * @return 结束阅读结果
     */
    @Operation(summary = "结束阅读", description = "结束阅读文件，计算阅读时长")
    @PostMapping("/end")
    public R<?> endReading(
            @Parameter(description = "阅读记录ID", required = true)
            @RequestParam @NotNull(message = "阅读记录ID不能为空") Long recordId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            log.info("[结束阅读] userId={}, recordId={}", userId, recordId);

            Map<String, Object> result = readingRecordService.endReading(recordId, userId);

            if ((Boolean) result.get("success")) {
                // 格式化时长
                Object durationObj = result.get("readDuration");
                if (durationObj != null) {
                    result.put("readDurationText", FeFileReadingRecordService.formatDuration(
                            durationObj instanceof Integer ? (Integer) durationObj : Integer.parseInt(durationObj.toString())));
                }
                return R.ok(result);
            } else {
                return R.fail(result.get("message").toString());
            }
        } catch (Exception e) {
            log.error("[结束阅读] 失败: recordId={}", recordId, e);
            return R.fail("结束阅读失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-暂停阅读
     *
     * @param recordId 阅读记录ID
     * @return 暂停结果
     */
    @Operation(summary = "暂停阅读", description = "暂停阅读文件")
    @PostMapping("/pause")
    public R<?> pauseReading(
            @Parameter(description = "阅读记录ID", required = true)
            @RequestParam @NotNull(message = "阅读记录ID不能为空") Long recordId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Map<String, Object> result = readingRecordService.pauseReading(recordId, userId);

            if ((Boolean) result.get("success")) {
                return R.ok(result);
            } else {
                return R.fail(result.get("message").toString());
            }
        } catch (Exception e) {
            log.error("[暂停阅读] 失败: recordId={}", recordId, e);
            return R.fail("暂停阅读失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-继续阅读
     *
     * @param recordId 阅读记录ID
     * @return 继续阅读结果
     */
    @Operation(summary = "继续阅读", description = "继续阅读已暂停的文件")
    @PostMapping("/resume")
    public R<?> resumeReading(
            @Parameter(description = "阅读记录ID", required = true)
            @RequestParam @NotNull(message = "阅读记录ID不能为空") Long recordId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Map<String, Object> result = readingRecordService.resumeReading(recordId, userId);

            if ((Boolean) result.get("success")) {
                return R.ok(result);
            } else {
                return R.fail(result.get("message").toString());
            }
        } catch (Exception e) {
            log.error("[继续阅读] 失败: recordId={}", recordId, e);
            return R.fail("继续阅读失败: " + e.getMessage());
        }
    }

    // ==================== 阅读历史 ====================

    /**
     * 20260603-获取阅读历史
     *
     * @param fileId 文件ID（可选）
     * @param fileName 文件名（可选，用于模糊搜索）
     * @param startDate 开始日期（可选，格式：yyyy-MM-dd）
     * @param endDate 结束日期（可选，格式：yyyy-MM-dd）
     * @param pageNo 页码
     * @param pageSize 每页数量
     * @return 阅读历史列表
     */
    @Operation(summary = "获取阅读历史", description = "获取当前用户的阅读历史记录，支持分页和筛选")
    @GetMapping("/history")
    public R<?>  getReadingHistory(
            @Parameter(description = "文件ID（可选）")
            @RequestParam(required = false) Long fileId,
            @Parameter(description = "文件名（可选，用于模糊搜索）")
            @RequestParam(required = false) String fileName,
            @Parameter(description = "开始日期（可选，格式：yyyy-MM-dd）")
            @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期（可选，格式：yyyy-MM-dd）")
            @RequestParam(required = false) String endDate,
            @Parameter(description = "页码")
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @Parameter(description = "每页数量")
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            log.info("[获取阅读历史] userId={}, fileId={}, fileName={}", userId, fileId, fileName);

            Map<String, Object> result = readingRecordService.getReadingHistory(
                    userId, fileId, fileName, startDate, endDate, pageNo, pageSize);

            return R.ok(result);
        } catch (Exception e) {
            log.error("[获取阅读历史] 失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取最近阅读
     *
     * @param limit 数量限制
     * @return 最近阅读列表
     */
    @Operation(summary = "获取最近阅读", description = "获取当前用户最近阅读的文件列表")
    @GetMapping("/recent")
    public R<?>  getRecentReading(
            @Parameter(description = "数量限制")
            @RequestParam(required = false, defaultValue = "10") int limit) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            List<FeFileReadingRecordPO> result = readingRecordService.getRecentReading(userId, limit);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[获取最近阅读] 失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-删除阅读记录
     *
     * @param recordId 阅读记录ID
     * @return 删除结果
     */
    @Operation(summary = "删除阅读记录", description = "删除指定的阅读记录")
    @DeleteMapping("/record/{recordId}")
    public R<?>  deleteReadingRecord(
            @Parameter(description = "阅读记录ID", required = true)
            @PathVariable Long recordId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            boolean success = readingRecordService.deleteReadingRecord(recordId, userId);

            if (success) {
                Map<String, Object> result = new HashMap<>();
                result.put("success", true);
                result.put("message", "删除成功");
                return R.ok(result);
            } else {
                return R.fail("删除失败，记录不存在或无权删除");
            }
        } catch (Exception e) {
            log.error("[删除阅读记录] 失败: recordId={}", recordId, e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    // ==================== 阅读统计 ====================

    /**
     * 20260603-获取阅读统计
     *
     * @return 阅读统计数据
     */
    @Operation(summary = "获取阅读统计", description = "获取当前用户的阅读统计数据，包括总时长、阅读文件数、每日统计、类型统计")
    @GetMapping("/statistics")
    public R<?>  getReadingStatistics() {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            log.info("[获取阅读统计] userId={}", userId);

            Map<String, Object> statistics = readingRecordService.getUserReadingStatistics(userId);

            // 格式化总时长
            Object totalDurationObj = statistics.get("totalDuration");
            if (totalDurationObj != null) {
                statistics.put("totalDurationText", FeFileReadingRecordService.formatDuration(
                        totalDurationObj instanceof Integer ? (Integer) totalDurationObj : Integer.parseInt(totalDurationObj.toString())));
            }

            return R.ok(statistics);
        } catch (Exception e) {
            log.error("[获取阅读统计] 失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取文件阅读统计（管理端用）
     *
     * @param fileId 文件ID
     * @return 文件阅读统计数据
     */
    @Operation(summary = "获取文件阅读统计", description = "获取指定文件的阅读统计数据（管理端用）")
    @GetMapping("/statistics/file/{fileId}")
    public R<?>  getFileReadingStatistics(
            @Parameter(description = "文件ID", required = true)
            @PathVariable Long fileId) {
        try {
            Map<String, Object> statistics = readingRecordService.getFileReadingStatistics(fileId);
            return R.ok(statistics);
        } catch (Exception e) {
            log.error("[获取文件阅读统计] 失败: fileId={}", fileId, e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取文件的所有阅读记录（管理端用）
     *
     * @param fileId 文件ID
     * @param pageNo 页码
     * @param pageSize 每页数量
     * @return 文件阅读记录列表
     */
    @Operation(summary = "获取文件阅读记录列表", description = "获取指定文件的所有阅读记录（管理端用）")
    @GetMapping("/file/{fileId}/records")
    public R<?>  getFileReadingRecords(
            @Parameter(description = "文件ID", required = true)
            @PathVariable Long fileId,
            @Parameter(description = "页码")
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @Parameter(description = "每页数量")
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            Map<String, Object> result = readingRecordService.getFileReadingRecords(fileId, pageNo, pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[获取文件阅读记录] 失败: fileId={}", fileId, e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    // ==================== 工具方法 ====================

    /**
     * 获取客户端IP地址
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // 如果是多个IP，取第一个
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    /**
     * 获取设备类型
     */
    private String getDeviceType(HttpServletRequest request) {
        String userAgent = request.getHeader("User-Agent");
        if (userAgent == null) {
            return "unknown";
        }
        userAgent = userAgent.toLowerCase();
        if (userAgent.contains("mobile") || userAgent.contains("android") || userAgent.contains("iphone")) {
            return "mobile";
        } else if (userAgent.contains("tablet") || userAgent.contains("ipad")) {
            return "tablet";
        } else {
            return "desktop";
        }
    }
}
