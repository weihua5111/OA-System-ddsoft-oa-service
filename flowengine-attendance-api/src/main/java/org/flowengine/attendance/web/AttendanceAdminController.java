package org.flowengine.attendance.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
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
import org.flowengine.attendance.application.dto.AttendanceUserSummaryDTO;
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
 *
 * <p><b>20261017-chenweihua-安全加固（N-49，审计报告 P0）</b>：本类原先「@SaCheck 注解数为 0」，
 * 且 {@code application.yml} 的 {@code security.excludes} 里存在 {@code - /attendance/**}，
 * 导致 {@code /attendance/admin/**} 的地点/组/规则的增删改<b>完全匿名</b>可写
 * （未登录即可创建任意 GPS 打卡点、清空考勤规则）。
 *
 * <p>关键机制提醒：命中 {@code excludePathPatterns} 的请求<b>整条 SaInterceptor 不执行</b>，
 * 因此仅补 {@code @SaCheckPermission} 是无效的，必须同时删掉那条排除规则 —— 本轮两者都已做。
 *
 * <p>权限码 {@code attendance:admin:add|edit|remove} 目前在 {@code sys_menu} 表中<b>尚不存在</b>
 * （实测该表只有 okr:/system:/workflow: 等前缀，无 attendance: 前缀），
 * 因此当前只有超级管理员（{@code SysPermissionServiceImpl} 对 superadmin 授予 {@code *:*:*} 通配）能通过。
 * 若后续需要把考勤管理下放给非超管角色，需先补一条迁移脚本把上述权限码写入 {@code sys_menu}
 * 并授权给对应角色，否则该角色会直接 403。
 *
 * <p>读端点（locations/groups/rules 等列表与详情）本轮<b>刻意不加权限码</b>：
 * 考勤打卡页需要读取地点与规则列表，改为「需登录即可读」，写操作才收权限。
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
    @SaCheckPermission("attendance:admin:add")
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
    @SaCheckPermission("attendance:admin:edit")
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
    @SaCheckPermission("attendance:admin:remove")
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
    @SaCheckPermission("attendance:admin:add")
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
    @SaCheckPermission("attendance:admin:edit")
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
    @SaCheckPermission("attendance:admin:remove")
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
    @SaCheckPermission("attendance:admin:query")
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
    @SaCheckPermission("attendance:admin:add")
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
    @SaCheckPermission("attendance:admin:edit")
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
    @SaCheckPermission("attendance:admin:remove")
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

    // ==================== 全员考勤统计 ====================

    /**
     * 获取全员考勤汇总（按部门 / 日期区间）
     *
     * <p>20261031-chenweihua：CRM「考勤统计」页要一次拿到「每人每天的状态 + 每人的汇总」，
     * 宿主考勤模块原先的端点全是「当前登录人」口径，这里补一个管理端全员读端点。</p>
     *
     * <p>读端点，刻意不加 {@code @SaCheckPermission}，沿用本类读端点口径（需登录即可读，写操作才收权限）。</p>
     */
    @GetMapping("/userSummaries")
    @Operation(summary = "获取全员考勤汇总", description = "按部门与日期区间查询全员每天的考勤状态及每人汇总")
    public R<List<AttendanceUserSummaryDTO>> getUserSummaries(
            @Parameter(description = "部门ID，为空查全部部门") @RequestParam(required = false) Long deptId,
            @Parameter(description = "用户ID，为空查全部人员") @RequestParam(required = false) Long userId,
            @Parameter(description = "开始日期(yyyy-MM-dd)，为空不限") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期(yyyy-MM-dd)，为空不限") @RequestParam(required = false) String endDate) {
        try {
            List<AttendanceUserSummaryDTO> list = attendanceService.getUserSummaries(deptId, userId, startDate, endDate);
            return R.ok(list);
        } catch (Exception e) {
            log.error("获取全员考勤汇总失败", e);
            return R.fail(e.getMessage());
        }
    }
}
