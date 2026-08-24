package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.application.im.service.ImTopLeftCornerApplicationService;
import org.flowengine.im.domain.model.aggregate.ImTopLeftCorner;
import org.flowengine.im.domain.model.value.CornerPosition;
import org.flowengine.im.domain.model.value.UrlType;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * ImTopLeftCorner Controller
 *
 * REST API for corner UI customization
 * Path: /fe/im/corner/*
 *
 * @author 陈伟华
 */
@Slf4j
@Tag(name = "IM Corner UI API", description = "Corner UI customization API")
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/corner")
public class ImTopLeftCornerController {

    private final ImTopLeftCornerApplicationService cornerService;

    /**
     * Get my corners list
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "Get my corners", description = "Get all corners for current user")
    public R<List<ImTopLeftCorner>> getMyCorners(
            @Parameter(description = "Current user ID") @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        try {
            List<ImTopLeftCorner> corners = cornerService.getMyCorners(userId);
            return R.ok(corners);
        } catch (Exception e) {
            log.error("Failed to get corners: {}", e.getMessage());
            return R.fail("Failed to get corners");
        }
    }

    /**
     * Get corner by ID
     */
    @SaCheckLogin
    @GetMapping("/{id}")
    @Operation(summary = "Get corner by ID", description = "Get corner details by ID")
    public R<ImTopLeftCorner> getById(
            @Parameter(description = "Corner ID") @PathVariable Long id) {
        try {
            ImTopLeftCorner corner = cornerService.getById(id);
            if (corner == null) {
                return R.fail("Corner not found");
            }
            return R.ok(corner);
        } catch (Exception e) {
            log.error("Failed to get corner: {}", e.getMessage());
            return R.fail("Failed to get corner");
        }
    }

    /**
     * Get active corners (for frontend polling)
     */
    @SaCheckLogin
    @GetMapping("/active")
    @Operation(summary = "Get active corners", description = "Get currently active corners for current user")
    public R<List<ImTopLeftCorner>> getActiveCorners(
            @Parameter(description = "Current user ID") @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        try {
            List<ImTopLeftCorner> corners = cornerService.getActiveCorners(userId);
            return R.ok(corners);
        } catch (Exception e) {
            log.error("Failed to get active corners: {}", e.getMessage());
            return R.fail("Failed to get active corners");
        }
    }

