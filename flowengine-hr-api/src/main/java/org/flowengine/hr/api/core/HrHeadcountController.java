package org.flowengine.hr.api.core;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.core.cmd.HrHeadcountCmd;
import org.flowengine.hr.application.core.query.HrHeadcountQuery;
import org.flowengine.hr.application.core.service.HrHeadcountApplicationService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrHeadcount;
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
 * 编制接口（B0 核心域资源 headcount）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（T2 裁决只登记实存码）：
 * 读 hr:core:roster:list，写 hr:core:headcount:edit；不臆造 CRUD 码。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 * 编制调整流水（hr_headcount_log）由应用服务内部追加，B0 映射表无该资源行，不建独立端点。
 */
@Slf4j
@RestController("hrHeadcountController")
@RequestMapping("/hr/headcount")
@RequiredArgsConstructor
public class HrHeadcountController {

    private final HrHeadcountApplicationService headcountService;

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/list")
    public TableDataInfo<HrHeadcount> list(@RequestParam(defaultValue = "1") int pageNum,
                                           @RequestParam(defaultValue = "10") int pageSize,
                                           HrHeadcountQuery query) {
        PageResult<HrHeadcount> result = headcountService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/{id}")
    public R<HrHeadcount> detail(@PathVariable String id) {
        return R.ok(headcountService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:core:headcount:edit")
    @PostMapping
    public R<String> create(@RequestBody HrHeadcountCmd cmd) {
        return R.ok("操作成功", String.valueOf(headcountService.create(cmd)));
    }

    @SaCheckPermission("hr:core:headcount:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrHeadcountCmd cmd) {
        headcountService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:core:headcount:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        headcountService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
