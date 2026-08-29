package org.flowengine.filemanager.web.filemanager;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileLogService;
import org.flowengine.filemanager.application.filemanager.service.FeFileQueryService;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20260428-文件日志 Controller (FE端)
 * 提供文件下载日志记录、文库搜索、树形目录等接口
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/logs")
@Tag(name = "文件日志与搜索", description = "文件下载日志、文库内搜索、树形目录接口")
public class FeFileLogController {

    private final FeFileLogService logService;
    private final FeFileQueryService queryService;

    public FeFileLogController(FeFileLogService logService, FeFileQueryService queryService) {
        this.logService = logService;
        this.queryService = queryService;
    }

    /**
     * 20260428-记录文件下载日志并返回下载URL
     * POST /fe/file/log/download
     *
     * @param fileId 文件ID（必填）
     * @param ip 下载者IP（可选）
     * @param device 设备信息（可选）
     * @param request HTTP请求（用于获取IP）
     * @return 下载URL
     */
    @PostMapping("/log/download")
    @Operation(summary = "记录下载日志", description = "记录文件下载日志，同时返回下载链接")
    public R<?>  recordDownload(
            @Parameter(description = "文件ID", required = true) @RequestParam Long fileId,
            @Parameter(description = "下载者IP") @RequestParam(required = false) String ip,
            @Parameter(description = "设备信息") @RequestParam(required = false) String device,
            HttpServletRequest request) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            String userName = LoginHelper.getUsername();

            // 如果未传入IP，从请求中获取
            if (ip == null || ip.isEmpty()) {
                ip = getClientIp(request);
            }

            // 记录下载日志并获取下载URL
            String downloadUrl = logService.recordDownloadAndGetUrl(fileId, userId, userName, ip, device);

            Map<String, Object> result = new HashMap<>();
            result.put("downloadUrl", downloadUrl);
            result.put("fileId", fileId);

            log.info("下载日志记录成功: fileId={}, userId={}, ip={}", fileId, userId, ip);
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            log.warn("记录下载日志失败: {}", e.getMessage());
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("记录下载日志异常: fileId={}", fileId, e);
            return R.fail("记录下载日志失败: " + e.getMessage());
        }
    }

    /**
     * 20260428-文库内搜索文件
     * GET /fe/file/library/search
     *
     * @param libraryId 文库ID（必填）
     * @param keyword 搜索关键词（必填）
     * @param pageNo 页码
     * @param pageSize 每页条数
     * @return 分页搜索结果
     */
    @GetMapping("/library/search")
    @Operation(summary = "文库内搜索", description = "在指定文库内按文件名关键词搜索文件，支持分页")
    public R<?>  searchInLibrary(
            @Parameter(description = "文库ID", required = true) @RequestParam Long libraryId,
            @Parameter(description = "搜索关键词", required = true) @RequestParam String keyword,
            @Parameter(description = "页码") @RequestParam(required = false, defaultValue = "1") Integer pageNo,
            @Parameter(description = "每页条数") @RequestParam(required = false, defaultValue = "20") Integer pageSize) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());

            if (keyword == null || keyword.trim().isEmpty()) {
                return R.fail("搜索关键词不能为空");
            }

            Map<String, Object> result = queryService.searchInLibrary(
                    libraryId, keyword.trim(), userId, pageNo, pageSize);

            log.info("文库搜索成功: libraryId={}, keyword={}, total={}",
                    libraryId, keyword, result.get("total"));
            return R.ok(result);
        } catch (Exception e) {
            log.error("文库搜索异常: libraryId={}, keyword={}", libraryId, keyword, e);
            return R.fail("搜索失败: " + e.getMessage());
        }
    }

    /**
     * 20260428-获取树形目录
     * POST /fe/file/tree
     *
     * @param parentId 父目录ID（可选，null表示获取整棵树）
     * @param recursive 是否递归获取子目录
     * @return 树形结构文件列表
     */
    @PostMapping("/tree")
    @Operation(summary = "获取树形目录", description = "获取文件树形目录结构，支持递归获取子目录")
    public R<?>  getFileTree(
            @Parameter(description = "父目录ID") @RequestParam(required = false) Long parentId,
            @Parameter(description = "是否递归获取子目录") @RequestParam(required = false, defaultValue = "true") Boolean recursive) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());

            List<Map<String, Object>> tree;
            if (parentId == null) {
                // 获取整棵树（根目录）
                tree = queryService.getRootTree(userId);
            } else {
                // 获取指定目录的树
                tree = queryService.getFileTree(parentId, userId, recursive);
            }

            log.info("获取树形目录成功: parentId={}, recursive={}, count={}",
                    parentId, recursive, tree.size());
            return R.ok(tree);
        } catch (Exception e) {
            log.error("获取树形目录异常: parentId={}", parentId, e);
            return R.fail("获取树形目录失败: " + e.getMessage());
        }
    }

    /**
     * 20260428-获取客户端真实IP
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
        // 多个代理的情况，取第一个IP
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
