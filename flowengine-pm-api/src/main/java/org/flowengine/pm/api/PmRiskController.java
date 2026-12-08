package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.pm.application.PmRiskApplicationService;
import org.flowengine.pm.domain.model.entity.PmRisk;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 风险登记册接口（，契约 05 §13）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/risk")
public class PmRiskController {

    private final PmRiskApplicationService riskService;

    @SaCheckPermission("pm:risk:query")
    @GetMapping("/page")
    public R<TableDataInfo<PmRisk>> page(@RequestParam(defaultValue = "1") Integer pageNum,
                                         @RequestParam(defaultValue = "10") Integer pageSize,
                                         @RequestParam(required = false) String projectId,
                                         @RequestParam(required = false) String status,
                                         @RequestParam(required = false) String level) {
        return R.ok(TableDataInfo.build(riskService.page(pageNum, pageSize, PmIds.parse(projectId), status, level)));
    }

    /** 20261206-chenweihua：总览跨项目高分风险，按项目可见性过滤 */
    @SaCheckPermission("pm:risk:query")
    @GetMapping("/top-red")
    public R<List<PmRisk>> topRed(@RequestParam(required = false, defaultValue = "5") Integer limit) {
        return R.ok(riskService.topRed(limit == null ? 5 : limit));
    }

    @SaCheckPermission("pm:risk:query")
    @GetMapping("/{id}")
    public R<PmRisk> get(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(riskService.get(longId));
    }

    @SaCheckPermission("pm:risk:add")
    @PostMapping
    public R<String> add(@RequestBody PmRisk entity) {
        return R.ok("成功", String.valueOf(riskService.insert(entity)));
    }

    @SaCheckPermission("pm:risk:edit")
    @PutMapping
    public R<Integer> edit(@RequestBody PmRisk entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        return R.ok(riskService.update(entity));
    }

    @SaCheckPermission("pm:risk:edit")
    @PostMapping("/{id}/to-issue")
    public R<String> toIssue(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok("成功", String.valueOf(riskService.toIssue(longId)));
    }

    @SaCheckPermission("pm:risk:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的风险");
        }
        riskService.delete(idList);
        return R.ok();
    }
}