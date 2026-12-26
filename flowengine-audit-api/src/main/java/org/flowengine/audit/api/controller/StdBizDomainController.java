package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.StdBizDomainCmd;
import org.flowengine.audit.application.dto.StdBizDomainNode;
import org.flowengine.audit.application.service.StdBizDomainAppService;
import org.flowengine.audit.domain.model.query.StdBizDomainQuery;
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
 * 业务领域树接口。
 */
@RestController
@RequestMapping("/audit/v1/std/biz-domain")
@RequiredArgsConstructor
public class StdBizDomainController {

    private final StdBizDomainAppService domainAppService;

    @SaCheckPermission("audit:std:query")
    @GetMapping("/tree")
    public R<List<StdBizDomainNode>> tree(StdBizDomainQuery query) {
        return R.ok(domainAppService.tree(query));
    }

    @SaCheckPermission("audit:std:query")
    @GetMapping("/item/{id}")
    public R<StdBizDomainNode> item(@PathVariable String id) {
        return R.ok(domainAppService.item(id));
    }

    @SaCheckPermission("audit:std:add")
    @PostMapping("/create")
    public R<String> create(@RequestBody StdBizDomainCmd cmd) {
        return R.ok("操作成功", domainAppService.create(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:std:edit")
    @PostMapping("/{id}/update")
    public R<Void> update(@PathVariable String id, @RequestBody StdBizDomainCmd cmd) {
        domainAppService.update(id, cmd, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:std:edit")
    @PostMapping("/{id}/move")
    public R<Void> move(@PathVariable String id, @RequestBody Map<String, String> body) {
        domainAppService.move(id, body.get("parentId"), AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:std:edit")
    @PostMapping("/{id}/status")
    public R<Void> changeStatus(@PathVariable String id, @RequestBody Map<String, String> body) {
        domainAppService.changeStatus(id, body.get("status"), AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:std:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        domainAppService.delete(id, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:std:add")
    @PostMapping("/import")
    public R<List<String>> importNodes(@RequestBody List<StdBizDomainCmd> cmds) {
        return R.ok("操作成功", domainAppService.importNodes(cmds, AuditOperator.name()));
    }
}
