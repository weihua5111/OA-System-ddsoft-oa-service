package org.flowengine.partner.procurement.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderRegistrationApplyCmd;
import org.flowengine.partner.procurement.application.cmd.TenderRegistrationQualifyCmd;
import org.flowengine.partner.procurement.application.service.FeTenderRegistrationService;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.query.FeTenderRegistrationQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 投标报名接口（契约 06 卷 §6.5.1 读 + §6.5.2 报名/资格审查）。
 *
 * <p>20261117-chenweihua：报名/审查成功文案经 R.okMsg 原样回传（审查按 passed 分支文案）。
 * 权限段 partner:procurement:registration:list/edit（菜单迁移 60 补）。</p>
 */
@Slf4j
@RestController("tenderRegistrationController")
@RequestMapping("/partner/procurement/registration")
@RequiredArgsConstructor
public class FeTenderRegistrationController {

    private final FeTenderRegistrationService registrationService;

    @SaCheckPermission("partner:procurement:registration:list")
    @GetMapping("/list")
    public TableDataInfo<FeTenderRegistration> list(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    FeTenderRegistrationQuery query) {
        PageResult<FeTenderRegistration> result = registrationService.pageRegistration(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:procurement:registration:edit")
    @PostMapping("/apply")
    public R<FeTenderRegistration> apply(@RequestBody(required = false) TenderRegistrationApplyCmd cmd) {
        return R.okMsg("报名已提交，等待资格审查", registrationService.apply(cmd));
    }

    @SaCheckPermission("partner:procurement:registration:edit")
    @PostMapping("/qualify")
    public R<FeTenderRegistration> qualify(@RequestBody(required = false) TenderRegistrationQualifyCmd cmd) {
        FeTenderRegistration registration = registrationService.qualify(cmd);
        boolean passed = cmd != null && Boolean.TRUE.equals(cmd.getPassed());
        return R.okMsg(passed ? "资格审核通过" : "已标记为资格不合格", registration);
    }
}