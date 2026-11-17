package org.flowengine.hr.api.payroll;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.payroll.cmd.HrSocialEnrollmentCmd;
import org.flowengine.hr.application.payroll.query.HrSocialEnrollmentQuery;
import org.flowengine.hr.application.payroll.service.HrSocialEnrollmentApplicationService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSocialEnrollment;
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
 * 参保登记接口（B2 薪酬福利域资源 socialEnrollment）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:pay:* 5 码 + hr:payroll:salary:view，
 * T1 登记 menu_id 12430-12435）：读 hr:payroll:salary:view（缴费基数为薪资派生数据，
 * 薪资资源读挂 SALARY_VIEW 是 R49 门控边界）；写 hr:pay:edit。
 * endMonth 空串=在缴不作筛选值（T3 isNotBlank 纪律核实）；listActiveByUserId 为 T5 核算 enrollmentOf
 * 等价查询预留（T3），照 B0/B1 口径不另开读端点。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrSocialEnrollmentController")
@RequestMapping("/hr/socialEnrollment")
@RequiredArgsConstructor
public class HrSocialEnrollmentController {

    private final HrSocialEnrollmentApplicationService socialEnrollmentService;

    @SaCheckPermission("hr:payroll:salary:view")
    @GetMapping("/list")
    public TableDataInfo<HrSocialEnrollment> list(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  HrSocialEnrollmentQuery query) {
        PageResult<HrSocialEnrollment> result = socialEnrollmentService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:payroll:salary:view")
    @GetMapping("/{id}")
    public R<HrSocialEnrollment> detail(@PathVariable String id) {
        return R.ok(socialEnrollmentService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:pay:edit")
    @PostMapping
    public R<String> create(@RequestBody HrSocialEnrollmentCmd cmd) {
        return R.ok("操作成功", String.valueOf(socialEnrollmentService.create(cmd)));
    }

    @SaCheckPermission("hr:pay:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrSocialEnrollmentCmd cmd) {
        socialEnrollmentService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:pay:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        socialEnrollmentService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
