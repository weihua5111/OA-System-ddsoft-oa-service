package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.pm.application.PmBudgetApplicationService;
import org.flowengine.pm.domain.model.entity.PmBudgetItem;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 预算与挣值接口（20261127-chenweihua，契约 05 §16）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/budget")
public class PmBudgetController {

    private final PmBudgetApplicationService budgetService;

    @SaCheckPermission("pm:budget:query")
    @GetMapping("/items")
    public R<List<PmBudgetItem>> items(@RequestParam(required = false) String projectId) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("projectId不能为空");
        }
        return R.ok(budgetService.items(pid));
    }

    @SaCheckPermission("pm:budget:add")
    @PostMapping("/item")
    public R<String> addItem(@RequestBody PmBudgetItem entity) {
        return R.ok("成功", String.valueOf(budgetService.insert(entity)));
    }

    @SaCheckPermission("pm:budget:edit")
    @PutMapping("/item")
    public R<Integer> editItem(@RequestBody PmBudgetItem entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        return R.ok(budgetService.update(entity));
    }

    @SaCheckPermission("pm:budget:remove")
    @DeleteMapping("/item/{ids}")
    public R<Void> removeItems(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的预算行");
        }
        budgetService.delete(idList);
        return R.ok();
    }

    @SaCheckPermission("pm:budget:query")
    @GetMapping("/summary")
    public R<Map<String, Object>> summary(@RequestParam(required = false) String projectId,
                                          @RequestParam(required = false) String eacMode) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("projectId不能为空");
        }
        return R.ok(budgetService.summary(pid, eacMode));
    }

    /** 20261127-chenweihua：挣值历史趋势（每日快照），契约补充端点 */
    @SaCheckPermission("pm:budget:query")
    @GetMapping("/evm-trend")
    public R<java.util.List<Map<String, Object>>> evmTrend(@RequestParam String projectId,
                                                           @RequestParam(required = false) String dateFrom,
                                                           @RequestParam(required = false) String dateTo) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("projectId不能为空");
        }
        java.time.LocalDate from = dateFrom == null || dateFrom.isBlank() ? null : java.time.LocalDate.parse(dateFrom);
        java.time.LocalDate to = dateTo == null || dateTo.isBlank() ? null : java.time.LocalDate.parse(dateTo);
        return R.ok(budgetService.evmTrend(pid, from, to));
    }
}