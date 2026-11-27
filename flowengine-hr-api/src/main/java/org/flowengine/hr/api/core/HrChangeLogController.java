package org.flowengine.hr.api.core;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.core.query.HrChangeLogQuery;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrChangeLog;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 变更台账接口（B0 核心域资源 changeLog，hr_change_log 只增不改不删）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（T2 裁决只登记实存码）：
 * 读 hr:core:changelog:view；无写端点（append 由各写服务内部调用，刻意不暴露 POST/PUT/DELETE，
 * 任何人不得经接口改写变更流水）。list 直接返回 TableDataInfo（顶层 rows）；显式 bean 名。
 *
 * <p>T4 服务仅 page+append 无 detail 方法，按需求说明「若 T4 无对应方法则不建端点」只建 list。
 */
@Slf4j
@RestController("hrChangeLogController")
@RequestMapping("/hr/changeLog")
@RequiredArgsConstructor
public class HrChangeLogController {

    private final HrChangeLogService changeLogService;

    @SaCheckPermission("hr:core:changelog:view")
    @GetMapping("/list")
    public TableDataInfo<HrChangeLog> list(@RequestParam(defaultValue = "1") int pageNum,
                                           @RequestParam(defaultValue = "10") int pageSize,
                                           HrChangeLogQuery query) {
        PageResult<HrChangeLog> result = changeLogService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }
}
