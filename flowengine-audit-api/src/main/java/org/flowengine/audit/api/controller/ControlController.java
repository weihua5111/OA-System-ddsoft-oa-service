package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.ControlCmd;
import org.flowengine.audit.application.service.ControlAppService;
import org.flowengine.audit.domain.model.entity.Control;
import org.flowengine.audit.domain.model.query.ControlQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 控制库接口。
 */
@RestController
@RequestMapping("/audit/v1/control")
@RequiredArgsConstructor
public class ControlController {

    private final ControlAppService controlAppService;

    @SaCheckPermission("audit:control:query")
    @GetMapping("/page")
    public R<PageData<Control>> page(ControlQuery query) {
        return R.ok(controlAppService.page(query));
    }

    @SaCheckPermission("audit:control:query")
    @GetMapping("/options")
    public R<List<Control>> options() {
        return R.ok(controlAppService.options());
    }

    @SaCheckPermission("audit:control:query")
    @GetMapping("/{id}")
    public R<Control> detail(@PathVariable String id) {
        return R.ok(controlAppService.detail(id));
    }

    @SaCheckPermission("audit:control:add")
    @PostMapping("/create")
    public R<Control> create(@RequestBody ControlCmd cmd) {
        return R.ok(controlAppService.create(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:control:edit")
    @PostMapping("/{id}/update")
    public R<Void> update(@PathVariable String id, @RequestBody ControlCmd cmd) {
        controlAppService.update(id, cmd, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:control:edit")
    @PostMapping("/{id}/status")
    public R<Void> changeStatus(@PathVariable String id, @RequestBody Map<String, String> body) {
        controlAppService.changeStatus(id, body.get("status"), AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:control:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        controlAppService.delete(id, AuditOperator.name());
        return R.ok();
    }
}