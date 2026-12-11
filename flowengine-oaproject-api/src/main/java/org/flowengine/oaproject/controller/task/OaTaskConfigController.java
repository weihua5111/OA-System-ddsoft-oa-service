package org.flowengine.oaproject.controller.task;

import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.controller.task.dto.CollabTagDTO;
import org.flowengine.oaproject.controller.task.dto.CollabTaskFieldDefDTO;
import org.flowengine.oaproject.controller.task.dto.CollabTaskFormDTO;
import org.flowengine.oaproject.controller.task.dto.CollabTaskSetDTO;
import org.flowengine.oaproject.controller.task.dto.CollabTaskStatusConfigDTO;
import org.flowengine.oaproject.controller.task.dto.CollabTaskViewDTO;
import org.flowengine.oaproject.task.application.service.OaTaskConfigService;
import org.flowengine.oaproject.task.domain.model.CollabTaskForm;
import org.flowengine.oaproject.task.domain.model.CollabTaskStatusConfig;
import cn.dev33.satoken.annotation.SaCheckPermission;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 任务配置（P2-01 自定义字段 / P2-02 状态工作流 / P2-05 标签 / P2-06 任务集 /
 * P3-08 保存视图 / P2-15 收集表单）
 *
 */
@RestController
@RequestMapping("/oa/task/config")
public class OaTaskConfigController extends OaTaskBaseController {

    private final OaTaskConfigService configService;
    private final org.flowengine.oaproject.task.application.service.OaTaskService taskService;

    public OaTaskConfigController(OaTaskConfigService configService,
                                  org.flowengine.oaproject.task.application.service.OaTaskService taskService) {
        this.configService = configService;
        this.taskService = taskService;
    }

    private Long uid() {
        return getCurrentUserId();
    }

    // ---- 自定义字段 ----
    @GetMapping("/field/list")
    public R<?> listFields(@RequestParam(required = false) Long projectId) {
        return R.ok(configService.listFields(projectId));
    }

    @PostMapping("/field/save")
    @SaCheckPermission("task:task:edit")
    public R<?> saveField(@RequestBody CollabTaskFieldDefDTO po) {
        return R.ok(configService.saveField(po, uid()));
    }

    @DeleteMapping("/field/{id}")
    @SaCheckPermission("task:task:edit")
    public R<?> deleteField(@PathVariable Long id) {
        configService.deleteField(id);
        return R.ok();
    }

    // ---- 状态工作流 ----
    @GetMapping("/status/list")
    public R<?> listStatus(@RequestParam(required = false) Long projectId) {
        return R.ok(configService.listStatusConfig(projectId));
    }

    @GetMapping("/status/next")
    public R<?> nextStatuses(@RequestParam(required = false) Long projectId, @RequestParam Integer from) {
        return R.ok(configService.nextStatuses(projectId, from));
    }

    @PostMapping("/status/save")
    @SaCheckPermission("task:task:edit")
    public R<?> saveStatus(@RequestBody List<CollabTaskStatusConfigDTO> configs) {
        // 服务签名收领域接口（List<CollabTaskStatusConfig>）；泛型不协变，
        // 故此处显式拷贝一份（DTO 实现领域接口，元素无需转换）。
        List<CollabTaskStatusConfig> items = new ArrayList<>(configs);
        configService.saveStatusConfig(items, uid());
        return R.ok();
    }

    // ---- 标签 ----
    @GetMapping("/tag/list")
    public R<?> listTags() {
        return R.ok(configService.listTags());
    }

    @PostMapping("/tag/save")
    @SaCheckPermission("task:task:edit")
    public R<?> saveTag(@RequestBody CollabTagDTO po) {
        return R.ok(configService.saveTag(po, uid()));
    }

    @DeleteMapping("/tag/{id}")
    @SaCheckPermission("task:task:edit")
    public R<?> deleteTag(@PathVariable Long id) {
        configService.deleteTag(id);
        return R.ok();
    }

