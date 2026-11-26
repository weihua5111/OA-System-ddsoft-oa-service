package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.pm.application.PmIterationApplicationService;
import org.flowengine.pm.domain.model.entity.PmIteration;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 迭代接口（20261127-chenweihua，契约 05 §9）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/iteration")
public class PmIterationController {

    private final PmIterationApplicationService iterationService;

    @SaCheckPermission("pm:iteration:query")
    @GetMapping("/list")
    public R<List<PmIteration>> list(@RequestParam String projectId) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("projectId格式错误");
        }
        return R.ok(iterationService.list(pid));
    }

    @SaCheckPermission("pm:iteration:add")
    @PostMapping
    public R<String> add(@RequestBody PmIteration entity) {
        return R.ok("成功", String.valueOf(iterationService.insert(entity)));
    }

    @SaCheckPermission("pm:iteration:edit")
    @PutMapping
    public R<Integer> edit(@RequestBody PmIteration entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        return R.ok(iterationService.update(entity));
    }

    @SaCheckPermission("pm:iteration:edit")
    @PostMapping("/{id}/start")
    public R<Void> start(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        iterationService.start(longId);
        return R.ok();
    }

    /** CloseCmd：unfinishedTarget=backlog/iteration，targetIterationId 仅 iteration 时必填（字符串防精度丢失） */
    @SaCheckPermission("pm:iteration:edit")
    @PostMapping("/{id}/close")
    public R<Void> close(@PathVariable String id, @RequestBody(required = false) Map<String, String> cmd) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        String unfinishedTarget = cmd == null ? null : cmd.get("unfinishedTarget");
        Long targetIterationId = cmd == null ? null : PmIds.parse(cmd.get("targetIterationId"));
        iterationService.close(longId, unfinishedTarget, targetIterationId);
        return R.ok();
    }

    @SaCheckPermission("pm:iteration:query")
    @GetMapping("/{id}/burndown")
    public R<Map<String, Object>> burndown(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(iterationService.burndown(longId));
    }

    @SaCheckPermission("pm:iteration:query")
    @GetMapping("/velocity")
    public R<Map<String, Object>> velocity(@RequestParam String projectId) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("projectId格式错误");
        }
        return R.ok(iterationService.velocity(pid));
    }

    @SaCheckPermission("pm:iteration:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的迭代");
        }
        iterationService.delete(idList);
        return R.ok();
    }
}