    /**
     * Get corners with pagination
     */
    @SaCheckLogin
    @GetMapping("/page")
    @Operation(summary = "Get corners page", description = "Get corners with pagination")
    public R<IPage<ImTopLeftCorner>> getCornersPage(
            @Parameter(description = "Current user ID") @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @Parameter(description = "Page number") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "10") int size) {
        try {
            IPage<ImTopLeftCorner> corners = cornerService.getCornersPage(userId, page, size);
            return R.ok(corners);
        } catch (Exception e) {
            log.error("Failed to get corners page: {}", e.getMessage());
            return R.fail("Failed to get corners page");
        }
    }

    /**
     * Create corner
     */
    @SaCheckLogin
    @PostMapping
    @Operation(summary = "Create corner", description = "Create new corner configuration")
    public R<ImTopLeftCorner> create(
            @RequestBody CreateCornerRequest request,
            @Parameter(description = "Current user ID") @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        try {
            ImTopLeftCorner corner = ImTopLeftCorner.create(
                    userId,
                    request.cornerName(),
                    request.photo(),
                    CornerPosition.fromCode(request.cornerPosition()),
                    UrlType.fromCode(request.urlType()),
                    request.cornerUrl(),
                    request.urlContent(),
                    request.cornerOrder()
            );
            if (request.isEnabled() != null) {
                corner.setIsEnabled(request.isEnabled());
            }
            if (request.showCondition() != null) {
                corner.setShowCondition(request.showCondition());
            }
            if (request.startTime() != null) {
                corner.setStartTime(request.startTime());
            }
            if (request.endTime() != null) {
                corner.setEndTime(request.endTime());
            }
            ImTopLeftCorner created = cornerService.create(corner, userId != null ? userId.toString() : null);
            return R.ok(created);
        } catch (Exception e) {
            log.error("Failed to create corner: {}", e.getMessage());
            return R.fail("Failed to create corner");
        }
    }

    /**
     * Update corner
     */
    @SaCheckLogin
    @PutMapping("/{id}")
    @Operation(summary = "Update corner", description = "Update existing corner configuration")
    public R<ImTopLeftCorner> update(
            @Parameter(description = "Corner ID") @PathVariable Long id,
            @RequestBody UpdateCornerRequest request,
            @Parameter(description = "Current user ID") @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        try {
            ImTopLeftCorner existing = cornerService.getById(id);
            if (existing == null) {
                return R.fail("Corner not found");
            }
            existing.update(
                    request.cornerName(),
                    request.photo(),
                    CornerPosition.fromCode(request.cornerPosition()),
                    UrlType.fromCode(request.urlType()),
                    request.cornerUrl(),
                    request.urlContent(),
                    request.cornerOrder(),
                    request.isEnabled(),
                    request.showCondition(),
                    request.startTime(),
                    request.endTime()
            );
            ImTopLeftCorner updated = cornerService.update(existing, userId != null ? userId.toString() : null);
            return R.ok(updated);
        } catch (Exception e) {
            log.error("Failed to update corner: {}", e.getMessage());
            return R.fail("Failed to update corner");
        }
    }

    /**
     * Delete corner
     */
    @SaCheckLogin
    @DeleteMapping("/{id}")
    @Operation(summary = "Delete corner", description = "Delete corner configuration")
    public R<Void> delete(
            @Parameter(description = "Corner ID") @PathVariable Long id,
            @Parameter(description = "Current user ID") @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        try {
            cornerService.delete(id, userId != null ? userId.toString() : null);
            return R.ok();
        } catch (Exception e) {
            log.error("Failed to delete corner: {}", e.getMessage());
            return R.fail("Failed to delete corner");
        }
    }

    /**
     * Enable corner
     */
    @SaCheckLogin
    @PutMapping("/{id}/enable")
    @Operation(summary = "Enable corner", description = "Enable corner configuration")
    public R<Void> enable(
            @Parameter(description = "Corner ID") @PathVariable Long id,
            @Parameter(description = "Current user ID") @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        try {
            cornerService.enable(id, userId != null ? userId.toString() : null);
            return R.ok();
        } catch (Exception e) {
            log.error("Failed to enable corner: {}", e.getMessage());
            return R.fail("Failed to enable corner");
        }
    }

    /**
     * Disable corner
     */
    @SaCheckLogin
    @PutMapping("/{id}/disable")
    @Operation(summary = "Disable corner", description = "Disable corner configuration")
    public R<Void> disable(
            @Parameter(description = "Corner ID") @PathVariable Long id,
            @Parameter(description = "Current user ID") @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        try {
            cornerService.disable(id, userId != null ? userId.toString() : null);
            return R.ok();
        } catch (Exception e) {
            log.error("Failed to disable corner: {}", e.getMessage());
            return R.fail("Failed to disable corner");
        }
    }

    /**
     * Record click (atomic increment)
     */
    @SaCheckLogin
    @PutMapping("/{id}/click")
    @Operation(summary = "Record click", description = "Record corner click (atomic increment)")
    public R<Void> recordClick(
            @Parameter(description = "Corner ID") @PathVariable Long id) {
        try {
            cornerService.recordClick(id);
            return R.ok();
        } catch (Exception e) {
            log.error("Failed to record click: {}", e.getMessage());
            return R.fail("Failed to record click");
        }
    }

    // Request DTOs
    public record CreateCornerRequest(
            String cornerName,
            String photo,
            String cornerPosition,
            String urlType,
            String cornerUrl,
            String urlContent,
            Integer cornerOrder,
            Boolean isEnabled,
            String showCondition,
            LocalDateTime startTime,
            LocalDateTime endTime
    ) {}

    public record UpdateCornerRequest(
            String cornerName,
            String photo,
            String cornerPosition,
            String urlType,
            String cornerUrl,
            String urlContent,
            Integer cornerOrder,
            Boolean isEnabled,
            String showCondition,
            LocalDateTime startTime,
            LocalDateTime endTime
    ) {}
}
