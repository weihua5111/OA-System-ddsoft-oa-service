package org.flowengine.hr.api.payroll;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.payroll.cmd.HrSocialSchemeCmd;
import org.flowengine.hr.application.payroll.query.HrSocialSchemeQuery;
import org.flowengine.hr.application.payroll.service.HrSocialSchemeApplicationService;
import org.flowengine.hr.application.payroll.vo.HrSocialSchemeVo;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSocialScheme;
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
 * 社保公积金方案接口（B2 薪酬福利域资源 socialScheme）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:pay:* 5 码 + hr:payroll:salary:view，
 * T1 登记 menu_id 12430-12435）：读 hr:pay:view；写 hr:pay:edit。
 * 方案为城市年度政策参数非员工薪资数据，读不挂 SALARY_VIEW（R49 门控边界只覆盖薪资派生资源）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 * 20261117-chenweihua B4-T4：list/detail 改返嵌套 HrSocialSchemeVo（冻结 DTO 嵌套形状，
 * social-scheme.vue pairText(s.pension) 消费；照 HrPayrollRunVo 先例 Controller 边界只读投影，
 * 应用服务/仓储签名不动）。
 */
@Slf4j
@RestController("hrSocialSchemeController")
@RequestMapping("/hr/socialScheme")
@RequiredArgsConstructor
public class HrSocialSchemeController {

    private final HrSocialSchemeApplicationService socialSchemeService;

    @SaCheckPermission("hr:pay:view")
    @GetMapping("/list")
    public TableDataInfo<HrSocialSchemeVo> list(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                HrSocialSchemeQuery query) {
        PageResult<HrSocialScheme> result = socialSchemeService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows().stream().map(HrSocialSchemeVo::from).toList(), result.getTotal());
    }

    @SaCheckPermission("hr:pay:view")
    @GetMapping("/{id}")
    public R<HrSocialSchemeVo> detail(@PathVariable String id) {
        return R.ok(HrSocialSchemeVo.from(socialSchemeService.detail(HrIds.parse(id))));
    }

    @SaCheckPermission("hr:pay:edit")
    @PostMapping
    public R<String> create(@RequestBody HrSocialSchemeCmd cmd) {
        return R.ok("操作成功", String.valueOf(socialSchemeService.create(cmd)));
    }

    @SaCheckPermission("hr:pay:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrSocialSchemeCmd cmd) {
        socialSchemeService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:pay:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        socialSchemeService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
