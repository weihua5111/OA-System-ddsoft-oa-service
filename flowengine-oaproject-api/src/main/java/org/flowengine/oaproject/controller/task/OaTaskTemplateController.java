package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.service.OaTaskTemplateService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 任务模板（P2-03）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/template")
public class OaTaskTemplateController extends OaTaskBaseController {

    private final OaTaskTemplateService templateService;

    public OaTaskTemplateController(OaTaskTemplateService templateService) {
        this.templateService = templateService;
    }

    @GetMapping("/list")
    public R<?> list(@RequestParam(required = false) Long projectId) {
        return R.ok(templateService.list(projectId));
    }

    @PostMapping("/save-from-task/{taskId}")
    @SaCheckPermission("task:task:add")
    public R<?> saveFromTask(@PathVariable Long taskId, @RequestParam String name,
                             @RequestParam(required = false) String description) {
        return R.ok(templateService.saveFromTask(taskId, name, description, getCurrentUserId()));
    }

    @PostMapping("/instantiate/{id}")
    @SaCheckPermission("task:task:add")
    public R<?> instantiate(@PathVariable Long id) {
        return R.ok(templateService.instantiate(id, getCurrentUserId(), getCurrentUserName()));
    }

    @DeleteMapping("/{id}")
    @SaCheckPermission("task:task:edit")
    public R<?> delete(@PathVariable Long id) {
        templateService.delete(id);
        return R.ok();
    }
}