package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.pm.application.PmTaskApplicationService;
import org.flowengine.pm.domain.model.entity.PmActivity;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.model.entity.PmTaskDep;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * WBS 任务接口（，契约 05 §8）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/task")
public class PmTaskController {

    private static final ObjectMapper MAPPER = new ObjectMapper().registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule()).disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private final PmTaskApplicationService taskService;

    @SaCheckPermission("pm:task:query")
    @GetMapping("/page")
    public R<TableDataInfo<PmTask>> page(@RequestParam String projectId,
                                         @RequestParam(defaultValue = "1") Integer pageNum,
                                         @RequestParam(defaultValue = "20") Integer pageSize,
                                         @RequestParam(required = false) String title,
                                         @RequestParam(required = false) String status,
                                         @RequestParam(required = false) String statusCategory,
                                         @RequestParam(required = false) String assigneeId,
                                         @RequestParam(required = false) String priority,
                                         @RequestParam(required = false) String iterationId,
                                         @RequestParam(required = false) String itemType,
                                         @RequestParam(required = false) String parentId,
                                         @RequestParam(required = false) String keyword) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("项目ID格式错误");
        }
        return R.ok(TableDataInfo.build(taskService.page(pid, pageNum, pageSize, title, status, statusCategory,
                PmIds.parse(assigneeId), priority, PmIds.parse(iterationId), itemType, PmIds.parse(parentId), keyword)));
    }

    /**
     * 项目任务补同步到任务中心总表（20261206-chenweihua）
     *
     * <p>历史项目任务没有任务中心副本时，详情入口先调本接口按项目补齐再跳转；
     * 幂等，可重复调用，返回本次补发的任务条数。
     */
    @SaCheckPermission("pm:task:query")
    @PostMapping("/sync-project/{projectId}")
    public R<Integer> syncProject(@PathVariable String projectId) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("项目ID格式错误");
        }
        return R.ok(taskService.syncProjectTasks(pid));
    }

    @SaCheckPermission("pm:task:query")
    @GetMapping("/tree")
    public R<List<Map<String, Object>>> tree(@RequestParam String projectId,
                                             @RequestParam(required = false) String iterationId) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("项目ID格式错误");
        }
        return R.ok(taskService.tree(pid, PmIds.parse(iterationId)));
    }

    @SaCheckPermission("pm:task:query")
    @GetMapping("/gantt")
    public R<Map<String, Object>> gantt(@RequestParam String projectId,
                                        @RequestParam(required = false) String iterationId) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("项目ID格式错误");
        }
        return R.ok(taskService.gantt(pid, PmIds.parse(iterationId)));
    }

    @SaCheckPermission("pm:task:query")
    @GetMapping("/kanban")
    public R<Map<String, Object>> kanban(@RequestParam String projectId,
                                         @RequestParam(required = false) String iterationId) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("项目ID格式错误");
        }
        return R.ok(taskService.kanban(pid, PmIds.parse(iterationId)));
    }

    @SaCheckPermission("pm:task:query")
    @GetMapping("/calendar")
    public R<List<Map<String, Object>>> calendar(@RequestParam String projectId,
                                                 @RequestParam(required = false) String month) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("项目ID格式错误");
        }
        return R.ok(taskService.calendar(pid, month));
    }

    @SaCheckPermission("pm:task:schedule")
    @PostMapping("/schedule")
    public R<Map<String, Object>> schedule(@RequestBody Map<String, String> body) {
        Long pid = PmIds.parse(body.get("projectId"));
        if (pid == null) {
            return R.fail("项目ID格式错误");
        }
        return R.ok(taskService.schedule(pid));
    }

    @SaCheckPermission("pm:task:query")
    @GetMapping("/{id}")
    public R<Map<String, Object>> get(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(taskService.get(longId));
    }

    @SaCheckPermission("pm:task:add")
    @PostMapping
    @SuppressWarnings("unchecked")
    public R<String> add(@RequestBody Map<String, Object> body) {
        List<Long> participants = toIds(body.remove("participants"));
        List<Long> watchers = toIds(body.remove("watchers"));
        PmTask entity = MAPPER.convertValue(body, PmTask.class);
        return R.ok("成功", String.valueOf(taskService.create(entity, participants, watchers)));
    }

    private List<Long> toIds(Object o) {
        List<Long> out = new ArrayList<>();
        if (o instanceof List<?> list) {
            for (Object item : list) {
                Long id = PmIds.parse(String.valueOf(item));
                if (id != null) {
                    out.add(id);
                }
            }
        }
        return out;
    }

    @SaCheckPermission("pm:task:edit")
    @PutMapping
    public R<Integer> edit(@RequestBody PmTask entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        return R.ok(taskService.update(entity));
    }

    @SaCheckPermission("pm:task:transition")
    @PostMapping("/{id}/transition")
    public R<Void> transition(@PathVariable String id, @RequestBody Map<String, String> cmd) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        taskService.transition(longId, cmd.get("status"), cmd.get("comment"));
        return R.ok();
    }

    @SaCheckPermission("pm:task:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的任务");
        }
        taskService.delete(idList);
        return R.ok();
    }

    @SaCheckPermission("pm:task:edit")
    @PostMapping("/batch")
    @SuppressWarnings("unchecked")
    public R<List<Map<String, Object>>> batch(@RequestBody Map<String, Object> cmd) {
        List<Long> ids = toIds(cmd.get("ids"));
        if (ids.isEmpty()) {
            return R.fail("请选择任务");
        }
        Map<String, Object> payload = cmd.get("payload") instanceof Map ? (Map<String, Object>) cmd.get("payload") : Map.of();
        return R.ok(taskService.batch(ids, (String) cmd.get("action"), payload));
    }

    @SaCheckPermission("pm:task:edit")
    @PutMapping("/{id}/move")
    public R<Void> move(@PathVariable String id, @RequestBody Map<String, String> cmd) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        taskService.move(longId, PmIds.parse(cmd.get("parentId")), cmd.get("beforeId"), cmd.get("afterId"));
        return R.ok();
    }

    @SaCheckPermission("pm:task:edit")
    @PutMapping("/{id}/rank")
    public R<String> rank(@PathVariable String id, @RequestBody Map<String, String> cmd) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok("成功", taskService.rank(longId, cmd.get("beforeId"), cmd.get("afterId")));
    }

    @SaCheckPermission("pm:task:query")
    @GetMapping("/{id}/deps")
    public R<List<PmTaskDep>> deps(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(taskService.deps(longId));
    }

    @SaCheckPermission("pm:task:edit")
    @PostMapping("/dep")
    public R<String> addDep(@RequestBody Map<String, Object> cmd) {
        Long projectId = PmIds.parse(String.valueOf(cmd.get("projectId")));
        Long predId = PmIds.parse(String.valueOf(cmd.get("predId")));
        Long succId = PmIds.parse(String.valueOf(cmd.get("succId")));
        if (projectId == null || predId == null || succId == null) {
            return R.fail("ID格式错误");
        }
        Integer lag = cmd.get("lagDays") == null ? 0 : Integer.valueOf(String.valueOf(cmd.get("lagDays")));
        return R.ok("成功", String.valueOf(taskService.addDep(projectId, predId, succId, (String) cmd.get("depType"), lag)));
    }

    @SaCheckPermission("pm:task:edit")
    @DeleteMapping("/dep/{ids}")
    public R<Void> removeDep(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的依赖");
        }
        taskService.deleteDeps(idList);
        return R.ok();
    }

    @SaCheckPermission("pm:task:query")
    @GetMapping("/{id}/activities")
    public R<TableDataInfo<PmActivity>> activities(@PathVariable String id,
                                                   @RequestParam(defaultValue = "1") Integer pageNum,
                                                   @RequestParam(defaultValue = "20") Integer pageSize) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(TableDataInfo.build(taskService.activities(longId, pageNum, pageSize)));
    }
}