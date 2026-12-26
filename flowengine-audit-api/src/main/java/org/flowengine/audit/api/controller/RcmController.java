package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.RcmCmd;
import org.flowengine.audit.application.dto.RcmDetail;
import org.flowengine.audit.application.dto.RcmItemCmd;
import org.flowengine.audit.application.service.RcmAppService;
import org.flowengine.audit.domain.model.entity.Rcm;
import org.flowengine.audit.domain.model.entity.RcmItem;
import org.flowengine.audit.domain.model.entity.RcmVersion;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.RcmQuery;
import org.flowengine.audit.domain.model.stat.RcmCoverage;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * RCM 风险控制矩阵接口。
 */
@RestController
@RequestMapping("/audit/v1/rcm")
@RequiredArgsConstructor
public class RcmController {

    private final RcmAppService rcmAppService;

    @SaCheckPermission("audit:rcm:query")
    @GetMapping("/page")
    public R<PageData<Rcm>> page(RcmQuery query) {
        return R.ok(rcmAppService.page(query));
    }

    @SaCheckPermission("audit:rcm:query")
    @GetMapping("/{id}")
    public R<RcmDetail> detail(@PathVariable String id) {
        return R.ok(rcmAppService.detail(id));
    }

    @SaCheckPermission("audit:rcm:query")
    @GetMapping("/{id}/coverage")
    public R<RcmCoverage> coverage(@PathVariable String id) {
        return R.ok(rcmAppService.coverage(id));
    }

    @SaCheckPermission("audit:rcm:query")
    @GetMapping("/{id}/versions")
    public R<List<RcmVersion>> versions(@PathVariable String id) {
        return R.ok(rcmAppService.versions(id));
    }

    @SaCheckPermission("audit:rcm:add")
    @PostMapping("/create")
    public R<Rcm> create(@RequestBody RcmCmd cmd) {
        return R.ok(rcmAppService.create(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:rcm:edit")
    @PostMapping("/item/save")
    public R<RcmItem> saveItem(@RequestBody RcmItemCmd cmd) {
        return R.ok(rcmAppService.saveItem(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:rcm:edit")
    @PostMapping("/item/{itemId}/delete")
    public R<Void> removeItem(@PathVariable String itemId) {
        rcmAppService.removeItem(itemId, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:rcm:publish")
    @PostMapping("/{id}/publish")
    public R<Rcm> publish(@PathVariable String id) {
        return R.ok(rcmAppService.publish(id, AuditOperator.name()));
    }

    @SaCheckPermission("audit:rcm:publish")
    @PostMapping("/{id}/archive")
    public R<Void> archive(@PathVariable String id) {
        rcmAppService.archive(id, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:rcm:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        rcmAppService.delete(id, AuditOperator.name());
        return R.ok();
    }
}