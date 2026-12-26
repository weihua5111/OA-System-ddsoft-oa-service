package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.RiskCategoryCmd;
import org.flowengine.audit.application.dto.RiskCategoryNode;
import org.flowengine.audit.application.service.RiskCategoryAppService;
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
 * 风险分类框架接口。
 */
@RestController
@RequestMapping("/audit/v1/risk/category")
@RequiredArgsConstructor
public class RiskCategoryController {

    private final RiskCategoryAppService categoryAppService;

    @SaCheckPermission("audit:category:query")
    @GetMapping("/tree")
    public R<List<RiskCategoryNode>> tree() {
        return R.ok(categoryAppService.tree());
    }

    @SaCheckPermission("audit:category:add")
    @PostMapping("/create")
    public R<String> create(@RequestBody RiskCategoryCmd cmd) {
        return R.ok("操作成功", categoryAppService.create(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:category:edit")
    @PostMapping("/{id}/update")
    public R<Void> update(@PathVariable String id, @RequestBody RiskCategoryCmd cmd) {
        categoryAppService.update(id, cmd, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:category:edit")
    @PostMapping("/{id}/status")
    public R<Void> changeStatus(@PathVariable String id, @RequestBody Map<String, String> body) {
        categoryAppService.changeStatus(id, body.get("status"), AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:category:edit")
    @PostMapping("/{id}/move")
    public R<Void> move(@PathVariable String id, @RequestBody Map<String, String> body) {
        categoryAppService.move(id, body.get("parentId"), AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:category:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        categoryAppService.delete(id, AuditOperator.name());
        return R.ok();
    }
}