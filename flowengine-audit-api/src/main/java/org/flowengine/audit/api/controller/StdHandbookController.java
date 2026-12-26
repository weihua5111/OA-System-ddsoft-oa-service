package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.StdHandbookCmd;
import org.flowengine.audit.application.dto.StdHandbookItemCmd;
import org.flowengine.audit.application.dto.StdHandbookItemDetail;
import org.flowengine.audit.application.dto.StdPublishResult;
import org.flowengine.audit.application.service.StdHandbookAppService;
import org.flowengine.audit.domain.model.entity.StdHandbook;
import org.flowengine.audit.domain.model.entity.StdHandbookItem;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.StdHandbookItemQuery;
import org.flowengine.audit.domain.model.query.StdHandbookQuery;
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
 * 内控手册版本 + 条目库接口。
 */
@RestController
@RequestMapping("/audit/v1/std/handbook")
@RequiredArgsConstructor
public class StdHandbookController {

    private final StdHandbookAppService handbookAppService;

    @SaCheckPermission("audit:std:query")
    @GetMapping("/page")
    public R<PageData<StdHandbook>> page(StdHandbookQuery query) {
        return R.ok(handbookAppService.page(query));
    }

    @SaCheckPermission("audit:std:query")
    @GetMapping("/item/page")
    public R<PageData<StdHandbookItem>> itemPage(StdHandbookItemQuery query) {
        return R.ok(handbookAppService.itemPage(query));
    }

    @SaCheckPermission("audit:std:query")
    @GetMapping("/item/{id}")
    public R<StdHandbookItemDetail> itemDetail(@PathVariable String id) {
        return R.ok(handbookAppService.itemDetail(id));
    }

    @SaCheckPermission("audit:std:add")
    @PostMapping("/create")
    public R<String> createHandbook(@RequestBody StdHandbookCmd cmd) {
        return R.ok("操作成功", handbookAppService.createHandbook(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:std:add")
    @PostMapping("/item/create")
    public R<String> itemCreate(@RequestBody StdHandbookItemCmd cmd) {
        return R.ok("操作成功", handbookAppService.itemCreate(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:std:edit")
    @PostMapping("/item/{id}/update")
    public R<Void> itemUpdate(@PathVariable String id, @RequestBody StdHandbookItemCmd cmd) {
        handbookAppService.itemUpdate(id, cmd, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:std:edit")
    @PostMapping("/item/{id}/status")
    public R<Void> itemStatus(@PathVariable String id, @RequestBody Map<String, String> body) {
        handbookAppService.itemStatus(id, body.get("status"), AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:std:remove")
    @DeleteMapping("/item/{id}")
    public R<Void> itemDelete(@PathVariable String id) {
        handbookAppService.itemDelete(id, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:std:publish")
    @PostMapping("/publish/{handbookId}")
    public R<StdPublishResult> publish(@PathVariable String handbookId) {
        return R.ok(handbookAppService.publish(handbookId, AuditOperator.name()));
    }

    @SaCheckPermission("audit:std:query")
    @GetMapping("/versions")
    public R<List<StdHandbook>> versions() {
        return R.ok(handbookAppService.versions());
    }

    @SaCheckPermission("audit:std:edit")
    @PostMapping("/clone/{handbookId}")
    public R<String> clone(@PathVariable String handbookId) {
        return R.ok("操作成功", handbookAppService.clone(handbookId, AuditOperator.name()));
    }
}
