package org.flowengine.hr.api.core;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.core.cmd.HrJobLevelCmd;
import org.flowengine.hr.application.core.query.HrJobLevelQuery;
import org.flowengine.hr.application.core.service.HrJobLevelApplicationService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrJobLevel;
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
 * 职级接口（B0 核心域资源 jobLevel）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（T2 裁决只登记实存码）：
 * 读 hr:core:roster:list，写 hr:core:org:edit；不臆造 CRUD 码。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrJobLevelController")
@RequestMapping("/hr/jobLevel")
@RequiredArgsConstructor
public class HrJobLevelController {

    private final HrJobLevelApplicationService jobLevelService;

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/list")
    public TableDataInfo<HrJobLevel> list(@RequestParam(defaultValue = "1") int pageNum,
                                          @RequestParam(defaultValue = "10") int pageSize,
                                          HrJobLevelQuery query) {
        PageResult<HrJobLevel> result = jobLevelService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/{id}")
    public R<HrJobLevel> detail(@PathVariable String id) {
        return R.ok(jobLevelService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:core:org:edit")
    @PostMapping
    public R<String> create(@RequestBody HrJobLevelCmd cmd) {
        return R.ok("操作成功", String.valueOf(jobLevelService.create(cmd)));
    }

    @SaCheckPermission("hr:core:org:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrJobLevelCmd cmd) {
        jobLevelService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:core:org:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        jobLevelService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
