package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.SysContractService;
import org.flowengine.admin.domain.model.business.entity.SysContractInfo;
import org.flowengine.admin.domain.model.business.entity.SysContractMember;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@Validated
@RestController("feSysContractController")
@RequestMapping("/fe/business/contract")
@RequiredArgsConstructor
public class SysContractController {

    private final SysContractService contractService;

    @SaCheckPermission("system:contract:list")
    @GetMapping("/list")
    public R<List<SysContractInfo>> list() {
        return R.ok(contractService.list());
    }

    @SaCheckPermission("system:contract:list")
    @GetMapping("/listByPrincipal")
    public R<List<SysContractInfo>> listByPrincipal(@RequestParam Long principalId) {
        return R.ok(contractService.listByPrincipal(principalId));
    }

    @SaCheckPermission("system:contract:query")
    @GetMapping("/{id}")
    public R<SysContractInfo> getById(@PathVariable Long id) {
        return R.ok(contractService.getById(id));
    }

    @SaCheckPermission("system:contract:add")
    @PostMapping
    public R<String> save(@Validated @RequestBody SysContractInfo contract) {
        return R.ok("保存成功", contractService.save(contract));
    }

    @SaCheckPermission("system:contract:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        contractService.deleteById(id);
        return R.ok();
    }

    @GetMapping("/generateNo")
    public R<String> generateNo() {
        return R.ok("生成成功", contractService.generateNo());
    }

    @SaCheckPermission("system:contract:query")
    @GetMapping("/{id}/members")
    public R<List<SysContractMember>> listMembers(@PathVariable Long id) {
        return R.ok(contractService.listMembers(id));
    }
}
