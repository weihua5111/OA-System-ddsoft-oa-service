package org.flowengine.hr.api.core;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.core.cmd.HrCertificateCmd;
import org.flowengine.hr.application.core.query.HrCertificateQuery;
import org.flowengine.hr.application.core.service.HrCertificateApplicationService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrCertificate;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 证照接口（B0 核心域资源 certificate）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（T2 裁决只登记实存码）：
 * 读 hr:core:roster:list，写 hr:core:certificate:edit；不臆造 CRUD 码。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrCertificateController")
@RequestMapping("/hr/certificate")
@RequiredArgsConstructor
public class HrCertificateController {

    private final HrCertificateApplicationService certificateService;

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/list")
    public TableDataInfo<HrCertificate> list(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "10") int pageSize,
                                             HrCertificateQuery query) {
        PageResult<HrCertificate> result = certificateService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/{id}")
    public R<HrCertificate> detail(@PathVariable String id) {
        return R.ok(certificateService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:core:certificate:edit")
    @PostMapping
    public R<String> create(@RequestBody HrCertificateCmd cmd) {
        return R.ok("操作成功", String.valueOf(certificateService.create(cmd)));
    }

    @SaCheckPermission("hr:core:certificate:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrCertificateCmd cmd) {
        certificateService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:core:certificate:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        certificateService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
