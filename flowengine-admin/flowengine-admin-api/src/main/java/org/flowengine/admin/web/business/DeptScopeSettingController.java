package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.DeptScopeSettingService;
import org.flowengine.admin.domain.model.business.entity.DeptScopeSetting;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 部门配置控制器
 * 路径：/system/deptScopeSetting
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feDeptScopeSettingController")
@RequestMapping("/system/deptScopeSetting")
@RequiredArgsConstructor
public class DeptScopeSettingController {

    private final DeptScopeSettingService service;

    @SaCheckPermission("system:deptScope:list")
    @GetMapping("/list")
    public R<List<DeptScopeSetting>> list(@RequestParam(defaultValue = "default") String scopeType) {
        return R.ok(service.listByScopeType(scopeType));
    }

    @SaCheckPermission("system:deptScope:query")
    @GetMapping("/{id}")
    public R<DeptScopeSetting> getById(@PathVariable Long id) {
        return R.ok(service.getById(id));
    }

    @SaCheckPermission("system:deptScope:edit")
    @PostMapping
    public R<Void> save(@Validated @RequestBody DeptScopeSetting entity) {
        return service.save(entity) ? R.ok() : R.fail();
    }

    @SaCheckPermission("system:deptScope:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return service.deleteById(id) ? R.ok() : R.fail();
    }
}