package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import org.flowengine.common.core.exception.ServiceException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MonitoringCheckDTO;
import org.flowengine.application.im.dto.MonitoringOperationDTO;
import org.flowengine.application.im.dto.MonitoringSessionDTO;
import org.flowengine.application.im.dto.MonitoringSessionListDTO;
import org.flowengine.application.im.service.ImMonitoringSessionService;
import org.flowengine.common.core.domain.R;
import org.flowengine.im.domain.repository.ImSecurityPort;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * IM监控会话控制器
 *
 * 高性能版监控接口 (/fe/im/monitoring/*)
 * 用于监控用户会话：
 * - /fe/im/monitoring/list         - 获取监控列表
 * - /fe/im/monitoring/add          - 添加监控
 * - /fe/im/monitoring/remove       - 移除监控
 * - /fe/im/monitoring/check        - 检查是否监控
 *
 */
@Slf4j
@Tag(name = "IM监控会话接口", description = "监控会话管理：列表、添加、移除、查询")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/monitoring")
public class ImMonitoringSessionController {

    /** 20261227-chenweihua：会话监控属管理端能力，统一收口到 im:monitoring:manage。 */
    private static final String PERM_MONITORING_MANAGE = "im:monitoring:manage";

    private final ImMonitoringSessionService monitoringService;
    private final ImSecurityPort securityUtil;

    /**
     * 获取监控会话列表
     */
    @SaCheckPermission("im:monitoring:manage")
    @GetMapping("/list")
    @Operation(summary = "获取监控列表", description = "获取当前用户监控的所有用户会话")
    public R<MonitoringSessionListDTO> getMonitoringList() {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail("用户未登录");
            }
            return R.ok(monitoringService.getMonitoringSessionList(String.valueOf(userId)));
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            log.error("[Monitoring] 获取监控列表失败: {}", e.getMessage());
            return R.fail("获取监控列表失败");
        }
    }

    /**
     * 添加监控
     */
    @SaCheckPermission("im:monitoring:manage")
    @PostMapping("/add")
    @Operation(summary = "添加监控", description = "添加对指定用户的会话监控")
    public R<MonitoringOperationDTO> addMonitoring(
            @Parameter(description = "目标用户ID") @RequestParam String targetUserId) {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail("用户未登录");
            }
            MonitoringOperationDTO result = monitoringService.addMonitoring(
                String.valueOf(userId), targetUserId);
            if (result.success()) {
                return R.ok(result);
            } else {
                return R.fail(result.message());
            }
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            log.error("[Monitoring] 添加监控失败: {}", e.getMessage());
            return R.fail("添加监控失败");
        }
    }

    /**
     * 移除监控
     */
    @SaCheckPermission("im:monitoring:manage")
    @PostMapping("/remove")
    @Operation(summary = "移除监控", description = "移除对指定用户的会话监控")
    public R<MonitoringOperationDTO> removeMonitoring(
            @Parameter(description = "目标用户ID") @RequestParam String targetUserId) {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail("用户未登录");
            }
            MonitoringOperationDTO result = monitoringService.removeMonitoring(
                String.valueOf(userId), targetUserId);
            if (result.success()) {
                return R.ok(result);
            } else {
                return R.fail(result.message());
            }
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            log.error("[Monitoring] 移除监控失败: {}", e.getMessage());
            return R.fail("移除监控失败");
        }
    }

    /**
     * 检查是否监控
     */
    @SaCheckPermission("im:monitoring:manage")
    @GetMapping("/check")
    @Operation(summary = "检查监控状态", description = "检查是否已监控指定用户")
    public R<MonitoringCheckDTO> checkMonitoring(
            @Parameter(description = "目标用户ID") @RequestParam String targetUserId) {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail("用户未登录");
            }
            return R.ok(monitoringService.isMonitoring(String.valueOf(userId), targetUserId));
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            log.error("[Monitoring] 检查监控状态失败: {}", e.getMessage());
            return R.fail("检查失败");
        }
    }

    /**
     * 获取监控数量
     */
    @SaCheckPermission("im:monitoring:manage")
    @GetMapping("/count")
    @Operation(summary = "获取监控数量", description = "获取当前用户的监控用户数量")
    public R<Long> getMonitoringCount() {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.ok(0L);
            }
            return R.ok(monitoringService.getMonitoringCount(String.valueOf(userId)));
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            log.error("[Monitoring] 获取监控数量失败: {}", e.getMessage());
            return R.fail("获取数量失败");
        }
    }

    /**
     * 获取监控的用户ID列表
     */
    @SaCheckPermission("im:monitoring:manage")
    @GetMapping("/users")
    @Operation(summary = "获取监控用户列表", description = "获取当前用户监控的所有用户ID")
    public R<List<String>> getMonitoredUsers() {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.ok(List.of());
            }
            return R.ok(monitoringService.getMonitoredUserIds(String.valueOf(userId)));
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            log.error("[Monitoring] 获取监控用户列表失败: {}", e.getMessage());
            return R.fail("获取列表失败");
        }
    }
}
