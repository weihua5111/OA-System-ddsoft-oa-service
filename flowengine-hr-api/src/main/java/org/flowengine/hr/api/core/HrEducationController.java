package org.flowengine.hr.api.core;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.core.cmd.HrEducationCmd;
import org.flowengine.hr.application.core.query.HrEducationQuery;
import org.flowengine.hr.application.core.service.HrEducationApplicationService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrEducation;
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
 * 教育经历接口（B0 核心域资源 education，员工档案页签）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（T2 裁决只登记实存码）：
 * 读 hr:core:roster:list，写 hr:core:profile:edit；不臆造 CRUD 码。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrEducationController")
@RequestMapping("/hr/education")
@RequiredArgsConstructor
public class HrEducationController {

    private final HrEducationApplicationService educationService;

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/list")
    public TableDataInfo<HrEducation> list(@RequestParam(defaultValue = "1") int pageNum,
                                           @RequestParam(defaultValue = "10") int pageSize,
                                           HrEducationQuery query) {
        PageResult<HrEducation> result = educationService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/{id}")
    public R<HrEducation> detail(@PathVariable String id) {
        return R.ok(educationService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:core:profile:edit")
    @PostMapping
    public R<String> create(@RequestBody HrEducationCmd cmd) {
        return R.ok("操作成功", String.valueOf(educationService.create(cmd)));
    }

    @SaCheckPermission("hr:core:profile:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrEducationCmd cmd) {
        educationService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:core:profile:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        educationService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
