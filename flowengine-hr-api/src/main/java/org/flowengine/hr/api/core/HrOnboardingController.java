package org.flowengine.hr.api.core;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.core.cmd.HrOnboardingCmd;
import org.flowengine.hr.application.core.query.HrOnboardingQuery;
import org.flowengine.hr.application.core.service.HrDocActionService;
import org.flowengine.hr.application.core.service.HrOnboardingApplicationService;
import org.flowengine.hr.application.core.service.OnboardingEffectService;
import org.flowengine.hr.application.core.vo.HrOnboardingVo;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrOnboarding;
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
 * 入职单接口（B0 核心域资源 onboarding）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（T2 裁决只登记实存码）：
 * 读 hr:core:roster:list，写 hr:core:onboarding:create；不臆造 CRUD 码。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 * T6 补生效端点（hr:core:onboarding:effect，perms.ts ONBOARDING_EFFECT 实存码）与
 * 状态标记端点（B0 直接生效路径：approve/reject 复核 hr:core:approve，其余动作域内 create 码）。
 */
@Slf4j
@RestController("hrOnboardingController")
@RequestMapping("/hr/onboarding")
@RequiredArgsConstructor
public class HrOnboardingController {

    private final HrOnboardingApplicationService onboardingService;
    private final OnboardingEffectService onboardingEffectService;
    private final HrDocActionService docActionService;

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/list")
    public TableDataInfo<HrOnboardingVo> list(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize,
                                            HrOnboardingQuery query) {
        PageResult<HrOnboarding> result = onboardingService.page(pageNum, pageSize, query);
        // 20261117-chenweihua B4-T4：VO 承接 createBy/createTime 审计公共列（实体 @JsonIgnore），照 B2/B3 先例。
        return new TableDataInfo<>(result.getRows().stream().map(HrOnboardingVo::from).toList(), result.getTotal());
    }

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/{id}")
    public R<HrOnboardingVo> detail(@PathVariable String id) {
        return R.ok(HrOnboardingVo.from(onboardingService.detail(HrIds.parse(id))));
    }

    @SaCheckPermission("hr:core:onboarding:create")
    @PostMapping
    public R<String> create(@RequestBody HrOnboardingCmd cmd) {
        return R.ok("操作成功", String.valueOf(onboardingService.create(cmd)));
    }

    @SaCheckPermission("hr:core:onboarding:create")
    @PutMapping
    public R<Void> update(@RequestBody HrOnboardingCmd cmd) {
        onboardingService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:core:onboarding:create")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        onboardingService.remove(HrIds.parseList(ids));
        return R.ok();
    }

    /** 入职生效（建账号/extension/合同/薪资沿革/留痕/回写，单事务幂等） */
    @SaCheckPermission("hr:core:onboarding:effect")
    @PostMapping("/{id}/effect")
    public R<Void> effect(@PathVariable String id) {
        onboardingEffectService.effect(HrIds.parse(id));
        return R.ok();
    }

    /**
     * 单据状态标记（submit/approve/reject/cancel/resubmit，B0 直接生效路径）。
     * R31：写入口顶部独立复核权限 —— approve/reject 用 hr:core:approve，其余动作用域内 create 码；
     * 页面按钮可见性不构成授权。
     */
    @PostMapping("/{id}/action")
    public R<Void> action(@PathVariable String id,
                          @RequestParam String action,
                          @RequestParam(required = false) String comment) {
        if ("approve".equals(action) || "reject".equals(action)) {
            StpUtil.checkPermission("hr:core:approve");
        } else {
            StpUtil.checkPermission("hr:core:onboarding:create");
        }
        docActionService.apply("onboarding", HrIds.parse(id), action, comment);
        return R.ok();
    }
}
