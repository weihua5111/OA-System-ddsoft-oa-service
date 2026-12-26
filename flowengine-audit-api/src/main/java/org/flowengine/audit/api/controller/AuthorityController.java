package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.AuthorityItemCmd;
import org.flowengine.audit.application.dto.AuthorityMatrixCmd;
import org.flowengine.audit.application.dto.AuthorityMatrixDetail;
import org.flowengine.audit.application.service.AuthorityAppService;
import org.flowengine.audit.domain.model.entity.AuthorityItem;
import org.flowengine.audit.domain.model.entity.AuthorityMatrix;
import org.flowengine.audit.domain.model.query.AuthorityQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * 授权矩阵接口（矩阵分页/详情/新增/修订/删除、事项明细维护、按金额层级查询授权）。
 */
@RestController("auditAuthorityController")
@RequestMapping("/audit/v1/authority")
@RequiredArgsConstructor
public class AuthorityController {

    private final AuthorityAppService authorityAppService;

    @SaCheckPermission("audit:authority:query")
    @GetMapping("/matrix/page")
    public R<PageData<AuthorityMatrix>> page(AuthorityQuery query) {
        return R.ok(authorityAppService.page(query));
    }

    @SaCheckPermission("audit:authority:query")
    @GetMapping("/matrix/{id}")
    public R<AuthorityMatrixDetail> detail(@PathVariable String id) {
        return R.ok(authorityAppService.detail(id));
    }

    @SaCheckPermission("audit:authority:add")
    @PostMapping("/matrix/create")
    public R<AuthorityMatrix> create(@RequestBody AuthorityMatrixCmd cmd) {
        return R.ok(authorityAppService.createMatrix(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:authority:edit")
    @PostMapping("/matrix/{id}/update")
    public R<Void> update(@PathVariable String id, @RequestBody AuthorityMatrixCmd cmd) {
        authorityAppService.updateMatrix(id, cmd, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:authority:remove")
    @DeleteMapping("/matrix/{id}")
    public R<Void> delete(@PathVariable String id) {
        authorityAppService.deleteMatrix(id, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:authority:query")
    @GetMapping("/matrix/{id}/items")
    public R<List<AuthorityItem>> items(@PathVariable String id) {
        return R.ok(authorityAppService.listItems(id));
    }

    @SaCheckPermission("audit:authority:edit")
    @PostMapping("/matrix/{id}/items")
    public R<AuthorityItem> saveItem(@PathVariable String id, @RequestBody AuthorityItemCmd cmd) {
        return R.ok(authorityAppService.saveItem(id, cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:authority:edit")
    @DeleteMapping("/items/{itemId}")
    public R<Void> removeItem(@PathVariable String itemId) {
        authorityAppService.removeItem(itemId, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:authority:query")
    @GetMapping("/resolve")
    public R<List<AuthorityItem>> resolve(@RequestParam(required = false) BigDecimal amount,
                                         @RequestParam(required = false) String orgLevel) {
        return R.ok(authorityAppService.resolve(amount, orgLevel));
    }
}
