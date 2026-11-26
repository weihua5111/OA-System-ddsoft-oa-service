package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.pm.application.PmStakeholderApplicationService;
import org.flowengine.pm.domain.model.entity.PmStakeholder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 干系人接口（20261127-chenweihua，契约 05 §5）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/stakeholder")
public class PmStakeholderController {

    private final PmStakeholderApplicationService stakeholderService;

    @SaCheckPermission("pm:stakeholder:query")
    @GetMapping("/list")
    public R<List<PmStakeholder>> list(@RequestParam String projectId) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("项目ID格式错误");
        }
        return R.ok(stakeholderService.list(pid));
    }

    @SaCheckPermission("pm:stakeholder:add")
    @PostMapping
    public R<String> add(@RequestBody PmStakeholder entity) {
        return R.ok("成功", String.valueOf(stakeholderService.insert(entity)));
    }

    @SaCheckPermission("pm:stakeholder:edit")
    @PutMapping
    public R<Void> edit(@RequestBody PmStakeholder entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        stakeholderService.update(entity);
        return R.ok();
    }

    @SaCheckPermission("pm:stakeholder:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的干系人");
        }
        stakeholderService.delete(idList);
        return R.ok();
    }
}