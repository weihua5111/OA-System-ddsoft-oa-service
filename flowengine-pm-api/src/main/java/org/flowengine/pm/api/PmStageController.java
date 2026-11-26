package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.pm.application.PmStageApplicationService;
import org.flowengine.pm.domain.model.entity.PmStage;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 阶段与关口接口（20261127-chenweihua，契约 05 §6）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/stage")
public class PmStageController {

    private final PmStageApplicationService stageService;

    @SaCheckPermission("pm:stage:query")
    @GetMapping("/list")
    public R<List<PmStage>> list(@RequestParam String projectId) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("项目ID格式错误");
        }
        return R.ok(stageService.list(pid));
    }

    /** StageGateCmd：id + checklistJson? + result(go/kill/hold/recycle) + note? */
    @SaCheckPermission("pm:stage:edit")
    @PutMapping("/gate")
    public R<Void> gate(@RequestBody Map<String, String> cmd) {
        Long id = PmIds.parse(cmd.get("id"));
        if (id == null) {
            return R.fail("ID不能为空");
        }
        stageService.gate(id, cmd.get("checklistJson"), cmd.get("result"), cmd.get("note"));
        return R.ok();
    }

    @SaCheckPermission("pm:stage:edit")
    @PostMapping("/{id}/advance")
    public R<Void> advance(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        stageService.advance(longId);
        return R.ok();
    }

    @SaCheckPermission("pm:stage:edit")
    @PutMapping
    public R<Integer> edit(@RequestBody PmStage entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        return R.ok(stageService.update(entity));
    }
}