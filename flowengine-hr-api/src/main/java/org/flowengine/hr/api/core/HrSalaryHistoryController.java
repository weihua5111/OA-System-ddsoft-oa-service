package org.flowengine.hr.api.core;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.core.query.HrSalaryHistoryQuery;
import org.flowengine.hr.application.core.service.HrSalaryHistoryApplicationService;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrSalaryHistory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 薪资沿革接口（B0 核心域资源 salaryHistory，hr_salary_history 只增不改不删）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（T2 裁决只登记实存码）：
 * 读 hr:payroll:salary:view（薪资敏感专用码，B2 登记菜单）；无写端点
 * （只增由调薪生效服务内部写入，B0-T6；刻意不暴露 POST/PUT/DELETE）。
 * list 直接返回 TableDataInfo（顶层 rows）；显式 bean 名。
 *
 * <p>档案页签按员工过滤走 list?userId=（Query.userId 精确）；T4 无 detail 方法，
 * 按需求说明「若 T4 无对应方法则不建端点」只建 list。展示侧掩码规则需求说明未定义，
 * 本层先以 salary:view 权限门控整资源（缺口已在 T5 报告上报，待 B2 裁决）。
 */
@Slf4j
@RestController("hrSalaryHistoryController")
@RequestMapping("/hr/salaryHistory")
@RequiredArgsConstructor
public class HrSalaryHistoryController {

    private final HrSalaryHistoryApplicationService salaryHistoryService;

    @SaCheckPermission("hr:payroll:salary:view")
    @GetMapping("/list")
    public TableDataInfo<HrSalaryHistory> list(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               HrSalaryHistoryQuery query) {
        PageResult<HrSalaryHistory> result = salaryHistoryService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }
}