    @PostMapping("/tag/task/{taskId}")
    @SaCheckPermission("task:task:edit")
    public R<?> tagTask(@PathVariable Long taskId, @RequestBody List<Long> tagIds) {
        configService.tagTask(taskId, tagIds);
        return R.ok();
    }

    @GetMapping("/tag/task/{taskId}")
    public R<?> taskTags(@PathVariable Long taskId) {
        return R.ok(configService.taskTagIds(taskId));
    }

    // ---- 任务集 ----
    @GetMapping("/set/list")
    public R<?> listSets(@RequestParam(required = false) Long projectId) {
        return R.ok(configService.listSets(projectId));
    }

    @PostMapping("/set/save")
    @SaCheckPermission("task:task:edit")
    public R<?> saveSet(@RequestBody CollabTaskSetDTO po) {
        return R.ok(configService.saveSet(po, uid()));
    }

    @DeleteMapping("/set/{id}")
    @SaCheckPermission("task:task:edit")
    public R<?> deleteSet(@PathVariable Long id) {
        configService.deleteSet(id);
        return R.ok();
    }

    // ---- 保存视图 ----
    @GetMapping("/view/list")
    public R<?> listViews() {
        return R.ok(configService.listViews(uid()));
    }

    @PostMapping("/view/save")
    public R<?> saveView(@RequestBody CollabTaskViewDTO po) {
        return R.ok(configService.saveView(po, uid()));
    }

    @DeleteMapping("/view/{id}")
    public R<?> deleteView(@PathVariable Long id) {
        configService.deleteView(id, uid());
        return R.ok();
    }

    // ---- 收集表单 ----
    @GetMapping("/form/list")
    @SaCheckPermission("task:task:edit")
    public R<?> listForms() {
        return R.ok(configService.listForms());
    }

    @PostMapping("/form/save")
    @SaCheckPermission("task:task:edit")
    public R<?> saveForm(@RequestBody CollabTaskFormDTO po) {
        return R.ok(configService.saveForm(po, uid()));
    }

    @DeleteMapping("/form/{id}")
    @SaCheckPermission("task:task:edit")
    public R<?> deleteForm(@PathVariable Long id) {
        configService.deleteForm(id);
        return R.ok();
    }

    /** 公开表单定义（token 访问，无需登录） */
    @GetMapping("/form/public/{token}")
    public R<?> publicForm(@PathVariable String token) {
        CollabTaskForm form = configService.formByToken(token);
        if (form == null) {
            return R.fail("表单不存在或已停用");
        }
        return R.ok(Map.of("name", form.getName(), "fieldMapping", form.getFieldMapping() == null ? "{}" : form.getFieldMapping()));
    }

    /** 公开表单提交 → 自动建任务（P2-15，token 访问，无需登录） */
    @PostMapping("/form/submit/{token}")
    public R<?> submitForm(@PathVariable String token, @RequestBody Map<String, Object> body) {
        CollabTaskForm form = configService.formByToken(token);
        if (form == null) {
            return R.fail("表单不存在或已停用");
        }
        String title = String.valueOf(body.getOrDefault("title", ""));
        if (title.isBlank()) {
            return R.fail("标题必填");
        }
        String description = String.valueOf(body.getOrDefault("description", ""));
        // 表单收集的任务只挂项目，不关联业务单据（bizType/bizId/bizName 留空）
        org.flowengine.oaproject.task.application.dto.OaTaskCreateDTO dto =
                new org.flowengine.oaproject.task.application.dto.OaTaskCreateDTO(
                        title, description, null, null, 2, null, form.getProjectId(), null, null,
                        null, null, null, 0, 1,
                        // 故事点：表单收集场景不采集该字段，显式传 null
                        null,
                        null, null, null, null, 2, form.getCreateBy(), null, null, null, null,
                        null, null, null);
        Long taskId = taskService.createTask(dto, form.getCreateBy() == null ? 0L : form.getCreateBy(), "表单收集");
        return R.ok(taskId);
    }
}