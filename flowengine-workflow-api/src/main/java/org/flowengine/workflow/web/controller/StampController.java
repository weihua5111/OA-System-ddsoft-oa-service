package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.StampApplicationService;
import org.flowengine.workflow.application.workflow.vo.StampVO;
import org.flowengine.workflow.infrastructure.oss.IOssUploadService;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * 印章管理控制器- 基于DDD架构的印章CRUD
 *
 * API前缀: /workflow/stamp/v2
 * 提供完整的印章管理功能
 *
 * 功能:
 * - 印章列表查询
 * - 印章详情
 * - 印章创建
 * - 印章更新
 * - 印章删除
 * - 默认印章设置
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/stamp/v2")
@Tag(name = "印章管理v2", description = "基于DDD架构的印章管理接口")
public class StampController {

    private final StampApplicationService stampApplicationService;
    private final IOssUploadService ossUploadService;

    /**
     * 获取当前用户的印章列表
     */
    @GetMapping("/list")
    @RateLimiter(name = "workflowStampLimiter")
    @Operation(summary = "获取印章列表", description = "获取当前用户的印章列表")
    @SaCheckPermission("workflow:stamp:query")
    public R<List<StampVO>> getStampList(
            @Parameter(description = "用户ID") @RequestParam Long userId,
            @Parameter(description = "印章类型") @RequestParam(required = false) String stampType) {
        log.info("获取印章列表: userId={}, stampType={}", userId, stampType);

        List<StampVO> stamps = stampApplicationService.getUserStamps(userId);

        // 如果指定了类型，进行过滤
        if (stampType != null && !stampType.isEmpty()) {
            stamps = stamps.stream()
                    .filter(s -> stampType.equals(s.getStampType()))
                    .toList();
        }

        return R.ok(stamps);
    }

    /**
     * 获取印章详情
     */
    @GetMapping("/{id}")
    @RateLimiter(name = "workflowStampLimiter")
    @Operation(summary = "获取印章详情", description = "根据ID获取印章详情")
    @SaCheckPermission("workflow:stamp:query")
    public R<StampVO> getStampDetail(
            @Parameter(description = "印章ID") @PathVariable Long id) {
        log.info("获取印章详情: id={}", id);
        StampVO stamp = stampApplicationService.getStampById(id);
        if (stamp == null) {
            return R.fail("印章不存在");
        }
        return R.ok(stamp);
    }

    /**
     * 获取用户默认印章
     */
    @GetMapping("/default")
    @RateLimiter(name = "workflowStampLimiter")
    @Operation(summary = "获取默认印章", description = "获取用户的默认印章")
    @SaCheckPermission("workflow:stamp:query")
    public R<StampVO> getDefaultStamp(
            @Parameter(description = "用户ID") @RequestParam Long userId) {
        log.info("获取默认印章: userId={}", userId);
        StampVO stamp = stampApplicationService.getDefaultStamp(userId);
        return R.ok(stamp);
    }

    /**
     * 创建印章
     */
    @PostMapping
    @RateLimiter(name = "workflowStampLimiter")
    @Operation(summary = "创建印章", description = "创建新的印章")
    @SaCheckPermission("workflow:stamp:edit")
    public R<Long> createStamp(@RequestBody StampCreateRequest request) {
        log.info("创建印章: userId={}, stampName={}", request.getUserId(), request.getStampName());

        // 校验名称是否已存在
        if (stampApplicationService.checkStampNameExists(request.getUserId(), request.getStampName(), null)) {
            return R.fail("印章名称已存在");
        }

        Long id = stampApplicationService.createStamp(
                StampApplicationService.StampCreateRequest.builder()
                        .userId(request.getUserId())
                        .stampName(request.getStampName())
                        .stampPath(request.getStampPath())
                        .stampType(request.getStampType())
                        .isDefault(request.getIsDefault())
                        .width(request.getWidth())
                        .height(request.getHeight())
                        .build()
        );

        return R.ok(id);
    }

