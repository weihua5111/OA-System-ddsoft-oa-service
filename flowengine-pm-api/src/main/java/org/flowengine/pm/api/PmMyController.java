package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.pm.application.PmMyApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 我的工作接口（，契约 05 §29，登录即可）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/my")
public class PmMyController {

    private final PmMyApplicationService myService;

    @SaCheckLogin
    @GetMapping("/tasks")
    public R<Map<String, Object>> tasks(@RequestParam(required = false) String status,
                                        @RequestParam(required = false) Integer pageNum,
                                        @RequestParam(required = false) Integer pageSize) {
        return R.ok(myService.tasks(status, pageNum, pageSize));
    }

    /** 20261206-chenweihua：总览「今日关注」专用，与 dashboard 共用 taskWrapper 可见性口径 */
    @SaCheckLogin
    @GetMapping("/due-tasks")
    public R<Map<String, Object>> dueTasks(@RequestParam(required = false) Integer pageNum,
                                           @RequestParam(required = false) Integer pageSize) {
        return R.ok(myService.dueTasks(pageNum, pageSize));
    }

    @SaCheckLogin
    @GetMapping("/approvals")
    public R<Map<String, Object>> approvals() {
        return R.ok(myService.approvals());
    }

    @SaCheckLogin
    @GetMapping("/dashboard")
    public R<Map<String, Object>> dashboard() {
        return R.ok(myService.dashboard());
    }
}