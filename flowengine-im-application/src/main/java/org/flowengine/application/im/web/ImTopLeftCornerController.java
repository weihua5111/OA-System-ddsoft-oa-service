package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.result.R;
import org.flowengine.application.im.service.ImTopLeftCornerApplicationService;
import org.flowengine.im.domain.model.aggregate.ImTopLeftCorner;
import org.flowengine.im.domain.model.value.CornerPosition;
import org.flowengine.im.domain.model.value.FrontZone;
import org.flowengine.im.domain.model.value.UrlType;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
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
    private final ImSecurityUtil securityUtil;

    /**
     * 20261016-chenweihua：取当前登录用户 ID，取代原先的 {@code X-User-Id} 请求头。
     *
     * <p>安全缺陷：原先 10 个接口全部用 {@code @RequestHeader(value = "X-User-Id", required = false)}
     * 作为数据归属身份，而该请求头可被客户端任意伪造，导致任意登录用户都能读写/删除他人的
     * 左上角应用配置。同一模块的 {@code ImSearchController} 已因这一反模式被整体废弃，
     * 此处却仍在沿用。</p>
     *
     * <p>取不到登录用户时抛 {@link NotLoginException}（映射 401）而不是继续用 null 当归属，
     * 避免退化成"数据归属为空"这种更隐蔽的错误状态。</p>
     */
    private Long requireCurrentUserId() {
        Long userId = securityUtil.getCurrentUserId();
        if (userId == null) {
            throw new NotLoginException("未登录", StpUtil.getLoginType(), NotLoginException.NOT_TOKEN);
        }
        return userId;
    }

    /**
     * Get my corners list
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "Get my corners", description = "Get all corners for current user")
    public R<List<ImTopLeftCorner>> getMyCorners() {
        Long userId = requireCurrentUserId();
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
        // 20261017-chenweihua：原实现连 requireCurrentUserId() 都没调用，任意登录用户
        // 都能按 id 读到他人左上角配置（含 cornerUrl / urlContent / photo）。
        // @SaCheckLogin 只保证"已登录"，不保证"是同一个人"，所以取到 userId 后必须真的比对。
        Long currentUserId = requireCurrentUserId();
        try {
            ImTopLeftCorner corner = cornerService.getById(id);
            // 不存在与不归属返回同样的文案，避免通过响应差异探测他人 id 是否存在
            if (corner == null || !isOwnedByCurrentUser(corner, currentUserId)) {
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
    public R<List<ImTopLeftCorner>> getActiveCorners() {
        Long userId = requireCurrentUserId();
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
            @Parameter(description = "Page number") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "10") int size) {
        Long userId = requireCurrentUserId();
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
    public R<ImTopLeftCorner> create(@RequestBody CreateCornerRequest request) {
        Long userId = requireCurrentUserId();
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
            // 20261017-chenweihua-新增：写入前先过 FrontZone.fromCode 归一化，
            // 让库里的值始终落在词表内，读侧就不必再为脏值兜底（读取侧仍保留兜底，
            // 因为迁移上线前写入的历史行 front_zone 为 NULL）。
            corner.setFrontZone(FrontZone.fromCode(request.frontZone()).code());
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
            @RequestBody UpdateCornerRequest request) {
        Long userId = requireCurrentUserId();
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
            // 20261017-chenweihua-新增：与 create 同口径归一化后写入，详见 create 里的说明
            existing.setFrontZone(FrontZone.fromCode(request.frontZone()).code());
            ImTopLeftCorner updated = cornerService.update(existing, userId != null ? userId.toString() : null);
            return R.ok(updated);
        } catch (ServiceException e) {
            // 归属校验在服务层做（那里是唯一出口，比逐个 Controller 贴校验更不容易漏），
            // 这里只负责把「无权操作他人配置」还原成调用方能识别的 403，而不是笼统的 500 文案。
            log.warn("Reject update on corner not owned by caller: {}", e.getMessage());
            return R.fail(403, e.getMessage());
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
    public R<Void> delete(@Parameter(description = "Corner ID") @PathVariable Long id) {
        Long userId = requireCurrentUserId();
        try {
            cornerService.delete(id, userId != null ? userId.toString() : null);
            return R.ok();
        } catch (ServiceException e) {
            log.warn("Reject delete on corner not owned by caller: {}", e.getMessage());
            return R.fail(403, e.getMessage());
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
    public R<Void> enable(@Parameter(description = "Corner ID") @PathVariable Long id) {
        Long userId = requireCurrentUserId();
        try {
            cornerService.enable(id, userId != null ? userId.toString() : null);
            return R.ok();
        } catch (ServiceException e) {
            log.warn("Reject enable on corner not owned by caller: {}", e.getMessage());
            return R.fail(403, e.getMessage());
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
    public R<Void> disable(@Parameter(description = "Corner ID") @PathVariable Long id) {
        Long userId = requireCurrentUserId();
        try {
            cornerService.disable(id, userId != null ? userId.toString() : null);
            return R.ok();
        } catch (ServiceException e) {
            log.warn("Reject disable on corner not owned by caller: {}", e.getMessage());
            return R.fail(403, e.getMessage());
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
        // 20261017-chenweihua：原实现不取身份也不校验归属，任意登录用户都能给他人的 Corner
        // 刷点击/曝光数据，污染别人的运营指标。这里先校验归属再计数。
        Long currentUserId = requireCurrentUserId();
        try {
            ImTopLeftCorner corner = cornerService.getById(id);
            if (corner == null || !isOwnedByCurrentUser(corner, currentUserId)) {
                return R.fail("Corner not found");
            }
            cornerService.recordClick(id);
            return R.ok();
        } catch (Exception e) {
            log.error("Failed to record click: {}", e.getMessage());
            return R.fail("Failed to record click");
        }
    }

    /**
     * 归属比对：配置是否属于当前登录用户。
     * <p>
     * Long 常量在前，owner 为 null 时返回 false 而不是 NPE。
     */
    private boolean isOwnedByCurrentUser(ImTopLeftCorner corner, Long currentUserId) {
        return currentUserId != null && currentUserId.equals(corner.getUserId());
    }

    // Request DTOs
    public record CreateCornerRequest(
            String cornerName,
            String photo,
            String cornerPosition,
            /** 前端面板分区：top / rightTop / rightCenter / rightBottom；空值按 top */
            String frontZone,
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
            /** 前端面板分区：top / rightTop / rightCenter / rightBottom；空值按 top */
            String frontZone,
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
