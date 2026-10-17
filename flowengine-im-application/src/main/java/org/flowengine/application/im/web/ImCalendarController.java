package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.application.im.service.ImCalendarService;
import org.flowengine.im.domain.model.entity.ImCalendar;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * IM日历控制器
 * 迁移自: jeespring iim/MyCalendarController
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/im/calendar")
@RequiredArgsConstructor
@Tag(name = "IM日历", description = "IM日历管理接口")
public class ImCalendarController {

    private final ImCalendarService calendarService;
    private final ImSecurityUtil securityUtil;

    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "查询日历列表", description = "查询当前登录用户的日历事件列表（userId 参数已失效，日历归属一律以登录用户为准）")
    public R<List<ImCalendar>> list(
            @Parameter(description = "用户ID（已废弃：日历归属一律以登录用户为准）") @RequestParam(required = false) Long userId) {
        Long currentUserId = requireLoginUserId();
        // 20261016-陈伟华-修复越权：原实现 userId 传空时走 listAll()，任意登录用户可读到全库日历；
        // 传任意 userId 又能读他人日程。日历是私有数据，归属只能以登录用户为准，userId 参数一律忽略。
        return R.ok(calendarService.listByUserId(currentUserId));
    }

    @SaCheckLogin
    @GetMapping("/{id}")
    @Operation(summary = "查询日历详情", description = "根据ID查询当前登录用户自己的日历事件详情")
    public R<ImCalendar> getById(
            @Parameter(description = "日历ID") @PathVariable Long id) {
        Long currentUserId = requireLoginUserId();
        // 20261016-陈伟华-修复越权：原实现直接按 id 返回任意日历，可读他人日程详情，这里补上归属校验。
        ImCalendar calendar = calendarService.getById(id);
        if (calendar == null) {
            return R.fail(404, "日历不存在");
        }
        if (!currentUserId.equals(calendar.getUserId())) {
            return R.fail(403, "无权访问他人日历");
        }
        return R.ok(calendar);
    }

    @SaCheckLogin
    @PostMapping
    @Operation(summary = "新建日历事件", description = "为当前登录用户创建日历事件")
    public R<Void> save(@Valid @RequestBody ImCalendar calendar) {
        Long currentUserId = requireLoginUserId();
        // 20261016-陈伟华-修复越权：原实现直接信任请求体里的 userId，可替他人创建日历，这里强制归属为登录用户。
        //
        // 20261017-补漏：仅强制 userId 不够。ImCalendarRepositoryImpl.save 是按 id 是否为 null 分派的
        //（null → insert，否则 → updateCalendar，而 updateCalendar 的 WHERE 只有 id），
        // 于是本接口只要 body 里带一个别人的 id，就会以 POST 的名义改写他人整行日程，
        // 完全绕过下面 update() 里的 isOwnedByCurrentUser 校验 —— 等于同一漏洞换个 HTTP 方法就能打。
        //
        // 本接口是「新建」，语义上就不该接受 id。直接丢弃请求体里的 id，
        // 比"再查一次归属"更严格：即使前端误传了自己的 id，也不会把新建静默变成覆盖。
        calendar.setId(null);
        calendar.setUserId(currentUserId);
        calendarService.save(calendar);
        return R.ok();
    }

    @SaCheckLogin
    @PutMapping
    @Operation(summary = "更新日历事件", description = "更新当前登录用户自己的日历事件")
    public R<Void> update(@Valid @RequestBody ImCalendar calendar) {
        Long currentUserId = requireLoginUserId();
        // 20261016-陈伟华-修复越权：原实现与新建共用 save，会带着请求体里的 id 覆盖任意日历，
        // 且 userId 可被篡改为他人；这里先校验归属，再强制归属为登录用户。
        if (calendar.getId() == null) {
            return R.fail("日历ID不能为空");
        }
        if (!isOwnedByCurrentUser(calendar.getId(), currentUserId)) {
            return R.fail(403, "无权修改他人日历");
        }
        calendar.setUserId(currentUserId);
        calendarService.save(calendar);
        return R.ok();
    }

    @SaCheckLogin
    @DeleteMapping("/{id}")
    @Operation(summary = "删除日历事件", description = "删除当前登录用户自己的日历事件")
    public R<Void> delete(
            @Parameter(description = "日历ID") @PathVariable Long id) {
        Long currentUserId = requireLoginUserId();
        // 20261016-陈伟华-修复越权：原实现只按 id 删除，任意登录用户可删他人日程，这里补归属校验。
        if (!isOwnedByCurrentUser(id, currentUserId)) {
            return R.fail(403, "无权删除他人日历");
        }
        calendarService.deleteById(id);
        return R.ok();
    }

    @SaCheckLogin
    @PutMapping("/resize")
    @Operation(summary = "缩放日历事件", description = "通过调整开始/结束时间缩放当前登录用户自己的日历事件")
    public R<Void> resize(
            @Parameter(description = "日历ID") @RequestParam Long id,
            @Parameter(description = "开始时间") @RequestParam String startTime,
            @Parameter(description = "结束时间") @RequestParam String endTime) {
        Long currentUserId = requireLoginUserId();
        // 20261016-陈伟华-修复越权：原实现只按 id 改时间，任意登录用户可改他人日程，这里补归属校验。
        if (!isOwnedByCurrentUser(id, currentUserId)) {
            return R.fail(403, "无权修改他人日历");
        }
        calendarService.resize(id, startTime, endTime);
        return R.ok();
    }

    @SaCheckLogin
    @PutMapping("/drag")
    @Operation(summary = "拖拽日历事件", description = "拖拽当前登录用户自己的日历事件到新的时间位置，同时调整开始和结束时间")
    public R<Void> drag(
            @Parameter(description = "日历ID") @RequestParam Long id,
            @Parameter(description = "开始时间") @RequestParam String startTime,
            @Parameter(description = "结束时间") @RequestParam String endTime) {
        Long currentUserId = requireLoginUserId();
        // 20261016-陈伟华-修复越权：原实现只按 id 改时间，任意登录用户可改他人日程，这里补归属校验。
        if (!isOwnedByCurrentUser(id, currentUserId)) {
            return R.fail(403, "无权修改他人日历");
        }
        calendarService.drag(id, startTime, endTime);
        return R.ok();
    }

    /**
     * 取当前登录用户 ID，取不到即视为未登录。
     *
     * <p>20261016-chenweihua-安全加固：本项目 Sa-Token 的 {@code NotLoginException} 没有单参构造，
     * 必须带 loginType + type，由全局 handler 映射成 401；「取不到登录人」不能降级成查全部/空结果。</p>
     *
     * @author chenweihua @date 2026-10-16
     */
    private Long requireLoginUserId() {
        Long userId = securityUtil.getCurrentUserId();
        if (userId == null) {
            throw new NotLoginException("未登录", StpUtil.getLoginType(), NotLoginException.NOT_TOKEN);
        }
        return userId;
    }

    /**
     * 判断日历是否属于当前登录用户。
     *
     * <p>20261016-chenweihua-安全加固：按 id 的写操作（更新/删除/缩放/拖拽）原先完全不带归属校验，
     * 任意登录用户只要拿到别人的日历 id 就能改写或删除。这里统一以「查到的 userId == 登录用户」为准；
     * 日历不存在与不属于本人返回同一个结果，避免通过响应差异探测他人日历是否存在。</p>
     *
     * @author chenweihua @date 2026-10-16
     */
    private boolean isOwnedByCurrentUser(Long id, Long currentUserId) {
        ImCalendar calendar = calendarService.getById(id);
        return calendar != null && currentUserId.equals(calendar.getUserId());
    }
}
