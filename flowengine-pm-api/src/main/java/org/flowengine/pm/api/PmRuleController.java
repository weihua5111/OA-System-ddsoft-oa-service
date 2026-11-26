package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.pm.application.PmRuleApplicationService;
import org.flowengine.pm.domain.model.entity.PmRule;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 自动化规则接口（20261127-chenweihua，契约 05 §23）
 * <p>
 * 权限码 + 项目负责人双重校验（项目级判定在应用服务）。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/rule")
public class PmRuleController {

    private final PmRuleApplicationService ruleService;

    @SaCheckPermission("pm:rule:query")
    @GetMapping("/list")
    public R<List<PmRule>> list(@RequestParam String projectId) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("projectId格式错误");
        }
        return R.ok(ruleService.list(pid));
    }

    @SaCheckPermission("pm:rule:add")
    @PostMapping
    public R<String> add(@RequestBody PmRule entity) {
        return R.ok("成功", String.valueOf(ruleService.insert(entity)));
    }

    @SaCheckPermission("pm:rule:edit")
    @PutMapping
    public R<Integer> edit(@RequestBody PmRule entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        return R.ok(ruleService.update(entity));
    }

    @SaCheckPermission("pm:rule:edit")
    @PostMapping("/{id}/toggle")
    public R<Integer> toggle(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(ruleService.toggle(longId));
    }

    @SaCheckPermission("pm:rule:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的规则");
        }
        ruleService.delete(idList);
        return R.ok();
    }
}