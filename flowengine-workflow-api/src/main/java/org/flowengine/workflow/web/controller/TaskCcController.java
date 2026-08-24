package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.PageResult;
import org.flowengine.workflow.application.workflow.service.InstCcApplicationService;
import org.flowengine.common.result.R;
import org.flowengine.workflow.application.workflow.vo.CcTaskVO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 任务抄送控制器 - 用户视角的抄送任务管理
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/task")
@RequiredArgsConstructor
@Tag(name = "任务抄送管理", description = "用户视角的抄送任务相关接口")
@Validated
public class TaskCcController {

    private final InstCcApplicationService instCcApplicationService;

    /**
     * 获取当前用户的抄送任务列表 - GET /api/task/cc
     */
    @GetMapping("/cc")
    @Operation(summary = "获取抄送任务列表", description = "获取当前登录用户的抄送任务列表（分页）")
    @SaCheckPermission("task:cc:query")
    public R<PageResult<CcTaskVO>> getCcTaskList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "20") Integer pageSize) {
        Long userId = StpUtil.getLoginIdAsLong();
        log.info("获取抄送任务列表: userId={}, pageNum={}, pageSize={}", userId, pageNum, pageSize);
        return R.ok(instCcApplicationService.getCcTaskPage(userId, pageNum, pageSize));
    }

    /**
     * 获取当前用户未读抄送数量 - GET /api/task/cc/unread-count
     */
    @GetMapping("/cc/unread-count")
    @Operation(summary = "获取未读抄送数量", description = "获取当前登录用户的未读抄送数量")
    @SaCheckPermission("task:cc:query")
    public R<Long> getUnreadCount() {
        Long userId = StpUtil.getLoginIdAsLong();
        log.info("获取未读抄送数量: userId={}", userId);
        return R.ok(instCcApplicationService.getUnreadCount(String.valueOf(userId)));
    }

    /**
     * 标记所有抄送为已读 - PUT /api/task/cc/read-all
     */
    @PutMapping("/cc/read-all")
    @Operation(summary = "标记全部已读", description = "将当前用户的所有抄送标记为已读")
    @SaCheckPermission("task:cc:edit")
    public R<Boolean> markAllAsRead() {
        Long userId = StpUtil.getLoginIdAsLong();
        log.info("标记所有抄送为已读: userId={}", userId);
        return R.ok(instCcApplicationService.markAllAsRead(String.valueOf(userId)) > 0);
    }
}
