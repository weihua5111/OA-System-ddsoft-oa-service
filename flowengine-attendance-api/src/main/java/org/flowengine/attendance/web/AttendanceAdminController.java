package org.flowengine.attendance.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.attendance.application.dto.AttendanceGroupRequestDTO;
import org.flowengine.attendance.application.dto.AttendanceLocationRequestDTO;
import org.flowengine.attendance.application.dto.AttendanceRuleRequestDTO;
import org.flowengine.attendance.application.service.AttendanceApplicationService;
import org.flowengine.attendance.application.service.AttendanceGroupApplicationService;
import org.flowengine.attendance.domain.model.entity.AttendanceGroup;
import org.flowengine.attendance.domain.model.entity.AttendanceLocation;
import org.flowengine.attendance.domain.model.entity.AttendanceRule;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 考勤管理 Controller
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/attendance/admin")
@Tag(name = "考勤管理", description = "考勤地点、考勤组、考勤规则管理接口")
@Slf4j
public class AttendanceAdminController {

    private final AttendanceApplicationService attendanceService;
    private final AttendanceGroupApplicationService groupService;

    // ==================== 考勤地点管理 ====================

    /**
     * 创建考勤地点
     */
    @PostMapping("/location")
    @Operation(summary = "创建考勤地点", description = "创建新的考勤地点")
    public R<Void> createLocation(@Valid @RequestBody AttendanceLocationRequestDTO request) {
        try {
            String operator = LoginHelper.getUsername();
            attendanceService.createLocation(request, operator);
            return R.ok();
        } catch (Exception e) {
            log.error("创建考勤地点失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 更新考勤地点
     */
    @PutMapping("/location")
    @Operation(summary = "更新考勤地点", description = "更新考勤地点信息")
    public R<Void> updateLocation(@Valid @RequestBody AttendanceLocationRequestDTO request) {
        try {
            String operator = LoginHelper.getUsername();
            attendanceService.updateLocation(request, operator);
            return R.ok();
        } catch (Exception e) {
            log.error("更新考勤地点失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 删除考勤地点
     */
    @DeleteMapping("/location/{id}")
    @Operation(summary = "删除考勤地点", description = "删除指定考勤地点")
    public R<Void> deleteLocation(@PathVariable Long id) {
        try {
            attendanceService.deleteLocation(id);
            return R.ok();
        } catch (Exception e) {
            log.error("删除考勤地点失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 获取考勤地点列表
     */
    @GetMapping("/locations")
    @Operation(summary = "获取考勤地点列表", description = "获取所有考勤地点")
    public R<List<AttendanceLocation>> getLocationList() {
        try {
            List<AttendanceLocation> list = attendanceService.getLocationList();
            return R.ok(list);
        } catch (Exception e) {
            log.error("获取考勤地点列表失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 获取考勤地点详情
     */
    @GetMapping("/location/{id}")
    @Operation(summary = "获取考勤地点详情", description = "获取指定考勤地点详情")
    public R<AttendanceLocation> getLocationById(@PathVariable Long id) {
        try {
            AttendanceLocation location = attendanceService.getLocationById(id);
            return R.ok(location);
        } catch (Exception e) {
            log.error("获取考勤地点详情失败", e);
            return R.fail(e.getMessage());
        }
    }

    // ==================== 考勤组管理 ====================

    /**
     * 创建考勤组
     */
    @PostMapping("/group")
    @Operation(summary = "创建考勤组", description = "创建新的考勤组")
    public R<Void> createGroup(@Valid @RequestBody AttendanceGroupRequestDTO request) {
        try {
            String operator = LoginHelper.getUsername();
            groupService.createGroup(request, operator);
            return R.ok();
        } catch (Exception e) {
            log.error("创建考勤组失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 更新考勤组
     */
    @PutMapping("/group")
    @Operation(summary = "更新考勤组", description = "更新考勤组信息")
    public R<Void> updateGroup(@Valid @RequestBody AttendanceGroupRequestDTO request) {
        try {
            String operator = LoginHelper.getUsername();
            groupService.updateGroup(request, operator);
            return R.ok();
        } catch (Exception e) {
            log.error("更新考勤组失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 删除考勤组
     */
    @DeleteMapping("/group/{id}")
    @Operation(summary = "删除考勤组", description = "删除指定考勤组")
    public R<Void> deleteGroup(@PathVariable Long id) {
        try {
            groupService.deleteGroup(id);
            return R.ok();
        } catch (Exception e) {
            log.error("删除考勤组失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 获取考勤组列表
     */
    @GetMapping("/groups")
    @Operation(summary = "获取考勤组列表", description = "获取所有考勤组")
    public R<List<AttendanceGroup>> getGroupList() {
        try {
            List<AttendanceGroup> list = groupService.getGroupList();
            return R.ok(list);
        } catch (Exception e) {
            log.error("获取考勤组列表失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 获取考勤组详情
     */
    @GetMapping("/group/{id}")
    @Operation(summary = "获取考勤组详情", description = "获取指定考勤组详情")
    public R<AttendanceGroup> getGroupById(@PathVariable Long id) {
        try {
            AttendanceGroup group = groupService.getGroupById(id);
            return R.ok(group);
        } catch (Exception e) {
            log.error("获取考勤组详情失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 获取用户考勤组列表
     */
    @GetMapping("/userGroups/{userId}")
    @Operation(summary = "获取用户考勤组", description = "获取指定用户的考勤组")
    public R<List<AttendanceGroup>> getUserGroups(@PathVariable Long userId) {
        try {
            List<AttendanceGroup> list = groupService.getUserGroups(userId);
            return R.ok(list);
        } catch (Exception e) {
            log.error("获取用户考勤组失败", e);
            return R.fail(e.getMessage());
        }
    }

    // ==================== 考勤规则管理 ====================

    /**
     * 创建考勤规则
     */
    @PostMapping("/rule")
    @Operation(summary = "创建考勤规则", description = "创建新的考勤规则")
    public R<Void> createRule(@Valid @RequestBody AttendanceRuleRequestDTO request) {
        try {
            String operator = LoginHelper.getUsername();
            groupService.createRule(request, operator);
            return R.ok();
        } catch (Exception e) {
            log.error("创建考勤规则失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 更新考勤规则
     */
    @PutMapping("/rule")
    @Operation(summary = "更新考勤规则", description = "更新考勤规则信息")
    public R<Void> updateRule(@Valid @RequestBody AttendanceRuleRequestDTO request) {
        try {
            String operator = LoginHelper.getUsername();
            groupService.updateRule(request, operator);
            return R.ok();
        } catch (Exception e) {
            log.error("更新考勤规则失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 删除考勤规则
     */
    @DeleteMapping("/rule/{id}")
    @Operation(summary = "删除考勤规则", description = "删除指定考勤规则")
    public R<Void> deleteRule(@PathVariable Long id) {
        try {
            groupService.deleteRule(id);
            return R.ok();
        } catch (Exception e) {
            log.error("删除考勤规则失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 获取考勤规则列表
     */
    @GetMapping("/rules")
    @Operation(summary = "获取考勤规则列表", description = "获取所有考勤规则")
    public R<List<AttendanceRule>> getRuleList() {
        try {
            List<AttendanceRule> list = groupService.getRuleList();
            return R.ok(list);
        } catch (Exception e) {
            log.error("获取考勤规则列表失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 获取考勤规则详情
     */
    @GetMapping("/rule/{id}")
    @Operation(summary = "获取考勤规则详情", description = "获取指定考勤规则详情")
    public R<AttendanceRule> getRuleById(@PathVariable Long id) {
        try {
            AttendanceRule rule = groupService.getRuleById(id);
            return R.ok(rule);
        } catch (Exception e) {
            log.error("获取考勤规则详情失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 获取考勤组的规则
     */
    @GetMapping("/group/{groupId}/rules")
    @Operation(summary = "获取考勤组规则", description = "获取指定考勤组的规则")
    public R<List<AttendanceRule>> getRulesByGroupId(@PathVariable Long groupId) {
        try {
            List<AttendanceRule> list = groupService.getRulesByGroupId(groupId);
            return R.ok(list);
        } catch (Exception e) {
            log.error("获取考勤组规则失败", e);
            return R.fail(e.getMessage());
        }
    }
}