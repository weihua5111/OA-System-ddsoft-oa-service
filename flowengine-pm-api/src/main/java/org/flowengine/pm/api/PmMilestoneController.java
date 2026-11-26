package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.pm.application.PmMilestoneApplicationService;
import org.flowengine.pm.domain.model.entity.PmMilestone;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 里程碑接口（20261127-chenweihua，契约 05 §7）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/milestone")
public class PmMilestoneController {

    private final PmMilestoneApplicationService milestoneService;

    @SaCheckPermission("pm:milestone:query")
    @GetMapping("/page")
    public R<TableDataInfo<PmMilestone>> page(@RequestParam String projectId,
                                              @RequestParam(defaultValue = "1") Integer pageNum,
                                              @RequestParam(defaultValue = "10") Integer pageSize) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("项目ID格式错误");
        }
        return R.ok(TableDataInfo.build(milestoneService.page(pid, pageNum, pageSize)));
    }

    @SaCheckPermission("pm:milestone:query")
    @GetMapping("/{id}")
    public R<PmMilestone> get(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(milestoneService.get(longId));
    }

    @SaCheckPermission("pm:milestone:add")
    @PostMapping
    public R<String> add(@RequestBody PmMilestone entity) {
        return R.ok("成功", String.valueOf(milestoneService.insert(entity)));
    }

    @SaCheckPermission("pm:milestone:edit")
    @PutMapping
    public R<Integer> edit(@RequestBody PmMilestone entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        return R.ok(milestoneService.update(entity));
    }

    @SaCheckPermission("pm:milestone:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的里程碑");
        }
        milestoneService.delete(idList);
        return R.ok();
    }

    /** AcceptCmd：result(accepted/rejected) + note?（rejected 必填） */
    @SaCheckPermission("pm:milestone:edit")
    @PostMapping("/{id}/accept")
    public R<Void> accept(@PathVariable String id, @RequestBody Map<String, String> cmd) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        milestoneService.accept(longId, cmd.get("result"), cmd.get("note"));
        return R.ok();
    }
}