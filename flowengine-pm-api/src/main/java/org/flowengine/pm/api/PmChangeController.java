package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.pm.application.PmChangeApplicationService;
import org.flowengine.pm.domain.model.entity.PmChange;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 变更请求接口（20261127-chenweihua，契约 05 §15）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/change")
public class PmChangeController {

    private final PmChangeApplicationService changeService;

    @SaCheckPermission("pm:change:query")
    @GetMapping("/page")
    public R<TableDataInfo<PmChange>> page(@RequestParam(defaultValue = "1") Integer pageNum,
                                           @RequestParam(defaultValue = "10") Integer pageSize,
                                           @RequestParam(required = false) String projectId,
                                           @RequestParam(required = false) String status) {
        return R.ok(TableDataInfo.build(changeService.page(pageNum, pageSize, PmIds.parse(projectId), status)));
    }

    @SaCheckPermission("pm:change:query")
    @GetMapping("/{id}")
    public R<PmChange> get(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(changeService.get(longId));
    }

    @SaCheckPermission("pm:change:add")
    @PostMapping
    public R<String> add(@RequestBody PmChange entity) {
        return R.ok("成功", String.valueOf(changeService.insert(entity)));
    }

    @SaCheckPermission("pm:change:edit")
    @PutMapping
    public R<Integer> edit(@RequestBody PmChange entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        return R.ok(changeService.update(entity));
    }

    @SaCheckPermission("pm:change:decide")
    @PostMapping("/{id}/decide")
    public R<Void> decide(@PathVariable String id, @RequestBody Map<String, String> cmd) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        changeService.decide(longId, cmd.get("result"), cmd.get("note"));
        return R.ok();
    }

    @SaCheckPermission("pm:change:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的变更");
        }
        changeService.delete(idList);
        return R.ok();
    }
}