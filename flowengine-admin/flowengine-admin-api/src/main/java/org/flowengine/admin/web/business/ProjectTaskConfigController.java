package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.ProjectTaskConfigService;
import org.flowengine.admin.domain.model.business.entity.ProjectTaskConfig;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 项目任务配置控制器
 */
@Slf4j
@Validated
@RestController("feProjectTaskConfigController")
@RequestMapping("/fe/business/projectTask")
@RequiredArgsConstructor
public class ProjectTaskConfigController {

    private final ProjectTaskConfigService projectTaskConfigService;

    @SaCheckPermission("system:projectTask:list")
    @GetMapping("/list")
    public R<List<ProjectTaskConfig>> list(@RequestParam(required = false) String configType) {
        return R.ok(projectTaskConfigService.listByConfigType(configType));
    }

    @SaCheckPermission("system:projectTask:list")
    @GetMapping("/enabled")
    public R<List<ProjectTaskConfig>> listEnabled() {
        return R.ok(projectTaskConfigService.listEnabled());
    }

    @SaCheckPermission("system:projectTask:list")
    @GetMapping("/user/{userId}")
    public R<List<ProjectTaskConfig>> getByUserId(@PathVariable Long userId) {
        return R.ok(projectTaskConfigService.listByUserId(userId));
    }

    @SaCheckPermission("system:projectTask:query")
    @GetMapping("/{id}")
    public R<ProjectTaskConfig> getById(@PathVariable Long id) {
        return R.ok(projectTaskConfigService.getById(id));
    }

    @SaCheckPermission("system:projectTask:query")
    @GetMapping("/task")
    public R<ProjectTaskConfig> getTaskConfig() {
        return R.ok(projectTaskConfigService.getTaskConfig());
    }

    @SaCheckPermission("system:projectTask:query")
    @GetMapping("/project")
    public R<ProjectTaskConfig> getProjectConfig() {
        return R.ok(projectTaskConfigService.getProjectConfig());
    }

    @SaCheckPermission("system:projectTask:edit")
    @PostMapping("/")
    public R<Boolean> saveConfig(@RequestBody ProjectTaskConfig config) {
        return R.ok(projectTaskConfigService.saveConfig(config));
    }

    @SaCheckPermission("system:projectTask:edit")
    @DeleteMapping("/{id}")
    public R<Boolean> deleteByConfigId(@PathVariable Long id) {
        return R.ok(projectTaskConfigService.deleteByConfigId(id));
    }

    @SaCheckPermission("system:projectTask:edit")
    @DeleteMapping("/batch")
    public R<Boolean> deleteByIds(@RequestBody List<Long> ids) {
        return R.ok(projectTaskConfigService.deleteByIds(ids));
    }

    @SaCheckPermission("system:projectTask:edit")
    @PutMapping("/{id}/enable")
    public R<Boolean> enable(@PathVariable Long id) {
        ProjectTaskConfig config = new ProjectTaskConfig();
        config.setId(id);
        config.setEnabled("1");
        return R.ok(projectTaskConfigService.updateById(config));
    }

    @SaCheckPermission("system:projectTask:edit")
    @PutMapping("/{id}/disable")
    public R<Boolean> disable(@PathVariable Long id) {
        ProjectTaskConfig config = new ProjectTaskConfig();
        config.setId(id);
        config.setEnabled("0");
        return R.ok(projectTaskConfigService.updateById(config));
    }
}
