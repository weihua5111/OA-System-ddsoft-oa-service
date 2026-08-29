package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.SysPersonnelService;
import org.flowengine.admin.domain.model.business.entity.SysPersonnel;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@Validated
@RestController("feSysPersonnelController")
@RequestMapping("/fe/business/personnel")
@RequiredArgsConstructor
public class SysPersonnelController {

    private final SysPersonnelService personnelService;

    @SaCheckPermission("system:personnel:list")
    @GetMapping("/list")
    public R<List<SysPersonnel>> list() {
        return R.ok(personnelService.list());
    }

    @SaCheckPermission("system:personnel:list")
    @GetMapping("/listByMonth")
    public R<List<SysPersonnel>> listByMonth(@RequestParam String year, @RequestParam String month) {
        return R.ok(personnelService.listByYearMonth(year, month));
    }

    @SaCheckPermission("system:personnel:query")
    @GetMapping("/{id}")
    public R<SysPersonnel> getById(@PathVariable Long id) {
        return R.ok(personnelService.getById(id));
    }

    @SaCheckPermission("system:personnel:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody SysPersonnel personnel) {
        personnelService.save(personnel);
        return R.ok();
    }

    @SaCheckPermission("system:personnel:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody SysPersonnel personnel) {
        personnelService.update(personnel);
        return R.ok();
    }

    @SaCheckPermission("system:personnel:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        personnelService.deleteById(id);
        return R.ok();
    }

    @SaCheckPermission("system:personnel:edit")
    @PostMapping("/publish/{id}")
    public R<Void> publish(@PathVariable Long id) {
        personnelService.publish(id);
        return R.ok();
    }

    @SaCheckPermission("system:personnel:edit")
    @PostMapping("/publishBatch")
    public R<Void> publishBatch(@RequestBody List<Long> ids) {
        personnelService.publishBatch(ids);
        return R.ok();
    }
}
