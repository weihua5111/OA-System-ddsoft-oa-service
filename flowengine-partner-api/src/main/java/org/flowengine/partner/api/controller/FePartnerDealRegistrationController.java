package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerDealRegistrationCmd;
import org.flowengine.partner.application.service.FePartnerDealRegistrationService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerDealRegistration;
import org.flowengine.partner.domain.query.FePartnerDealRegistrationQuery;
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
 * 商机报备快照通用资源接口（契约 05 卷 §5.1 桥接 dealReg / 附录 A.44：/partner/dealReg）。
 *
 * <p>20261116-chenweihua：owner 档——列表经 PartnerDataScopeResolver 收敛（mine/dept/all），
 * 单条操作经 PartnerDocScopeGuard 守卫。list 直接返回 TableDataInfo（顶层 rows）。
 * 与专项商机 /partner/opportunity 是两套形状，不复用。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerDealRegistrationController")
@RequestMapping("/partner/dealReg")
@RequiredArgsConstructor
public class FePartnerDealRegistrationController {

    private final FePartnerDealRegistrationService dealRegistrationService;

    @SaCheckPermission("partner:deal-reg:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerDealRegistration> list(@RequestParam(defaultValue = "1") int pageNum,
                                                         @RequestParam(defaultValue = "10") int pageSize,
                                                         FePartnerDealRegistrationQuery query) {
        PageResult<FePartnerDealRegistration> result = dealRegistrationService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:deal-reg:query")
    @GetMapping("/{id}")
    public R<FePartnerDealRegistration> detail(@PathVariable String id) {
        return R.ok(dealRegistrationService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:deal-reg:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerDealRegistrationCmd cmd) {
        return R.ok("操作成功", String.valueOf(dealRegistrationService.create(cmd)));
    }

    @SaCheckPermission("partner:deal-reg:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerDealRegistrationCmd cmd) {
        dealRegistrationService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:deal-reg:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        dealRegistrationService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}