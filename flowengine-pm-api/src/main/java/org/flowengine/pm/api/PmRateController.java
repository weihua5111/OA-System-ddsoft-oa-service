package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.pm.application.PmRateApplicationService;
import org.flowengine.pm.domain.model.entity.PmRate;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 费率价目表接口（20261127-chenweihua，契约 05 §12，系统级）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/rate")
public class PmRateController {

    private final PmRateApplicationService rateService;

    @SaCheckPermission("pm:rate:query")
    @GetMapping("/list")
    public R<List<PmRate>> list() {
        return R.ok(rateService.list());
    }

    @SaCheckPermission("pm:rate:add")
    @PostMapping
    public R<String> add(@RequestBody PmRate entity) {
        return R.ok("成功", String.valueOf(rateService.insert(entity)));
    }

    @SaCheckPermission("pm:rate:edit")
    @PutMapping
    public R<Integer> edit(@RequestBody PmRate entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        return R.ok(rateService.update(entity));
    }

    @SaCheckPermission("pm:rate:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的费率");
        }
        rateService.delete(idList);
        return R.ok();
    }
}