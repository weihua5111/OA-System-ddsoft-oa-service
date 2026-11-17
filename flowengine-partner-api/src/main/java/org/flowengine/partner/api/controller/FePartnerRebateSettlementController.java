package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerRebateSettlementCmd;
import org.flowengine.partner.application.service.FePartnerRebateSettlementService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerRebateSettlement;
import org.flowengine.partner.domain.query.FePartnerRebateSettlementQuery;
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
 * 返利结算通用资源接口（契约 04 卷通用资源 rebateSettlement / 附录 A.38：/partner/rebateSettlement）。
 *
 * <p>20261116-chenweihua：owner 档——列表经 PartnerDataScopeResolver 收敛（mine/dept/all），
 * 单条操作经 PartnerDocScopeGuard 守卫。list 直接返回 TableDataInfo（顶层 rows）。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerRebateSettlementController")
@RequestMapping("/partner/rebateSettlement")
@RequiredArgsConstructor
public class FePartnerRebateSettlementController {

    private final FePartnerRebateSettlementService rebateSettlementService;

    @SaCheckPermission("partner:rebate-settlement:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerRebateSettlement> list(@RequestParam(defaultValue = "1") int pageNum,
                                                         @RequestParam(defaultValue = "10") int pageSize,
                                                         FePartnerRebateSettlementQuery query) {
        PageResult<FePartnerRebateSettlement> result = rebateSettlementService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:rebate-settlement:query")
    @GetMapping("/{id}")
    public R<FePartnerRebateSettlement> detail(@PathVariable String id) {
        return R.ok(rebateSettlementService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:rebate-settlement:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerRebateSettlementCmd cmd) {
        return R.ok("操作成功", String.valueOf(rebateSettlementService.create(cmd)));
    }

    @SaCheckPermission("partner:rebate-settlement:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerRebateSettlementCmd cmd) {
        rebateSettlementService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:rebate-settlement:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        rebateSettlementService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}