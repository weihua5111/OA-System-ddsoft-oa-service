package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.service.OaTaskAutomationService;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAutomationPO;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 自动化规则（P2-12）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/automation")
public class OaTaskAutomationController extends OaTaskBaseController {

    private final OaTaskAutomationService automationService;

    public OaTaskAutomationController(OaTaskAutomationService automationService) {
        this.automationService = automationService;
    }

    @GetMapping("/list")
    public R<?> list(@RequestParam(required = false) Long projectId) {
        return R.ok(automationService.list(projectId));
    }

    @PostMapping("/save")
    @SaCheckPermission("task:task:edit")
    public R<?> save(@RequestBody CollabTaskAutomationPO po) {
        return R.ok(automationService.save(po, getCurrentUserId()));
    }

    @DeleteMapping("/{id}")
    @SaCheckPermission("task:task:edit")
    public R<?> delete(@PathVariable Long id) {
        automationService.delete(id);
        return R.ok();
    }

    @GetMapping("/logs")
    public R<?> logs(@RequestParam(required = false) Long ruleId,
                     @RequestParam(defaultValue = "50") Integer limit) {
        return R.ok(automationService.logs(ruleId, limit));
    }
}