package org.flowengine.hr.api.core;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.core.cmd.HrTransferCmd;
import org.flowengine.hr.application.core.query.HrTransferQuery;
import org.flowengine.hr.application.core.service.HrTransferApplicationService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrTransfer;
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
 * 异动单接口（B0 核心域资源 transfer）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（T2 裁决只登记实存码）：
 * 读 hr:core:roster:list，写 hr:core:transfer:create；不臆造 CRUD 码。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 * 生效端点（改部门/岗位/职级/薪资联动）属 B0-T6，本任务不建。
 */
@Slf4j
@RestController("hrTransferController")
@RequestMapping("/hr/transfer")
@RequiredArgsConstructor
public class HrTransferController {

    private final HrTransferApplicationService transferService;

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/list")
    public TableDataInfo<HrTransfer> list(@RequestParam(defaultValue = "1") int pageNum,
                                          @RequestParam(defaultValue = "10") int pageSize,
                                          HrTransferQuery query) {
        PageResult<HrTransfer> result = transferService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/{id}")
    public R<HrTransfer> detail(@PathVariable String id) {
        return R.ok(transferService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:core:transfer:create")
    @PostMapping
    public R<String> create(@RequestBody HrTransferCmd cmd) {
        return R.ok("操作成功", String.valueOf(transferService.create(cmd)));
    }

    @SaCheckPermission("hr:core:transfer:create")
    @PutMapping
    public R<Void> update(@RequestBody HrTransferCmd cmd) {
        transferService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:core:transfer:create")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        transferService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}