    /**
     * 上传印章图片
     */
    @PostMapping("/upload")
    @RateLimiter(name = "workflowStampLimiter")
    @Operation(summary = "上传印章图片", description = "上传印章图片并创建印章记录")
    @SaCheckPermission("workflow:stamp:edit")
    public R<Long> uploadStamp(
            @RequestParam("name") String name,
            @RequestParam("type") String type,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "isDefault", required = false, defaultValue = "false") Boolean isDefault,
            @RequestParam(value = "width", required = false) Integer width,
            @RequestParam(value = "height", required = false) Integer height) {
        try {
            long start = System.currentTimeMillis();

            String originalFilename = file.getOriginalFilename();
            if (originalFilename == null || originalFilename.isBlank()) {
                return R.fail("文件名不能为空");
            }
            String relativePath = "stamps/" + System.currentTimeMillis() + "_" + originalFilename;
            // 走统一OSS上传服务，禁止“模拟上传路径”导致的假可用。
            String stampPath = ossUploadService.upload(file.getBytes(), relativePath, originalFilename);

            Long userId = 1L; // 从上下文获取当前用户ID

            // 校验名称是否已存在
            if (stampApplicationService.checkStampNameExists(userId, name, null)) {
                return R.fail("印章名称已存在");
            }

            Long stampId = stampApplicationService.createStamp(
                    StampApplicationService.StampCreateRequest.builder()
                            .userId(userId)
                            .stampName(name)
                            .stampPath(stampPath)
                            .stampType(type)
                            .isDefault(isDefault)
                            .width(width)
                            .height(height)
                            .build()
            );

            log.info("[Performance] StampUpload API, cost={}ms", System.currentTimeMillis() - start);
            return R.ok(stampId);

        } catch (Exception e) {
            log.error("印章上传失败", e);
            return R.fail(500, "印章上传失败: " + e.getMessage());
        }
    }

    /**
     * 更新印章
     */
    @PutMapping("/{id}")
    @RateLimiter(name = "workflowStampLimiter")
    @Operation(summary = "更新印章", description = "更新印章信息")
    @SaCheckPermission("workflow:stamp:edit")
    public R<Void> updateStamp(
            @Parameter(description = "印章ID") @PathVariable Long id,
            @RequestBody StampUpdateRequest request) {
        log.info("更新印章: id={}", id);

        StampVO existingStamp = stampApplicationService.getStampById(id);
        if (existingStamp == null) {
            return R.fail("印章不存在");
        }

        // 校验名称是否已存在（排除自己）
        if (stampApplicationService.checkStampNameExists(existingStamp.getUserId(), request.getStampName(), id)) {
            return R.fail("印章名称已存在");
        }

        stampApplicationService.updateStamp(
                StampApplicationService.StampUpdateRequest.builder()
                        .id(id)
                        .stampName(request.getStampName())
                        .stampPath(request.getStampPath())
                        .stampType(request.getStampType())
                        .isDefault(request.getIsDefault())
                        .width(request.getWidth())
                        .height(request.getHeight())
                        .build()
        );

        return R.ok();
    }

    /**
     * 删除印章
     */
    @DeleteMapping("/{id}")
    @RateLimiter(name = "workflowStampLimiter")
    @Operation(summary = "删除印章", description = "删除指定的印章")
    @SaCheckPermission("workflow:stamp:edit")
    public R<Void> deleteStamp(
            @Parameter(description = "印章ID") @PathVariable Long id,
            @Parameter(description = "用户ID") @RequestParam Long userId) {
        log.info("删除印章: id={}, userId={}", id, userId);

        try {
            stampApplicationService.deleteStamp(id, userId);
            return R.ok();
        } catch (RuntimeException e) {
            return R.fail(e.getMessage());
        }
    }

    /**
     * 设置默认印章
     */
    @PutMapping("/{id}/default")
    @RateLimiter(name = "workflowStampLimiter")
    @Operation(summary = "设置默认印章", description = "将指定印章设为默认印章")
    @SaCheckPermission("workflow:stamp:edit")
    public R<Void> setDefaultStamp(
            @Parameter(description = "印章ID") @PathVariable Long id,
            @Parameter(description = "用户ID") @RequestParam Long userId) {
        log.info("设置默认印章: id={}, userId={}", id, userId);

        try {
            stampApplicationService.setDefaultStamp(id, userId);
            return R.ok();
        } catch (RuntimeException e) {
            return R.fail(e.getMessage());
        }
    }

    /**
     * 批量删除印章
     */
    @PostMapping("/batch-delete")
    @RateLimiter(name = "workflowStampLimiter")
    @Operation(summary = "批量删除印章", description = "批量删除指定的印章")
    @SaCheckPermission("workflow:stamp:edit")
    public R<Integer> batchDeleteStamps(@RequestBody BatchDeleteRequest request) {
        log.info("批量删除印章: ids={}, userId={}", request.getIds(), request.getUserId());

        int count = stampApplicationService.batchDeleteStamps(request.getIds(), request.getUserId());
        return R.ok(count);
    }

    // ==================== 请求DTO ====================

    @lombok.Data
    public static class StampCreateRequest {
        private Long userId;
        private String stampName;
        private String stampPath;
        private String stampType;
        private Boolean isDefault;
        private Integer width;
        private Integer height;
    }

    @lombok.Data
    public static class StampUpdateRequest {
        private String stampName;
        private String stampPath;
        private String stampType;
        private Boolean isDefault;
        private Integer width;
        private Integer height;
    }

    @lombok.Data
    public static class BatchDeleteRequest {
        private List<Long> ids;
        private Long userId;
    }
}
