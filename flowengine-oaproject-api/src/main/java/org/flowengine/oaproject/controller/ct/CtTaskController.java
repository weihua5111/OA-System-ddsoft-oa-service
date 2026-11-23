package org.flowengine.oaproject.controller.ct;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.ct.dto.GanttViewVO;
import org.flowengine.oaproject.task.application.ct.dto.TaskCreateCmd;
import org.flowengine.oaproject.task.application.ct.dto.TaskUpdateCmd;
import org.flowengine.oaproject.task.application.ct.service.GanttAppService;
import org.flowengine.oaproject.task.application.ct.service.TaskCommandAppService;
import org.flowengine.oaproject.task.application.ct.service.TaskQueryAppService;
import org.flowengine.oaproject.task.application.ct.service.TaskStateAppService;
import org.flowengine.oaproject.task.application.ct.service.TaskStructureAppService;
import org.flowengine.oaproject.task.domain.ct.model.Task;
import org.flowengine.oaproject.task.domain.ct.model.TaskDependency;
import org.flowengine.oaproject.task.domain.ct.repository.TaskQuery;
import org.flowengine.oaproject.task.domain.ct.repository.TaskRepository;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

/**
 * 20261116-chenweihua：ct 任务控制器（重构 M0 契约，薄转发零业务）
 *
 * <p>与旧 /oa/task 并存双跑；新前端只对接本契约。路径 ID 一律 String 接收
 * 再解析（19 位雪花 ID 超 JS 安全整数）；状态变更唯一入口 transit。
 */
@RestController
@RequestMapping("/oa/ct")
@RequiredArgsConstructor
public class CtTaskController {

    private final TaskCommandAppService commandService;
    private final TaskQueryAppService queryService;
    private final TaskStateAppService stateService;
    private final TaskStructureAppService structureService;
    private final GanttAppService ganttService;

    @GetMapping("/task/page")
    @SaCheckPermission("ct:task:list")
    public R<TaskRepository.PageResult> page(TaskQuery query) {
        return R.ok(queryService.page(query));
    }

    @GetMapping("/task/statistics")
    @SaCheckPermission("ct:task:list")
    public R<TaskRepository.TaskStats> statistics(TaskQuery query) {
        return R.ok(queryService.statistics(query));
    }

    @GetMapping("/task/detail/{id}")
    @SaCheckPermission("ct:task:query")
    public R<Task> detail(@PathVariable String id) {
        Long taskId = parseId(id);
        return taskId == null ? R.fail("ID格式错误") : R.ok(queryService.detail(taskId));
    }

    @GetMapping("/task/detail/no/{taskNo}")
    @SaCheckPermission("ct:task:query")
    public R<Task> detailByNo(@PathVariable String taskNo) {
        return R.ok(queryService.detailByNo(taskNo));
    }

    @GetMapping("/task/children/{id}")
    @SaCheckPermission("ct:task:query")
    public R<List<Task>> children(@PathVariable String id) {
        Long taskId = parseId(id);
        return taskId == null ? R.fail("ID格式错误") : R.ok(queryService.children(taskId));
    }

    @PostMapping("/task/create")
    @SaCheckPermission("ct:task:add")
    public R<String> create(@RequestBody TaskCreateCmd cmd) {
        return R.ok("创建成功", String.valueOf(commandService.create(cmd)));
    }

    @PutMapping("/task/update")
    @SaCheckPermission("ct:task:edit")
    public R<Void> update(@RequestBody TaskUpdateCmd cmd) {
        commandService.update(cmd);
        return R.ok();
    }

    @DeleteMapping("/task/delete/{ids}")
    @SaCheckPermission("ct:task:remove")
    public R<Void> delete(@PathVariable String ids) {
        commandService.delete(parseIds(ids));
        return R.ok();
    }

    @PostMapping("/task/copy/{id}")
    @SaCheckPermission("ct:task:add")
    public R<String> copy(@PathVariable String id) {
        Long taskId = parseId(id);
        return taskId == null ? R.fail("ID格式错误") : R.ok("复制成功", String.valueOf(commandService.copy(taskId)));
    }

    @PutMapping("/task/assign/{id}")
    @SaCheckPermission("ct:task:assign")
    public R<Void> assign(@PathVariable String id, @RequestParam String newOwnerId) {
        Long taskId = parseId(id);
        Long ownerId = parseId(newOwnerId);
        if (taskId == null || ownerId == null) {
            return R.fail("ID格式错误");
        }
        commandService.assign(taskId, ownerId);
        return R.ok();
    }

