package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeUserBrowseService;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

/**
 * 20260603-用户浏览足迹 Controller
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/browse")
public class FeUserBrowseController {

    private final FeUserBrowseService browseService;

    public FeUserBrowseController(FeUserBrowseService browseService) {
        this.browseService = browseService;
    }

    /**
     * 20260603-记录浏览足迹
     * POST /fe/file/browse/record
     *
     * @param browseType 浏览类型: file/folder/library
     * @param browseId  被浏览对象ID
     * @param request   HTTP请求（用于获取IP和UserAgent）
     */
    @PostMapping("/record")
    public R<?>  recordBrowse(@RequestParam String browseType,
                               @RequestParam Long browseId,
                               HttpServletRequest request) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            String ipAddress = getClientIp(request);
            String userAgent = request.getHeader("User-Agent");
            String deviceType = detectDeviceType(userAgent);

            Long browseRecordId = browseService.recordBrowse(userId, browseType, browseId, ipAddress, deviceType, userAgent);
            log.info("[浏览足迹] 记录成功: userId={}, browseType={}, browseId={}, browseRecordId={}",
                    userId, browseType, browseId, browseRecordId);
            return R.ok(browseRecordId);
        } catch (Exception e) {
            log.error("[浏览足迹] 记录失败", e);
            return R.fail("记录失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取浏览历史
     * GET /fe/file/browse/history
     *
     * @param browseType 浏览类型（可选）: file/folder/library
     * @param pageNo     页码，默认1
     * @param pageSize   每页条数，默认20
     */
    @GetMapping("/history")
    public R<?>  getBrowseHistory(
            @RequestParam(required = false) String browseType,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Map<String, Object> result = browseService.getBrowseHistory(userId, browseType, pageNo, pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[浏览足迹] 获取历史失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取最近浏览记录（去重显示）
     * GET /fe/file/browse/recent
     *
     * @param limit 条数，默认10
     */
    @GetMapping("/recent")
    public R<?>  getRecentBrowse(
            @RequestParam(defaultValue = "10") int limit) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            List<Map<String, Object>> result = browseService.getRecentBrowse(userId, limit);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[浏览足迹] 获取最近浏览失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-清除浏览历史
     * POST /fe/file/browse/clear
     *
     * @param browseType 浏览类型（可选），为空则清除所有
     */
    @PostMapping("/clear")
    public R<?>  clearBrowseHistory(@RequestParam(required = false) String browseType) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            if (browseType != null && !browseType.isEmpty()) {
                browseService.clearBrowseHistoryByType(userId, browseType);
                log.info("[浏览足迹] 清除指定类型成功: userId={}, browseType={}", userId, browseType);
            } else {
                browseService.clearBrowseHistory(userId);
                log.info("[浏览足迹] 清除全部成功: userId={}", userId);
            }
            return R.ok(true);
        } catch (Exception e) {
            log.error("[浏览足迹] 清除失败", e);
            return R.fail("清除失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-清除指定天数之前的浏览历史
     * POST /fe/file/browse/clear/old
     *
     * @param days 天数，默认30天
     */
    @PostMapping("/clear/old")
    public R<?>  clearOldBrowseHistory(@RequestParam(defaultValue = "30") int days) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            browseService.clearOldBrowseHistory(userId, days);
            log.info("[浏览足迹] 清除旧记录成功: userId={}, days={}", userId, days);
            return R.ok(true);
        } catch (Exception e) {
            log.error("[浏览足迹] 清除旧记录失败", e);
            return R.fail("清除失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取浏览统计
     * GET /fe/file/browse/stats
     */
    @GetMapping("/stats")
    public R<?>  getBrowseStats() {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Map<String, Object> result = browseService.getBrowseStats(userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[浏览足迹] 获取统计失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-更新浏览时长
     * POST /fe/file/browse/duration
     *
     * @param browseId 浏览记录ID
     * @param duration 浏览时长(秒)
     */
    @PostMapping("/duration")
    public R<?>  updateBrowseDuration(@RequestParam Long browseId,
                                          @RequestParam Integer duration) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Boolean result = browseService.updateBrowseDuration(browseId, duration, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[浏览足迹] 更新浏览时长失败", e);
            return R.fail("更新失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取客户端IP地址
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
        // 多级代理时取第一个IP
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    /**
     * 20260603-根据UserAgent检测设备类型
     */
    private String detectDeviceType(String userAgent) {
        if (userAgent == null || userAgent.isEmpty()) {
            return "pc";
        }
        String ua = userAgent.toLowerCase();
        if (ua.contains("mobile") || ua.contains("android") || ua.contains("iphone")) {
            if (ua.contains("ipad") || ua.contains("tablet")) {
                return "tablet";
            }
            return "mobile";
        }
        return "pc";
    }
}
