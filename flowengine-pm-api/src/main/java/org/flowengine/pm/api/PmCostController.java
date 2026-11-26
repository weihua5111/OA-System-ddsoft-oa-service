package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.pm.application.PmCostApplicationService;
import org.flowengine.pm.domain.model.entity.PmCostRecord;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 费用记录接口（20261127-chenweihua，契约 05 §17，权限码复用 budget:*）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/cost")
public class PmCostController {

    private final PmCostApplicationService costService;

    @SaCheckPermission("pm:budget:query")
    @GetMapping("/page")
    public R<TableDataInfo<PmCostRecord>> page(@RequestParam(defaultValue = "1") Integer pageNum,
                                               @RequestParam(defaultValue = "10") Integer pageSize,
                                               @RequestParam(required = false) String projectId) {
        return R.ok(TableDataInfo.build(costService.page(pageNum, pageSize, PmIds.parse(projectId))));
    }

    @SaCheckPermission("pm:budget:add")
    @PostMapping
    public R<String> add(@RequestBody PmCostRecord entity) {
        return R.ok("成功", String.valueOf(costService.insert(entity)));
    }

    @SaCheckPermission("pm:budget:edit")
    @PutMapping
    public R<Void> edit(@RequestBody PmCostRecord entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        costService.update(entity);
        return R.ok();
    }

    @SaCheckPermission("pm:budget:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的费用记录");
        }
        costService.delete(idList);
        return R.ok();
    }
}