    /** 状态流转唯一入口（结项/验收/重开/作废全部经此，守卫服务端装配） */
    @PutMapping("/task/transit/{id}")
    @SaCheckPermission("ct:task:transit")
    public R<Void> transit(@PathVariable String id, @RequestParam String toCode) {
        Long taskId = parseId(id);
        if (taskId == null) {
            return R.fail("ID格式错误");
        }
        stateService.transit(taskId, toCode);
        return R.ok();
    }

    @PutMapping("/task/progress/{id}")
    @SaCheckPermission("ct:task:edit")
    public R<Void> progress(@PathVariable String id, @RequestParam int value) {
        Long taskId = parseId(id);
        if (taskId == null) {
            return R.fail("ID格式错误");
        }
        commandService.updateProgress(taskId, value);
        return R.ok();
    }

    @PutMapping("/task/block/{id}")
    @SaCheckPermission("ct:task:edit")
    public R<Void> block(@PathVariable String id, @RequestParam(required = false) String reason) {
        Long taskId = parseId(id);
        if (taskId == null) {
            return R.fail("ID格式错误");
        }
        commandService.markBlocked(taskId, reason);
        return R.ok();
    }

    @PutMapping("/task/unblock/{id}")
    @SaCheckPermission("ct:task:edit")
    public R<Void> unblock(@PathVariable String id) {
        Long taskId = parseId(id);
        if (taskId == null) {
            return R.fail("ID格式错误");
        }
        commandService.clearBlocked(taskId);
        return R.ok();
    }

    @PutMapping("/task/move/{id}")
    @SaCheckPermission("ct:task:edit")
    public R<Void> move(@PathVariable String id, @RequestParam(required = false) String parentId) {
        Long taskId = parseId(id);
        if (taskId == null) {
            return R.fail("ID格式错误");
        }
        Long parent = parentId == null || parentId.isBlank() ? null : parseId(parentId);
        if (parentId != null && !parentId.isBlank() && parent == null) {
            return R.fail("ID格式错误");
        }
        structureService.move(taskId, parent);
        return R.ok();
    }

    @GetMapping("/task/layer")
    @SaCheckPermission("ct:task:list")
    public R<List<Task>> layer(@RequestParam(required = false) String setId,
                               @RequestParam(required = false) String parentId) {
        Long set = setId == null || setId.isBlank() ? null : parseId(setId);
        Long parent = parentId == null || parentId.isBlank() ? null : parseId(parentId);
        return R.ok(structureService.layer(set, parent));
    }

    @PostMapping("/task/dependency")
    @SaCheckPermission("ct:task:edit")
    public R<String> addDependency(@RequestParam String taskId, @RequestParam String targetTaskId,
                                   @RequestParam(required = false, defaultValue = "FS") String depType,
                                   @RequestParam(required = false, defaultValue = "0") Integer lagDays) {
        Long t = parseId(taskId);
        Long target = parseId(targetTaskId);
        if (t == null || target == null) {
            return R.fail("ID格式错误");
        }
        return R.ok("添加成功", String.valueOf(structureService.addDependency(t, target, depType, lagDays)));
    }

    @DeleteMapping("/task/dependency/{id}")
    @SaCheckPermission("ct:task:edit")
    public R<Void> removeDependency(@PathVariable String id) {
        Long depId = parseId(id);
        if (depId == null) {
            return R.fail("ID格式错误");
        }
        structureService.removeDependency(depId);
        return R.ok();
    }

    @GetMapping("/task/dependency/predecessors/{taskId}")
    @SaCheckPermission("ct:task:query")
    public R<List<TaskDependency>> predecessors(@PathVariable String taskId) {
        Long t = parseId(taskId);
        return t == null ? R.fail("ID格式错误") : R.ok(structureService.predecessors(t));
    }

    @GetMapping("/task/dependency/successors/{taskId}")
    @SaCheckPermission("ct:task:query")
    public R<List<TaskDependency>> successors(@PathVariable String taskId) {
        Long t = parseId(taskId);
        return t == null ? R.fail("ID格式错误") : R.ok(structureService.successors(t));
    }

    /** 甘特视图：CPM 关键路径/浮动时间真实下发 */
    @GetMapping("/view/gantt")
    @SaCheckPermission("ct:task:list")
    public R<GanttViewVO> gantt(@RequestParam String setId) {
        Long set = parseId(setId);
        return set == null ? R.fail("ID格式错误") : R.ok(ganttService.gantt(set));
    }

    private static Long parseId(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static List<Long> parseIds(String s) {
        List<Long> result = new ArrayList<>();
        if (s == null || s.isBlank()) {
            return result;
        }
        for (String part : s.split(",")) {
            Long id = parseId(part);
            if (id != null) {
                result.add(id);
            }
        }
        return result;
    }
}