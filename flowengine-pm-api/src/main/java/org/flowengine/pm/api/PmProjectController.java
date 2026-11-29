package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.pm.application.PmProjectApplicationService;
import org.flowengine.pm.domain.model.config.PmConfigModel;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 项目/立项接口（20261127-chenweihua，契约 05 §3）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/project")
public class PmProjectController {

    private final PmProjectApplicationService projectService;

    @SaCheckPermission("pm:project:query")
    @GetMapping("/page")
    public R<TableDataInfo<PmProject>> page(@RequestParam(defaultValue = "1") Integer pageNum,
                                            @RequestParam(defaultValue = "10") Integer pageSize,
                                            @RequestParam(required = false) String name,
                                            @RequestParam(required = false) String status,
                                            @RequestParam(required = false) String typeCode,
                                            @RequestParam(required = false) String programId,
                                            @RequestParam(required = false) String managerId) {
        return R.ok(TableDataInfo.build(projectService.page(pageNum, pageSize, name, status, typeCode,
                PmIds.parse(programId), PmIds.parse(managerId))));
    }

    @SaCheckPermission("pm:project:query")
    @GetMapping("/my")
    public R<List<PmProject>> my() {
        return R.ok(projectService.my());
    }

    @SaCheckPermission("pm:project:query")
    @GetMapping("/{id}")
    public R<PmProject> get(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(projectService.get(longId));
    }

    @SaCheckPermission("pm:project:query")
    @GetMapping("/{id}/overview")
    public R<Map<String, Object>> overview(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(projectService.overview(longId));
    }

    /**
     * 能力协商（20261128-chenweihua）：返回当前用户在该项目的角色、权限点、可见性与可写状态。
     * 前端用 v-pm-perm / usePmCaps 裁剪按钮与列，避免「全按钮可见、点击 403」。
     * 只读接口，用 query 权限即可——非成员也要能拿到「不可见」的判定结果。
     */
    @SaCheckPermission("pm:project:query")
    @GetMapping("/{id}/capabilities")
    public R<Map<String, Object>> capabilities(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(projectService.capabilities(longId));
    }

    @SaCheckPermission("pm:project:add")
    @PostMapping
    public R<String> add(@RequestBody PmProject entity) {
        return R.ok("成功", String.valueOf(projectService.create(entity)));
    }

    @SaCheckPermission("pm:project:edit")
    @PutMapping
    public R<Integer> edit(@RequestBody PmProject entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        return R.ok(projectService.update(entity));
    }

    @SaCheckPermission("pm:project:edit")
    @PostMapping("/{id}/submit-review")
    public R<Void> submitReview(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        projectService.submitReview(longId);
        return R.ok();
    }

    @SaCheckPermission("pm:project:review")
    @PostMapping("/{id}/review")
    public R<Void> review(@PathVariable String id, @RequestBody Map<String, String> cmd) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        projectService.review(longId, cmd.get("result"), cmd.get("note"));
        return R.ok();
    }

    @SaCheckPermission("pm:project:edit")
    @PostMapping("/{id}/start")
    public R<Void> start(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        projectService.start(longId);
        return R.ok();
    }

    @SaCheckPermission("pm:project:edit")
    @PostMapping("/{id}/cancel")
    public R<Void> cancel(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        projectService.cancel(longId);
        return R.ok();
    }

    @SaCheckPermission("pm:project:archive")
    @PostMapping("/{id}/archive")
    public R<Void> archive(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        projectService.archive(longId, false);
        return R.ok();
    }

    @SaCheckPermission("pm:project:archive")
    @PostMapping("/{id}/unarchive")
    public R<Void> unarchive(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        projectService.archive(longId, true);
        return R.ok();
    }

    @SaCheckPermission("pm:project:query")
    @GetMapping("/{id}/config")
    public R<PmConfigModel> config(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(projectService.getConfig(longId));
    }

    @SaCheckPermission("pm:project:edit")
    @PutMapping("/{id}/config")
    public R<Integer> updateConfig(@PathVariable String id, @RequestBody Map<String, String> body) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(projectService.updateConfig(longId, body.get("configJson")));
    }

    @SaCheckPermission("pm:project:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的项目");
        }
        projectService.delete(idList);
        return R.ok();
    }
}