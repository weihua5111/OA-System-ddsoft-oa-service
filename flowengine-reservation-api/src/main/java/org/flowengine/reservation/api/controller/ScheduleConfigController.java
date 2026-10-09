package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.application.service.ScheduleConfigApplicationService;
import org.flowengine.reservation.domain.entity.FeRsvDispatchRule;
import org.flowengine.reservation.domain.entity.FeRsvResourceLeave;
import org.flowengine.reservation.domain.entity.FeRsvSlotException;
import org.flowengine.reservation.domain.entity.FeRsvSlotRule;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 调度配置接口（派单规则 / 时段规则 / 时段例外 / 资源请假）。
 * 20261007-chenweihua：路径挂 /reservation/schedule/**，
 * 权限码 reservation:config:schedule:*。
 */
@Slf4j
@RestController
@RequestMapping("/reservation/schedule")
@RequiredArgsConstructor
public class ScheduleConfigController {

    private final ScheduleConfigApplicationService schedule;

    // ===== 派单规则 =====

    /** 查某服务全部派单规则（含未启用），管理端配置页用 */
    @SaCheckPermission("reservation:config:schedule:list")
    @GetMapping("/dispatch/{serviceId}")
    public R<List<FeRsvDispatchRule>> dispatchRules(@PathVariable String serviceId) {
        return R.ok(schedule.listAllDispatchRules(parseId(serviceId)));
    }

    /** 查某服务已启用的派单规则，按执行顺序返回 */
    @SaCheckPermission("reservation:config:schedule:list")
    @GetMapping("/dispatch/{serviceId}/enabled")
    public R<List<FeRsvDispatchRule>> enabledDispatchRules(@PathVariable String serviceId) {
        return R.ok(schedule.listDispatchRules(parseId(serviceId)));
    }

    /** 保存派单规则 */
    @SaCheckPermission("reservation:config:schedule:edit")
    @PostMapping("/dispatch")
    public R<String> saveDispatchRule(@RequestBody FeRsvDispatchRule rule) {
        return R.ok(String.valueOf(schedule.saveDispatchRule(rule)));
    }

    /** 删除派单规则 */
    @SaCheckPermission("reservation:config:schedule:remove")
    @DeleteMapping("/dispatch/{id}")
    public R<Void> removeDispatchRule(@PathVariable String id) {
        schedule.deleteDispatchRule(parseId(id));
        return R.ok();
    }

    // ===== 时段规则 =====

    /** 查某服务全部时段规则 */
    @SaCheckPermission("reservation:config:schedule:list")
    @GetMapping("/slot/{serviceId}")
    public R<List<FeRsvSlotRule>> slotRules(@PathVariable String serviceId) {
        return R.ok(schedule.listSlotRules(parseId(serviceId)));
    }

    /** 查某服务某天生效的时段规则，时段生成任务用 */
    @SaCheckPermission("reservation:config:schedule:list")
    @GetMapping("/slot/{serviceId}/effective")
    public R<List<FeRsvSlotRule>> effectiveSlotRules(
            @PathVariable String serviceId,
            @RequestParam(required = false) Long resourceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return R.ok(schedule.listEffectiveSlotRules(parseId(serviceId), resourceId, date));
    }

    /** 保存时段规则 */
    @SaCheckPermission("reservation:config:schedule:edit")
    @PostMapping("/slot")
    public R<String> saveSlotRule(@RequestBody FeRsvSlotRule rule) {
        return R.ok(String.valueOf(schedule.saveSlotRule(rule)));
    }

    /** 删除时段规则 */
    @SaCheckPermission("reservation:config:schedule:remove")
    @DeleteMapping("/slot/{id}")
    public R<Void> removeSlotRule(@PathVariable String id) {
        schedule.deleteSlotRule(parseId(id));
        return R.ok();
    }

    // ===== 时段例外 =====

    /** 查某服务某天的例外 */
    @SaCheckPermission("reservation:config:schedule:list")
    @GetMapping("/exception")
    public R<List<FeRsvSlotException>> exceptions(
            @RequestParam String serviceId,
            @RequestParam(required = false) Long resourceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return R.ok(schedule.listExceptions(parseId(serviceId), resourceId, date));
    }

    /** 保存时段例外 */
    @SaCheckPermission("reservation:config:schedule:edit")
    @PostMapping("/exception")
    public R<String> saveException(@RequestBody FeRsvSlotException exception) {
        return R.ok(String.valueOf(schedule.saveException(exception)));
    }

    /** 删除时段例外 */
    @SaCheckPermission("reservation:config:schedule:remove")
    @DeleteMapping("/exception/{id}")
    public R<Void> removeException(@PathVariable String id) {
        schedule.deleteException(parseId(id));
        return R.ok();
    }

    // ===== 资源请假 =====

    /** 分页查请假记录 */
    @SaCheckPermission("reservation:config:schedule:list")
    @GetMapping("/leave/page")
    public R<PageResultVO<FeRsvResourceLeave>> pageLeave(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize,
            @RequestParam(required = false) Long resourceId,
            @RequestParam(required = false) String status) {
        return R.ok(schedule.pageLeave(pageNum, pageSize, resourceId, status));
    }

    /** 提交请假申请 */
    @SaCheckPermission("reservation:config:schedule:add")
    @PostMapping("/leave")
    public R<String> applyLeave(@RequestBody FeRsvResourceLeave leave) {
        return R.ok(String.valueOf(schedule.applyLeave(leave)));
    }

    /**
     * 审批请假。
     * approved=true 通过，false 驳回。审批人取当前登录用户——
     * 不能留空：审批人字段是审批链的起点，缺了它事后无法追溯是谁批的。
     */
    @SaCheckPermission("reservation:config:schedule:audit")
    @PostMapping("/leave/{id}/approve")
    public R<Void> approveLeave(@PathVariable String id, @RequestParam boolean approved) {
        schedule.approveLeave(parseId(id), approved, LoginHelper.getUserId());
        return R.ok();
    }

    private static Long parseId(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ServiceException("ID 不能为空");
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("ID 格式错误：" + raw);
        }
    }
}
