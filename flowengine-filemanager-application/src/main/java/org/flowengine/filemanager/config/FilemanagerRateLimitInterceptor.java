package org.flowengine.filemanager.config;

import io.github.resilience4j.ratelimiter.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;

/**
 * 20261115-chenweihua：P1-07 文件管理限流接线。
 *
 * <p>{@link FilemanagerRateLimiterConfig} 早已定义 query/upload/download/delete/preview/folder/common
 * 七个 Resilience4j 限流器 Bean，但<b>全模块零注入</b>，限流从未生效。本拦截器是唯一的接线点
 * （规范「耦合收在单一明确的接口边界」）：按请求路径类别选取对应限流器，acquirePermission 失败即 429。</p>
 *
 * <p>开关：flowengine.filemanager.ratelimiter.enabled（默认 true）。关闭时直接放行。</p>
 */
@Slf4j
@Component
public class FilemanagerRateLimitInterceptor implements HandlerInterceptor {

    private final RateLimiter queryLimiter;
    private final RateLimiter uploadLimiter;
    private final RateLimiter downloadLimiter;
    private final RateLimiter deleteLimiter;
    private final RateLimiter previewLimiter;
    private final RateLimiter folderLimiter;
    private final RateLimiter commonLimiter;
    private final boolean enabled;

    public FilemanagerRateLimitInterceptor(@Qualifier("filemanagerQueryLimiter") RateLimiter queryLimiter,
                                           @Qualifier("filemanagerUploadLimiter") RateLimiter uploadLimiter,
                                           @Qualifier("filemanagerDownloadLimiter") RateLimiter downloadLimiter,
                                           @Qualifier("filemanagerDeleteLimiter") RateLimiter deleteLimiter,
                                           @Qualifier("filemanagerPreviewLimiter") RateLimiter previewLimiter,
                                           @Qualifier("filemanagerFolderLimiter") RateLimiter folderLimiter,
                                           @Qualifier("filemanagerCommonLimiter") RateLimiter commonLimiter,
                                           @Value("${flowengine.filemanager.ratelimiter.enabled:true}") boolean enabled) {
        this.queryLimiter = queryLimiter;
        this.uploadLimiter = uploadLimiter;
        this.downloadLimiter = downloadLimiter;
        this.deleteLimiter = deleteLimiter;
        this.previewLimiter = previewLimiter;
        this.folderLimiter = folderLimiter;
        this.commonLimiter = commonLimiter;
        this.enabled = enabled;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (!enabled) {
            return true;
        }
        RateLimiter limiter = pickLimiter(request.getRequestURI());
        if (limiter.acquirePermission()) {
            return true;
        }
        log.warn("[文件管理限流] 触发限流: uri={}, limiter={}", request.getRequestURI(), limiter.getName());
        response.setStatus(429);
        response.setContentType("application/json;charset=UTF-8");
        response.getOutputStream().write(
                "{\"code\":\"429\",\"msg\":\"请求过于频繁，请稍后再试\",\"data\":null}".getBytes(StandardCharsets.UTF_8));
        return false;
    }

    /**
     * 按路径类别选限流器。顺序敏感：先匹配更具体的 upload/download/delete/preview/folder，其余归 query。
     */
    private RateLimiter pickLimiter(String uri) {
        if (uri.contains("/slice/") || uri.contains("/upload")) {
            return uploadLimiter;
        }
        if (uri.contains("/download") || uri.contains("/thumbnail")) {
            return downloadLimiter;
        }
        if (uri.contains("/delete") || uri.contains("/recycle")) {
            return deleteLimiter;
        }
        if (uri.contains("/preview") || uri.contains("/office")) {
            return previewLimiter;
        }
        if (uri.contains("/folder") || uri.contains("/move") || uri.contains("/rename") || uri.contains("/copy")) {
            return folderLimiter;
        }
        if (uri.contains("/auth") || uri.contains("/share") || uri.contains("/log") || uri.contains("/version")) {
            return commonLimiter;
        }
        return queryLimiter;
    }
}