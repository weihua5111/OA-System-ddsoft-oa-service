package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.pm.application.PmBaselineApplicationService;
import org.flowengine.pm.domain.model.entity.PmBaseline;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 基线接口（20261127-chenweihua，契约 05 §10）
 * <p>
 * 契约权限只有 query/freeze/reset 三档：删除属基线管理动作，归 reset 档。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/baseline")
public class PmBaselineController {

    private final PmBaselineApplicationService baselineService;

    @SaCheckPermission("pm:baseline:query")
    @GetMapping("/list")
    public R<List<PmBaseline>> list(@RequestParam String projectId) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("projectId格式错误");
        }
        return R.ok(baselineService.list(pid));
    }

    /** FreezeCmd：name,remark；projectId 走查询参数（基线归属项目由调用方指定） */
    @SaCheckPermission("pm:baseline:freeze")
    @PostMapping("/freeze")
    public R<String> freeze(@RequestParam String projectId,
                            @RequestBody(required = false) Map<String, String> cmd) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("projectId格式错误");
        }
        String name = cmd == null ? null : cmd.get("name");
        String remark = cmd == null ? null : cmd.get("remark");
        return R.ok("成功", String.valueOf(baselineService.freeze(pid, name, remark)));
    }

    @SaCheckPermission("pm:baseline:query")
    @GetMapping("/{id}/compare")
    public R<List<Map<String, Object>>> compare(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(baselineService.compare(longId));
    }

    /** ResetCmd：changeId（必填，须已批准）,name */
    @SaCheckPermission("pm:baseline:reset")
    @PostMapping("/reset")
    public R<String> reset(@RequestBody Map<String, String> cmd) {
        Long changeId = cmd == null ? null : PmIds.parse(cmd.get("changeId"));
        if (changeId == null) {
            return R.fail("changeId不能为空且格式必须正确");
        }
        return R.ok("成功", String.valueOf(baselineService.reset(changeId, cmd.get("name"))));
    }

    @SaCheckPermission("pm:baseline:reset")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的基线");
        }
        baselineService.delete(idList);
        return R.ok();
    }
}